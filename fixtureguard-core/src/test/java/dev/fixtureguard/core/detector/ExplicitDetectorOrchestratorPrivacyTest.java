package dev.fixtureguard.core.detector;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExplicitDetectorOrchestratorPrivacyTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void utilityHasOnlyTheRequiredPublicEntryPointAndNoState() {
        assertTrue(Modifier.isPublic(ExplicitDetectorOrchestrator.class.getModifiers()));
        assertTrue(Modifier.isFinal(ExplicitDetectorOrchestrator.class.getModifiers()));
        assertEquals(0, ExplicitDetectorOrchestrator.class.getDeclaredFields().length);

        Constructor<?>[] constructors =
                ExplicitDetectorOrchestrator.class.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));

        List<Method> publicMethods = Arrays.stream(
                        ExplicitDetectorOrchestrator.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toList();
        assertEquals(1, publicMethods.size());
        Method createFindings = publicMethods.getFirst();
        assertEquals("createFindings", createFindings.getName());
        assertEquals(List.class, createFindings.getReturnType());
        assertEquals(
                List.of(LoadedFixture.class, Set.class),
                List.of(createFindings.getParameterTypes()));
        assertTrue(Modifier.isStatic(createFindings.getModifiers()));
    }

    @Test
    void findingsDoNotExposeFixtureContentAndExecutionIsSilent() throws Exception {
        String controlledValue = "controlled-orchestration-marker-spruce-517";
        String fragment = controlledValue.substring(0, 21);
        Path root = Files.createDirectory(temporaryDirectory.resolve("repository"));
        Path file = root.resolve("fixtures/item.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, controlledValue + "\nsafe@fixture.dev", UTF_8);
        LoadedFixture fixture =
                FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures/item.txt")))
                        .getFirst();
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        List<SafeFinding> findings;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            findings = ExplicitDetectorOrchestrator.createFindings(
                    fixture, Set.of(EmailDetector.ID));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertEquals(1, findings.size());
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
    void sameLocationReplacementPreservesSafeIdentity() throws Exception {
        LoadedFixture firstFixture = load("fixtures/value.txt", "alpha@fixture.dev");
        LoadedFixture secondFixture = load("fixtures/value.txt", "bravo@fixture.dev");

        SafeFinding first = ExplicitDetectorOrchestrator.createFindings(
                        firstFixture, Set.of(EmailDetector.ID))
                .getFirst();
        SafeFinding second = ExplicitDetectorOrchestrator.createFindings(
                        secondFixture, Set.of(EmailDetector.ID))
                .getFirst();

        assertEquals(first.line(), second.line());
        assertEquals(first.column(), second.column());
        assertEquals(first.fingerprint(), second.fingerprint());
    }

    @Test
    void failuresHaveFixedSafeShapeWithoutCausesOrSuppressedExceptions() throws Exception {
        LoadedFixture fixture = load("fixtures/failure.txt", "placeholder only");
        Set<String> containingNull = new HashSet<>();
        containingNull.add(EmailDetector.ID);
        containingNull.add(null);
        List<Throwable> failures = List.of(
                assertThrows(
                        NullPointerException.class,
                        () -> ExplicitDetectorOrchestrator.createFindings(
                                null, Set.of(EmailDetector.ID))),
                assertThrows(
                        NullPointerException.class,
                        () -> ExplicitDetectorOrchestrator.createFindings(fixture, null)),
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ExplicitDetectorOrchestrator.createFindings(fixture, Set.of())),
                assertThrows(
                        NullPointerException.class,
                        () -> ExplicitDetectorOrchestrator.createFindings(
                                fixture, containingNull)),
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ExplicitDetectorOrchestrator.createFindings(
                                fixture, Set.of(EmailDetector.ID, "not-enabled"))));
        Set<String> fixedMessages = Set.of(
                "fixture is required",
                "detector IDs are required",
                "at least one detector ID is required",
                "detector ID is required",
                "unsupported detector ID");

        for (Throwable failure : failures) {
            assertTrue(fixedMessages.contains(failure.getMessage()));
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
            assertFalse(failure.toString().contains(fixture.relativePath()));
            assertFalse(failure.toString().contains(fixture.content()));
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
