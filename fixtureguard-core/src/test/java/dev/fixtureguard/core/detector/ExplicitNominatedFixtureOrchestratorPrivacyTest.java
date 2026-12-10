package dev.fixtureguard.core.detector;

import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExplicitNominatedFixtureOrchestratorPrivacyTest {
    private static final long UNSUPPORTED_ENCODED_BYTES = 8_388_609L;

    @TempDir
    Path temporaryDirectory;

    @Test
    void utilityHasExactlyTheRequiredApiAndNoState() throws Exception {
        Class<?> type = ExplicitNominatedFixtureOrchestrator.class;
        assertTrue(Modifier.isPublic(type.getModifiers()));
        assertTrue(Modifier.isFinal(type.getModifiers()));
        assertEquals(0, type.getDeclaredFields().length);
        assertEquals(0, type.getDeclaredClasses().length);

        Constructor<?>[] constructors = type.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertEquals(0, constructors[0].getParameterCount());

        Method[] methods = type.getDeclaredMethods();
        assertEquals(1, methods.length);
        Method createFindings = methods[0];
        assertEquals("createFindings", createFindings.getName());
        assertTrue(Modifier.isPublic(createFindings.getModifiers()));
        assertTrue(Modifier.isStatic(createFindings.getModifiers()));
        assertEquals(List.class, createFindings.getReturnType());
        assertEquals(
                List.of(Path.class, List.class, Set.class),
                List.of(createFindings.getParameterTypes()));
        assertEquals(
                List.of(FixtureSelectionException.class),
                List.of(createFindings.getExceptionTypes()));
    }

    @Test
    void successfulFindingsExposeOnlySafeFieldsAndExecutionIsSilent() throws Exception {
        String controlledValue = "controlled-facade-marker-maple-743";
        String fragment = controlledValue.substring(0, 20);
        Path root = repository();
        write(root, "fixtures/item.txt", controlledValue + "\nsafe@fixture.dev");
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        List<SafeFinding> findings;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            findings = ExplicitNominatedFixtureOrchestrator.createFindings(
                    root,
                    List.of(Path.of("fixtures/item.txt")),
                    Set.of(EmailDetector.ID));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertEquals(1, findings.size());
        assertTrue(findings.stream().allMatch(SafeFinding.class::isInstance));
        assertEquals(
                Set.of(
                        "detectorId",
                        "severity",
                        "repositoryRelativePath",
                        "line",
                        "column",
                        "fingerprint",
                        "message"),
                Arrays.stream(SafeFinding.class.getDeclaredFields())
                        .map(field -> field.getName())
                        .collect(Collectors.toSet()));
        for (String surface : List.of(
                findings.toString(),
                findings.getFirst().toString(),
                findings.getFirst().fingerprint(),
                findings.getFirst().message())) {
            assertFalse(surface.contains(controlledValue));
            assertFalse(surface.contains(fragment));
            assertFalse(surface.contains(root.toAbsolutePath().toString()));
        }
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void selectionAndDetectorFailuresRemainSafeAndSilent() throws Exception {
        String controlledValue = "controlled-failure-marker-willow-859";
        String fragment = controlledValue.substring(0, 21);
        Path root = repository();
        Path invalid = root.resolve("fixtures/invalid.txt");
        Files.createDirectories(invalid.getParent());
        byte[] prefix = controlledValue.getBytes(UTF_8);
        byte[] invalidBytes = Arrays.copyOf(prefix, prefix.length + 2);
        invalidBytes[invalidBytes.length - 2] = (byte) 0xc3;
        invalidBytes[invalidBytes.length - 1] = (byte) 0x28;
        Files.write(invalid, invalidBytes);
        Path oversized = root.resolve("fixtures/oversized.txt");
        writeOversized(oversized, controlledValue);
        write(root, "fixtures/valid.txt", controlledValue + "\nsafe@fixture.dev");
        String absoluteRoot = root.toAbsolutePath().toString();
        String observedSize = Long.toString(Files.size(oversized));
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        FixtureSelectionException invalidFailure;
        FixtureSelectionException oversizedFailure;
        IllegalArgumentException detectorFailure;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            invalidFailure = assertThrows(
                    FixtureSelectionException.class,
                    () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                            root,
                            List.of(Path.of("fixtures/invalid.txt")),
                            Set.of(EmailDetector.ID)));
            oversizedFailure = assertThrows(
                    FixtureSelectionException.class,
                    () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                            root,
                            List.of(Path.of("fixtures/oversized.txt")),
                            Set.of(EmailDetector.ID)));
            detectorFailure = assertThrows(
                    IllegalArgumentException.class,
                    () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                            root,
                            List.of(Path.of("fixtures/valid.txt")),
                            Set.of("unsupported")));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertEquals(INVALID_UTF8, invalidFailure.error());
        assertEquals(UNSUPPORTED_OVERSIZED_INPUT, oversizedFailure.error());
        assertEquals("unsupported detector ID", detectorFailure.getMessage());
        for (Throwable failure : List.of(invalidFailure, oversizedFailure, detectorFailure)) {
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
            assertFalse(failure.toString().contains(controlledValue));
            assertFalse(failure.toString().contains(fragment));
            assertFalse(failure.toString().contains(absoluteRoot));
            assertFalse(failure.toString().contains(observedSize));
        }
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void emptyAndNonemptyResultsRemainImmutable() throws Exception {
        Path emptyRoot = repository();
        write(emptyRoot, "fixtures/empty.txt", "placeholder only");
        Path findingRoot = repository();
        write(findingRoot, "fixtures/finding.txt", "safe@fixture.dev");

        List<SafeFinding> empty = ExplicitNominatedFixtureOrchestrator.createFindings(
                emptyRoot,
                List.of(Path.of("fixtures/empty.txt")),
                Set.of(EmailDetector.ID));
        List<SafeFinding> nonempty = ExplicitNominatedFixtureOrchestrator.createFindings(
                findingRoot,
                List.of(Path.of("fixtures/finding.txt")),
                Set.of(EmailDetector.ID));

        assertTrue(empty.isEmpty());
        assertFalse(nonempty.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> empty.add(null));
        assertThrows(UnsupportedOperationException.class, () -> nonempty.add(null));
    }

    @Test
    void publicSurfaceAddsNoThresholdConfigurationOrDefaultPolicy() {
        Class<?> type = ExplicitNominatedFixtureOrchestrator.class;
        String surface = (type.getName()
                        + Arrays.toString(type.getDeclaredFields())
                        + Arrays.toString(type.getDeclaredConstructors())
                        + Arrays.toString(type.getDeclaredMethods()))
                .toLowerCase();

        for (String prohibited : List.of(
                "threshold",
                "maximum",
                "configuration",
                "defaultdetector",
                "policy",
                "waiver",
                "report",
                "renderer",
                "completion",
                "exitmapping",
                "adapter")) {
            assertFalse(surface.contains(prohibited));
        }
    }

    private Path repository() throws IOException {
        return Files.createTempDirectory(temporaryDirectory, "repository-");
    }

    private static Path write(Path root, String relativePath, String content) throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, UTF_8);
    }

    private static void writeOversized(Path file, String prefix) throws IOException {
        Files.createDirectories(file.getParent());
        byte[] prefixBytes = prefix.getBytes(UTF_8);
        byte[] buffer = new byte[8192];
        Arrays.fill(buffer, (byte) 'x');
        try (OutputStream output = Files.newOutputStream(file)) {
            output.write(prefixBytes);
            long remaining = UNSUPPORTED_ENCODED_BYTES - prefixBytes.length;
            while (remaining > 0L) {
                int count = (int) Math.min((long) buffer.length, remaining);
                output.write(buffer, 0, count);
                remaining -= count;
            }
        }
    }
}
