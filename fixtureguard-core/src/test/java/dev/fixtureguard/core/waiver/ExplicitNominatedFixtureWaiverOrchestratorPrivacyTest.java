package dev.fixtureguard.core.waiver;

import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.detector.ExplicitNominatedFixtureOrchestrator;
import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExplicitNominatedFixtureWaiverOrchestratorPrivacyTest {
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void utilityHasExactlyTheRequiredApiAndNoState() throws Exception {
        Class<?> type = ExplicitNominatedFixtureWaiverOrchestrator.class;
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
        Method evaluate = methods[0];
        assertEquals("evaluate", evaluate.getName());
        assertTrue(Modifier.isPublic(evaluate.getModifiers()));
        assertTrue(Modifier.isStatic(evaluate.getModifiers()));
        assertEquals(List.class, evaluate.getReturnType());
        assertEquals(
                List.of(Path.class, List.class, Set.class, List.class, LocalDate.class),
                List.of(evaluate.getParameterTypes()));
        assertEquals(
                List.of(FixtureSelectionException.class),
                List.of(evaluate.getExceptionTypes()));
    }

    @Test
    void successfulSurfacesExposeOnlyTheEightSafeFieldsAndRemainSilent() throws Exception {
        String controlledContent = "controlled-composition-marker-maple-743";
        String controlledReason = "controlled-policy-marker-willow-859";
        String expirySource = new String("2026-04-30");
        Path root = repository();
        write(root, "fixtures/item.txt", controlledContent + "\nalpha@fixture.dev");
        List<Path> nominations = List.of(Path.of("fixtures/item.txt"));
        List<SafeFinding> source = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, nominations, Set.of("email"));
        ExactFingerprintWaiver waiver = ExactFingerprintWaiver.create(
                source.getFirst().fingerprint(), controlledReason, expirySource);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        List<EvaluatedFinding> findings;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            findings = ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                    root, nominations, Set.of("email"), List.of(waiver), REFERENCE_DATE);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertEquals(1, findings.size());
        assertTrue(findings.stream().allMatch(EvaluatedFinding.class::isInstance));
        assertEquals(
                Set.of(
                        "detectorId",
                        "severity",
                        "repositoryRelativePath",
                        "line",
                        "column",
                        "fingerprint",
                        "waiverState",
                        "message"),
                Arrays.stream(EvaluatedFinding.class.getDeclaredMethods())
                        .filter(method -> Modifier.isPublic(method.getModifiers()))
                        .filter(method -> method.getParameterCount() == 0)
                        .filter(method -> !Set.of("toString", "hashCode")
                                .contains(method.getName()))
                        .map(Method::getName)
                        .collect(Collectors.toSet()));
        List<String> surfaces = List.of(
                findings.toString(),
                findings.getFirst().toString(),
                findings.getFirst().detectorId(),
                findings.getFirst().severity(),
                findings.getFirst().repositoryRelativePath(),
                findings.getFirst().fingerprint(),
                findings.getFirst().waiverState().name(),
                findings.getFirst().message());
        for (String surface : surfaces) {
            assertFalse(surface.contains(controlledContent));
            assertFalse(surface.contains(controlledReason));
            assertFalse(surface.contains(expirySource));
            assertFalse(surface.contains(root.toAbsolutePath().toString()));
        }
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void delegatedFailuresRemainExactSafeAndSilent() throws Exception {
        String controlledFixtureContent = "controlled-failure-marker-cedar-421";
        String controlledReason = "controlled-policy-marker-birch-615";
        String expirySource = new String("2026-04-30");
        Path root = repository();
        Path invalid = root.resolve("fixtures/invalid.txt");
        Files.createDirectories(invalid.getParent());
        byte[] prefix = controlledFixtureContent.getBytes(UTF_8);
        byte[] invalidBytes = Arrays.copyOf(prefix, prefix.length + 2);
        invalidBytes[invalidBytes.length - 2] = (byte) 0xc3;
        invalidBytes[invalidBytes.length - 1] = (byte) 0x28;
        Files.write(invalid, invalidBytes);
        write(root, "fixtures/valid.txt", controlledFixtureContent + "\nalpha@fixture.dev");
        List<Path> validNominations = List.of(Path.of("fixtures/valid.txt"));
        List<SafeFinding> source = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, validNominations, Set.of("email"));
        ExactFingerprintWaiver waiver = ExactFingerprintWaiver.create(
                source.getFirst().fingerprint(), controlledReason, expirySource);
        List<ExactFingerprintWaiver> containingNullWaiver =
                Arrays.asList(waiver, null);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        FixtureSelectionException selectionFailure;
        IllegalArgumentException detectorFailure;
        IllegalArgumentException waiverFailure;
        NullPointerException missingWaiversFailure;
        NullPointerException missingWaiverMemberFailure;
        NullPointerException missingReferenceFailure;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            selectionFailure = assertThrows(
                    FixtureSelectionException.class,
                    () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                            root,
                            List.of(Path.of("fixtures/invalid.txt")),
                            Set.of("email"),
                            List.of(),
                            REFERENCE_DATE));
            detectorFailure = assertThrows(
                    IllegalArgumentException.class,
                    () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                            root,
                            validNominations,
                            Set.of("unsupported"),
                            List.of(waiver, waiver),
                            null));
            waiverFailure = assertThrows(
                    IllegalArgumentException.class,
                    () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                            root,
                            validNominations,
                            Set.of("email"),
                            List.of(waiver, waiver),
                            REFERENCE_DATE));
            missingWaiversFailure = assertThrows(
                    NullPointerException.class,
                    () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                            root,
                            validNominations,
                            Set.of("email"),
                            null,
                            REFERENCE_DATE));
            missingWaiverMemberFailure = assertThrows(
                    NullPointerException.class,
                    () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                            root,
                            validNominations,
                            Set.of("email"),
                            containingNullWaiver,
                            REFERENCE_DATE));
            missingReferenceFailure = assertThrows(
                    NullPointerException.class,
                    () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                            root,
                            validNominations,
                            Set.of("email"),
                            List.of(waiver),
                            null));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertEquals(INVALID_UTF8, selectionFailure.error());
        assertEquals("unsupported detector ID", detectorFailure.getMessage());
        assertEquals("duplicate waiver fingerprint", waiverFailure.getMessage());
        assertEquals("waivers are required", missingWaiversFailure.getMessage());
        assertEquals("waiver is required", missingWaiverMemberFailure.getMessage());
        assertEquals("reference date is required", missingReferenceFailure.getMessage());
        for (Throwable failure : List.of(
                selectionFailure,
                detectorFailure,
                waiverFailure,
                missingWaiversFailure,
                missingWaiverMemberFailure,
                missingReferenceFailure)) {
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
            assertFalse(failure.toString().contains(controlledFixtureContent));
            assertFalse(failure.toString().contains(controlledReason));
            assertFalse(failure.toString().contains(expirySource));
            assertFalse(failure.toString().contains(root.toAbsolutePath().toString()));
            assertFalse(failure.toString().contains(source.getFirst().fingerprint()));
        }
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void emptyAndNonemptyResultsRemainImmutable() throws Exception {
        Path emptyRoot = repository();
        write(emptyRoot, "fixtures/empty.txt", "placeholder only");
        Path findingRoot = repository();
        write(findingRoot, "fixtures/finding.txt", "alpha@fixture.dev");

        List<EvaluatedFinding> empty =
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        emptyRoot,
                        List.of(Path.of("fixtures/empty.txt")),
                        Set.of("email"),
                        List.of(),
                        REFERENCE_DATE);
        List<EvaluatedFinding> nonempty =
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        findingRoot,
                        List.of(Path.of("fixtures/finding.txt")),
                        Set.of("email"),
                        List.of(),
                        REFERENCE_DATE);

        assertTrue(empty.isEmpty());
        assertFalse(nonempty.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> empty.add(null));
        assertThrows(UnsupportedOperationException.class, () -> nonempty.add(null));
    }

    @Test
    void publicSurfaceAddsNoForbiddenPolicyTimeOutputOrInputBearingType() {
        Class<?> type = ExplicitNominatedFixtureWaiverOrchestrator.class;
        String surface = (type.getName()
                        + Arrays.toString(type.getDeclaredFields())
                        + Arrays.toString(type.getDeclaredConstructors())
                        + Arrays.toString(type.getDeclaredMethods()))
                .toLowerCase();

        for (String prohibited : List.of(
                "clock",
                "instant",
                "zone",
                "configuration",
                "parser",
                "report",
                "renderer",
                "completion",
                "exitmapping",
                "adapter",
                "loadedfixture",
                "safefinding",
                "content",
                "candidate",
                "snippet",
                "throwable")) {
            assertFalse(surface.contains(prohibited));
        }
    }

    private Path repository() throws Exception {
        return Files.createTempDirectory(temporaryDirectory, "repository-");
    }

    private static Path write(Path root, String relativePath, String content) throws Exception {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, UTF_8);
    }
}
