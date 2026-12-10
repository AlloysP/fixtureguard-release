package dev.fixtureguard.core.finding;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SafeFindingPrivacyTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void findingSurfacesDoNotExposeFixtureContent() throws Exception {
        String controlledValue = "controlled-fixture-marker-cedar-842";
        String fragment = controlledValue.substring(0, 18);
        Path root = Files.createDirectory(temporaryDirectory.resolve("repository"));
        Path file = root.resolve("fixtures/item.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, controlledValue, UTF_8);
        LoadedFixture fixture =
                FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures/item.txt")))
                        .getFirst();

        SafeFinding finding = SafeFindingFactory.create(fixture, "email", 0);
        SafeFinding copy = SafeFindingFactory.create(fixture, "email", 0);
        List<String> surfaces = List.of(
                finding.detectorId(),
                finding.severity(),
                finding.repositoryRelativePath(),
                finding.fingerprint(),
                finding.message(),
                finding.toString(),
                copy.toString());

        assertEquals(finding, copy);
        assertEquals(finding.hashCode(), copy.hashCode());
        for (String surface : surfaces) {
            assertFalse(surface.contains(controlledValue));
            assertFalse(surface.contains(fragment));
            assertFalse(surface.contains(root.toAbsolutePath().toString()));
        }
    }

    @Test
    void findingHasExactlySevenPrivateFinalAllowlistedFields() {
        Map<String, Class<?>> expected = Map.of(
                "detectorId", String.class,
                "severity", String.class,
                "repositoryRelativePath", String.class,
                "line", int.class,
                "column", int.class,
                "fingerprint", String.class,
                "message", String.class);
        Map<String, Class<?>> actual = Arrays.stream(SafeFinding.class.getDeclaredFields())
                .collect(Collectors.toMap(Field::getName, Field::getType));

        assertEquals(expected, actual);
        for (Field field : SafeFinding.class.getDeclaredFields()) {
            assertTrue(Modifier.isPrivate(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
            assertFalse(field.getType().isArray());
            assertFalse(Iterable.class.isAssignableFrom(field.getType()));
            assertFalse(Map.class.isAssignableFrom(field.getType()));
            assertFalse(Path.class.isAssignableFrom(field.getType()));
            assertFalse(Throwable.class.isAssignableFrom(field.getType()));
        }
    }

    @Test
    void findingConstructionAndPublicSurfaceAreNarrow() {
        assertTrue(Modifier.isPublic(SafeFinding.class.getModifiers()));
        assertTrue(Modifier.isFinal(SafeFinding.class.getModifiers()));
        Constructor<?>[] constructors = SafeFinding.class.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertEquals(0, constructors[0].getModifiers());

        Set<String> publicMethods = Arrays.stream(SafeFinding.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .filter(method -> !method.isBridge())
                .map(Method::getName)
                .collect(Collectors.toSet());
        assertEquals(
                Set.of(
                        "detectorId",
                        "severity",
                        "repositoryRelativePath",
                        "line",
                        "column",
                        "fingerprint",
                        "message",
                        "compareTo",
                        "equals",
                        "hashCode",
                        "toString"),
                publicMethods);
    }

    @Test
    void factoryHasOnlyTheRequiredPublicEntryPointAndNoState() throws Exception {
        assertTrue(Modifier.isPublic(SafeFindingFactory.class.getModifiers()));
        assertTrue(Modifier.isFinal(SafeFindingFactory.class.getModifiers()));
        assertEquals(0, SafeFindingFactory.class.getDeclaredFields().length);
        assertEquals(1, SafeFindingFactory.class.getDeclaredConstructors().length);
        assertTrue(Modifier.isPrivate(
                SafeFindingFactory.class.getDeclaredConstructors()[0].getModifiers()));

        List<Method> publicMethods = Arrays.stream(SafeFindingFactory.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toList();
        assertEquals(1, publicMethods.size());
        Method create = publicMethods.getFirst();
        assertEquals("create", create.getName());
        assertEquals(SafeFinding.class, create.getReturnType());
        assertEquals(
                List.of(LoadedFixture.class, String.class, int.class),
                List.of(create.getParameterTypes()));
        assertTrue(Modifier.isStatic(create.getModifiers()));
    }

    @Test
    void fingerprintUtilityIsPackagePrivateFinalAndStateless() {
        assertFalse(Modifier.isPublic(FingerprintV1.class.getModifiers()));
        assertTrue(Modifier.isFinal(FingerprintV1.class.getModifiers()));
        assertEquals(0, FingerprintV1.class.getDeclaredFields().length);
        assertEquals(1, FingerprintV1.class.getDeclaredConstructors().length);
        assertTrue(Modifier.isPrivate(
                FingerprintV1.class.getDeclaredConstructors()[0].getModifiers()));

        Method compute = Arrays.stream(FingerprintV1.class.getDeclaredMethods())
                .filter(method -> method.getName().equals("compute"))
                .findFirst()
                .orElseThrow();
        assertEquals(
                List.of(String.class, String.class, int.class, int.class),
                List.of(compute.getParameterTypes()));
        assertFalse(Modifier.isPublic(compute.getModifiers()));
        assertTrue(Modifier.isStatic(compute.getModifiers()));
    }

    @Test
    void executionProducesNoConsoleOutput() throws Exception {
        Path root = Files.createDirectory(temporaryDirectory.resolve("repository"));
        Path file = root.resolve("fixtures/item.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "placeholder", UTF_8);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        SafeFinding finding;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            LoadedFixture fixture =
                    FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures/item.txt")))
                            .getFirst();
            finding = SafeFindingFactory.create(fixture, "email", 0);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertEquals("email", finding.detectorId());
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void failuresUseFixedMessagesWithoutCausesOrSuppressedExceptions() throws Exception {
        LoadedFixture fixture = load("fixtures/item.txt", "a\uD83D\uDE00b");
        List<Throwable> failures = List.of(
                assertThrows(
                        NullPointerException.class,
                        () -> SafeFindingFactory.create(null, "email", 0)),
                assertThrows(
                        NullPointerException.class,
                        () -> SafeFindingFactory.create(fixture, null, 0)),
                assertThrows(
                        IllegalArgumentException.class,
                        () -> SafeFindingFactory.create(fixture, "unknown", 0)),
                assertThrows(
                        IllegalArgumentException.class,
                        () -> SafeFindingFactory.create(fixture, "email", 2)),
                FingerprintV1.algorithmUnavailable());
        List<String> messages = failures.stream().map(Throwable::getMessage).toList();

        assertEquals(
                List.of(
                        "fixture is required",
                        "detector ID is required",
                        "unsupported detector ID",
                        "invalid candidate start",
                        "fingerprint algorithm unavailable"),
                messages);
        for (Throwable failure : failures) {
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
            assertFalse(failure.toString().contains(fixture.relativePath()));
            assertFalse(failure.toString().contains(fixture.content()));
        }
    }

    @Test
    void repeatedExecutionAddsNoRetainedStaticOrInstanceInputState() throws Exception {
        LoadedFixture first = load("fixtures/first.txt", "placeholder-one");
        LoadedFixture second = load("fixtures/second.txt", "placeholder-two");

        SafeFindingFactory.create(first, "email", 0);
        SafeFindingFactory.create(second, "email", 0);

        assertEquals(0, SafeFindingFactory.class.getDeclaredFields().length);
        assertEquals(0, FingerprintV1.class.getDeclaredFields().length);
        for (Field field : SafeFinding.class.getDeclaredFields()) {
            assertFalse(LoadedFixture.class.isAssignableFrom(field.getType()));
            assertFalse(field.getType().isArray());
            assertFalse(java.nio.Buffer.class.isAssignableFrom(field.getType()));
            assertFalse(StringBuilder.class.isAssignableFrom(field.getType()));
            assertFalse(java.security.MessageDigest.class.isAssignableFrom(field.getType()));
            assertFalse(java.time.Clock.class.isAssignableFrom(field.getType()));
            assertFalse(java.util.Random.class.isAssignableFrom(field.getType()));
            assertFalse(java.util.Locale.class.isAssignableFrom(field.getType()));
            assertFalse(Function.class.isAssignableFrom(field.getType()));
        }
    }

    private LoadedFixture load(String relativePath, String content) throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        Path fixture = root.resolve(relativePath);
        Files.createDirectories(fixture.getParent());
        Files.writeString(fixture, content, UTF_8);
        return FixtureSelector.selectAndLoad(root, List.of(Path.of(relativePath))).getFirst();
    }
}
