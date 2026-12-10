package dev.fixtureguard.core.selection;

import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONFIGURATION;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ResolvedFixtureSelectionPrivacyTest {
    private static final String CONFIGURATION_MARKER =
            "synthetic-control-text-cedar-481";
    private static final String WAIVER_REASON_MARKER =
            "synthetic-waiver-reason-saffron-296";
    private static final String FIXTURE_CONTENT = "synthetic fixture content";
    private static final String FINGERPRINT = "fgfp1:" + "a".repeat(64);

    @TempDir
    Path temporaryDirectory;

    @Test
    void resolvedSelectionExposesOnlyImmutableSafeDomainCollections() {
        Set<String> suppliedDetectorIds =
                new LinkedHashSet<>(List.of("email", "public_ipv4"));
        ExactFingerprintWaiver waiver = ExactFingerprintWaiver.create(
                FINGERPRINT, WAIVER_REASON_MARKER, "2030-12-31");
        List<ExactFingerprintWaiver> suppliedWaivers =
                new ArrayList<>(List.of(waiver));
        LoadedFixture fixture = new LoadedFixture("fixtures/item.txt", FIXTURE_CONTENT);
        List<LoadedFixture> suppliedFixtures =
                new ArrayList<>(List.of(fixture));

        ResolvedFixtureSelection result = new ResolvedFixtureSelection(
                suppliedDetectorIds, suppliedWaivers, suppliedFixtures);
        suppliedDetectorIds.clear();
        suppliedWaivers.clear();
        suppliedFixtures.clear();

        assertEquals(Set.of("email", "public_ipv4"), result.detectorIds());
        assertEquals(1, result.waivers().size());
        assertSame(waiver, result.waivers().getFirst());
        assertEquals(1, result.fixtures().size());
        assertSame(fixture, result.fixtures().getFirst());

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.detectorIds().add("iban"));
        assertThrows(
                UnsupportedOperationException.class,
                () -> result.waivers().add(waiver));
        assertThrows(
                UnsupportedOperationException.class,
                () -> result.fixtures().add(fixture));

        Set<String> declaredFields = new TreeSet<>();
        for (Field field : ResolvedFixtureSelection.class.getDeclaredFields()) {
            declaredFields.add(field.getName());
            assertTrue(Modifier.isPrivate(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
            assertFalse(Modifier.isStatic(field.getModifiers()));
            assertFalse(isProhibitedRetentionType(field.getType()));
            assertFalse(containsProhibitedRetentionName(field.getGenericType().getTypeName()));
        }
        assertEquals(Set.of("detectorIds", "fixtures", "waivers"), declaredFields);

        Set<String> publicMethods = new TreeSet<>();
        for (Method method : ResolvedFixtureSelection.class.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                publicMethods.add(method.getName());
                assertFalse(isProhibitedRetentionType(method.getReturnType()));
                assertFalse(containsProhibitedRetentionName(
                        method.getGenericReturnType().getTypeName()));
            }
        }
        assertEquals(Set.of("detectorIds", "fixtures", "waivers"), publicMethods);
        assertTrue(Arrays.stream(ResolvedFixtureSelection.class.getDeclaredConstructors())
                .noneMatch(constructor -> Modifier.isPublic(constructor.getModifiers())));

        for (String surface : List.of(
                result.toString(),
                result.detectorIds().toString(),
                result.waivers().toString(),
                result.fixtures().toString(),
                result.waivers().getFirst().toString(),
                result.fixtures().getFirst().toString())) {
            assertFalse(surface.contains(WAIVER_REASON_MARKER));
            assertFalse(surface.contains(CONFIGURATION_MARKER));
            assertFalse(surface.contains(FIXTURE_CONTENT));
        }
    }

    @Test
    void configurationResolvedOutputNeverLoadsOrExposesControlInputs() throws Exception {
        Path root = Files.createDirectory(temporaryDirectory.resolve("repository"));
        Path fixtures = Files.createDirectories(root.resolve("fixtures"));
        Path configuration = root.resolve("fixtureguard.yml");
        Path waiverFile = root.resolve("fixtureguard-waivers.yml");
        Files.writeString(
                configuration,
                """
                # %s
                schema: "fixtureguard.config.v1"
                paths:
                  - "."
                detectors:
                  - "email"
                  - "public_ipv4"
                waiverFile: "fixtureguard-waivers.yml"
                """
                        .formatted(CONFIGURATION_MARKER),
                UTF_8);
        Files.writeString(
                waiverFile,
                """
                schema: "fixtureguard.waivers.v1"
                waivers:
                  - fingerprint: "%s"
                    reason: "%s"
                    expiry: "2030-12-31"
                """
                        .formatted(FINGERPRINT, WAIVER_REASON_MARKER),
                UTF_8);
        Files.writeString(fixtures.resolve("item.txt"), FIXTURE_CONTENT, UTF_8);

        CapturedSuccess captured = captureSuccess(
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration));
        ResolvedFixtureSelection result = captured.result();

        assertEquals(Set.of("email", "public_ipv4"), result.detectorIds());
        assertEquals(1, result.waivers().size());
        assertEquals(1, result.fixtures().size());
        assertEquals("fixtures/item.txt", result.fixtures().getFirst().relativePath());
        assertEquals(FIXTURE_CONTENT, result.fixtures().getFirst().content());
        assertTrue(result.fixtures().stream()
                .noneMatch(fixture -> fixture.relativePath().equals("fixtureguard.yml")
                        || fixture.relativePath().equals("fixtureguard-waivers.yml")));
        assertTrue(result.fixtures().stream()
                .noneMatch(fixture -> fixture.content().contains(CONFIGURATION_MARKER)
                        || fixture.content().contains(WAIVER_REASON_MARKER)));

        String absoluteRoot = root.toAbsolutePath().toString();
        for (String surface : List.of(
                result.toString(),
                result.detectorIds().toString(),
                result.waivers().toString(),
                result.fixtures().toString(),
                result.waivers().getFirst().toString(),
                result.fixtures().getFirst().toString(),
                captured.stdout(),
                captured.stderr())) {
            assertFalse(surface.contains(CONFIGURATION_MARKER));
            assertFalse(surface.contains(WAIVER_REASON_MARKER));
            assertFalse(surface.contains(absoluteRoot));
            assertFalse(surface.contains("fixtureguard.yml"));
            assertFalse(surface.contains("fixtureguard-waivers.yml"));
            assertFalse(surface.contains("fileKey"));
            assertFalse(surface.contains("FileTime"));
            assertFalse(surface.contains("ControlDocumentParser"));
        }
        assertTrue(captured.stdout().isEmpty());
        assertTrue(captured.stderr().isEmpty());
    }

    @Test
    void configurationFailureRetainsNoCauseSuppressedInputOrOutput() throws Exception {
        Path root = Files.createDirectory(temporaryDirectory.resolve("invalid-repository"));
        Path configuration = root.resolve("fixtureguard.yml");
        String invalidControl = """
                schema: "fixtureguard.config.v1"
                paths:
                  - "."
                unknownControlValue: "%s"
                """
                .formatted(CONFIGURATION_MARKER);
        Files.writeString(configuration, invalidControl, UTF_8);

        CapturedFailure captured = captureFailure(
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration));
        FixtureSelectionException exception = captured.exception();

        assertEquals(INVALID_CONFIGURATION, exception.error());
        assertEquals(Optional.empty(), exception.relativePath());
        assertEquals("INVALID_CONFIGURATION", exception.getMessage());
        assertEquals(
                FixtureSelectionException.class.getName() + ": INVALID_CONFIGURATION",
                exception.toString());
        assertTrue(exception.getCause() == null);
        assertEquals(0, exception.getSuppressed().length);

        IllegalStateException cause =
                new IllegalStateException("synthetic-cause-" + CONFIGURATION_MARKER);
        assertThrows(IllegalStateException.class, () -> exception.initCause(cause));
        exception.addSuppressed(
                new IllegalStateException("synthetic-suppressed-" + CONFIGURATION_MARKER));
        assertTrue(exception.getCause() == null);
        assertEquals(0, exception.getSuppressed().length);

        String absoluteRoot = root.toAbsolutePath().toString();
        String observedSize = Long.toString(Files.size(configuration));
        for (String surface : List.of(
                exception.getMessage(),
                exception.toString(),
                captured.stdout(),
                captured.stderr())) {
            assertFalse(surface.contains(CONFIGURATION_MARKER));
            assertFalse(surface.contains(invalidControl));
            assertFalse(surface.contains(absoluteRoot));
            assertFalse(surface.contains(observedSize));
            assertFalse(surface.contains("ControlDocumentParser"));
            assertFalse(surface.contains("SnakeYAML"));
            assertFalse(surface.contains("fileKey"));
            assertFalse(surface.contains("FileTime"));
        }
        assertTrue(captured.stdout().isEmpty());
        assertTrue(captured.stderr().isEmpty());
    }

    private static boolean isProhibitedRetentionType(Class<?> type) {
        return type == Path.class
                || type == byte[].class
                || type == char[].class
                || ByteBuffer.class.isAssignableFrom(type)
                || CharBuffer.class.isAssignableFrom(type)
                || BasicFileAttributes.class.isAssignableFrom(type)
                || FileTime.class.isAssignableFrom(type)
                || Throwable.class.isAssignableFrom(type);
    }

    private static boolean containsProhibitedRetentionName(String typeName) {
        return List.of(
                        "java.nio.file.Path",
                        "byte[]",
                        "char[]",
                        "ByteBuffer",
                        "CharBuffer",
                        "BasicFileAttributes",
                        "FileTime",
                        "ControlDocumentParser",
                        "SnakeYAML",
                        "Throwable")
                .stream()
                .anyMatch(typeName::contains);
    }

    private static CapturedSuccess captureSuccess(ThrowingResolution resolution)
            throws Exception {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        ResolvedFixtureSelection result;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            result = resolution.run();
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        return new CapturedSuccess(
                result, stdout.toString(UTF_8), stderr.toString(UTF_8));
    }

    private static CapturedFailure captureFailure(ThrowingResolution resolution)
            throws Exception {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        FixtureSelectionException exception;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            exception = assertThrows(FixtureSelectionException.class, resolution::run);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        return new CapturedFailure(
                exception, stdout.toString(UTF_8), stderr.toString(UTF_8));
    }

    @FunctionalInterface
    private interface ThrowingResolution {
        ResolvedFixtureSelection run() throws Exception;
    }

    private record CapturedSuccess(
            ResolvedFixtureSelection result, String stdout, String stderr) {}

    private record CapturedFailure(
            FixtureSelectionException exception, String stdout, String stderr) {}
}
