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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExplicitFixtureBatchOrchestratorPrivacyTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void utilityHasExactlyTheRequiredPublicEntryPointAndNoState() {
        assertTrue(Modifier.isPublic(ExplicitFixtureBatchOrchestrator.class.getModifiers()));
        assertTrue(Modifier.isFinal(ExplicitFixtureBatchOrchestrator.class.getModifiers()));
        assertEquals(0, ExplicitFixtureBatchOrchestrator.class.getDeclaredFields().length);

        Constructor<?>[] constructors =
                ExplicitFixtureBatchOrchestrator.class.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));

        List<Method> publicMethods = Arrays.stream(
                        ExplicitFixtureBatchOrchestrator.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toList();
        assertEquals(1, publicMethods.size());
        Method createFindings = publicMethods.getFirst();
        assertEquals("createFindings", createFindings.getName());
        assertEquals(List.class, createFindings.getReturnType());
        assertEquals(
                List.of(List.class, Set.class),
                List.of(createFindings.getParameterTypes()));
        assertTrue(Modifier.isStatic(createFindings.getModifiers()));
    }

    @Test
    void resultsExposeOnlySafeFindingsAndExecutionIsSilent() throws Exception {
        String controlledValue = "controlled-batch-marker-cedar-631";
        String fragment = controlledValue.substring(0, 18);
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
            findings = ExplicitFixtureBatchOrchestrator.createFindings(
                    List.of(fixture), Set.of(EmailDetector.ID));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertEquals(1, findings.size());
        assertTrue(findings.stream().allMatch(SafeFinding.class::isInstance));
        assertThrows(
                UnsupportedOperationException.class,
                () -> findings.add(findings.getFirst()));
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
    void failuresHaveFixedSafeShapeWithoutCausesOrSuppressedExceptions() throws Exception {
        LoadedFixture fixture = load("fixtures/failure.txt", "placeholder only");
        List<LoadedFixture> containingNull = new ArrayList<>();
        containingNull.add(fixture);
        containingNull.add(null);
        Set<String> detectorIdsContainingNull = new HashSet<>();
        detectorIdsContainingNull.add(EmailDetector.ID);
        detectorIdsContainingNull.add(null);
        List<Throwable> failures = List.of(
                assertThrows(
                        NullPointerException.class,
                        () -> ExplicitFixtureBatchOrchestrator.createFindings(
                                null, Set.of(EmailDetector.ID))),
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ExplicitFixtureBatchOrchestrator.createFindings(
                                List.of(), Set.of(EmailDetector.ID))),
                assertThrows(
                        NullPointerException.class,
                        () -> ExplicitFixtureBatchOrchestrator.createFindings(
                                containingNull, null)),
                assertThrows(
                        NullPointerException.class,
                        () -> ExplicitFixtureBatchOrchestrator.createFindings(
                                List.of(fixture), null)),
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ExplicitFixtureBatchOrchestrator.createFindings(
                                List.of(fixture), Set.of())),
                assertThrows(
                        NullPointerException.class,
                        () -> ExplicitFixtureBatchOrchestrator.createFindings(
                                List.of(fixture), detectorIdsContainingNull)),
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ExplicitFixtureBatchOrchestrator.createFindings(
                                List.of(fixture), Set.of("not-enabled"))));
        Set<String> fixedMessages = Set.of(
                "fixtures are required",
                "at least one fixture is required",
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
            assertFalse(failure.toString()
                    .contains(temporaryDirectory.toAbsolutePath().toString()));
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
