package dev.fixtureguard.core.waiver;

import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ZERO_SELECTED_FILES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.detector.ExplicitNominatedFixtureOrchestrator;
import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExplicitNominatedFixtureWaiverOrchestratorTest {
    private static final long UNSUPPORTED_ENCODED_BYTES = 8_388_609L;
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void equalsDirectCompositionForMultipleNominationsDetectorsAndStates() throws Exception {
        Path root = repository();
        write(root, "fixtures/a-first.txt", "alpha@fixture.dev\nbravo@fixture.dev");
        write(root, "fixtures/z-last.txt", "11.22.33.44\n0124567891");
        List<Path> nominations =
                List.of(Path.of("fixtures/z-last.txt"), Path.of("fixtures/a-first.txt"));
        Set<String> detectorIds = Set.of("email", "public_ipv4", "fr_phone");
        List<SafeFinding> findings = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, nominations, detectorIds);
        assertEquals(4, findings.size());
        List<ExactFingerprintWaiver> waivers = List.of(
                waiver(findings.get(0).fingerprint(), "2026-05-01"),
                waiver(findings.get(1).fingerprint(), "2026-04-30"),
                waiver(findings.get(2).fingerprint(), "2026-04-29"),
                waiver("fgfp1:" + "0".repeat(64), "2026-05-01"));
        List<EvaluatedFinding> expected =
                ExactFingerprintWaiverEvaluator.evaluate(findings, waivers, REFERENCE_DATE);

        List<EvaluatedFinding> actual =
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, detectorIds, waivers, REFERENCE_DATE);

        assertEquals(expected, actual);
        assertEquals(
                List.of(
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.EXPIRED,
                        EvaluatedFinding.WaiverState.UNWAIVED),
                actual.stream().map(EvaluatedFinding::waiverState).toList());
        assertFindingValuesPreserved(findings, actual);
    }

    @Test
    void isIndependentOfNominationDetectorAndWaiverIterationOrder() throws Exception {
        Path root = repository();
        write(root, "fixtures/a-first.txt", "alpha@fixture.dev");
        write(root, "fixtures/z-last.txt", "11.22.33.44");
        List<Path> forward =
                List.of(Path.of("fixtures/a-first.txt"), Path.of("fixtures/z-last.txt"));
        List<Path> reverse =
                List.of(Path.of("fixtures/z-last.txt"), Path.of("fixtures/a-first.txt"));
        Set<String> forwardDetectors = Set.of("email", "public_ipv4");
        Set<String> reverseDetectors =
                new LinkedHashSet<>(List.of("public_ipv4", "email"));
        List<SafeFinding> findings = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, forward, forwardDetectors);
        List<ExactFingerprintWaiver> forwardWaivers = List.of(
                waiver(findings.get(0).fingerprint(), "2026-04-30"),
                waiver(findings.get(1).fingerprint(), "2026-04-29"));
        List<ExactFingerprintWaiver> reverseWaivers =
                List.of(forwardWaivers.get(1), forwardWaivers.get(0));

        List<EvaluatedFinding> first =
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, forward, forwardDetectors, forwardWaivers, REFERENCE_DATE);
        List<EvaluatedFinding> second =
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, reverse, reverseDetectors, reverseWaivers, REFERENCE_DATE);

        assertEquals(first, second);
        assertTrue(isNaturallySorted(first));
    }

    @Test
    void overlappingNominationsRemainSelectorDeduplicated() throws Exception {
        Path root = repository();
        write(root, "fixtures/one.txt", "alpha@fixture.dev");
        write(root, "fixtures/two.txt", "bravo@fixture.dev");
        List<Path> nominations = List.of(
                Path.of("fixtures"),
                Path.of("fixtures/one.txt"),
                Path.of("fixtures"),
                Path.of("fixtures/two.txt"));

        List<EvaluatedFinding> findings =
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);

        assertEquals(2, findings.size());
        assertEquals(
                2L,
                findings.stream()
                        .map(EvaluatedFinding::repositoryRelativePath)
                        .distinct()
                        .count());
    }

    @Test
    void zeroFindingsStillValidateWaiversAndReturnImmutableSuccess() throws Exception {
        Path root = repository();
        write(root, "fixtures/none.txt", "placeholder only");
        List<Path> nominations = List.of(Path.of("fixtures/none.txt"));

        List<EvaluatedFinding> empty =
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);
        ExactFingerprintWaiver duplicate =
                waiver("fgfp1:" + "0".repeat(64), "2026-04-30");
        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root,
                        nominations,
                        Set.of("email"),
                        List.of(duplicate, duplicate),
                        REFERENCE_DATE));

        assertTrue(empty.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> empty.add(null));
        assertEquals("duplicate waiver fingerprint", failure.getMessage());
    }

    @Test
    void selectionFailuresPrecedeDetectorAndWaiverValidation() throws Exception {
        Path root = repository();
        ExactFingerprintWaiver duplicate =
                waiver("fgfp1:" + "0".repeat(64), "2026-04-30");
        List<Path> missing = List.of(Path.of("fixtures/missing.txt"));

        FixtureSelectionException detectorFailure = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root,
                        missing,
                        Set.of("unsupported"),
                        List.of(duplicate, duplicate),
                        null));
        FixtureSelectionException nullArgumentsFailure = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, missing, null, null, null));

        assertEquals(MISSING_NOMINATION, detectorFailure.error());
        assertEquals(MISSING_NOMINATION, nullArgumentsFailure.error());
    }

    @Test
    void detectorFailuresPrecedeWaiverAndReferenceValidationAfterSelection() throws Exception {
        Path root = repository();
        write(root, "fixtures/valid.txt", "placeholder only");
        List<Path> nominations = List.of(Path.of("fixtures/valid.txt"));

        IllegalArgumentException unsupported = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, Set.of("unsupported"), null, null));
        NullPointerException missingDetectorSet = assertThrows(
                NullPointerException.class,
                () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, null, null, null));

        assertEquals("unsupported detector ID", unsupported.getMessage());
        assertEquals("detector IDs are required", missingDetectorSet.getMessage());
    }

    @Test
    void successfulFindingCreationPreservesEvaluatorDiagnostics() throws Exception {
        Path root = repository();
        write(root, "fixtures/finding.txt", "alpha@fixture.dev");
        List<Path> nominations = List.of(Path.of("fixtures/finding.txt"));
        List<SafeFinding> findings = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, nominations, Set.of("email"));
        ExactFingerprintWaiver waiver =
                waiver(findings.getFirst().fingerprint(), "2026-04-30");
        List<ExactFingerprintWaiver> containingNullWaiver =
                Arrays.asList(waiver, null);

        NullPointerException missingWaivers = assertThrows(
                NullPointerException.class,
                () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, Set.of("email"), null, REFERENCE_DATE));
        NullPointerException missingWaiverMember = assertThrows(
                NullPointerException.class,
                () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root,
                        nominations,
                        Set.of("email"),
                        containingNullWaiver,
                        REFERENCE_DATE));
        NullPointerException missingReference = assertThrows(
                NullPointerException.class,
                () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, Set.of("email"), List.of(waiver), null));
        IllegalArgumentException duplicates = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root,
                        nominations,
                        Set.of("email"),
                        List.of(waiver, waiver),
                        REFERENCE_DATE));

        assertEquals("waivers are required", missingWaivers.getMessage());
        assertEquals("waiver is required", missingWaiverMember.getMessage());
        assertNull(missingWaiverMember.getCause());
        assertEquals(0, missingWaiverMember.getSuppressed().length);
        assertEquals("reference date is required", missingReference.getMessage());
        assertEquals("duplicate waiver fingerprint", duplicates.getMessage());
    }

    @Test
    void preservesSelectionFailureCategoriesAndSafePaths() throws Exception {
        Path missingRoot = repository();
        assertSelectionFailure(
                missingRoot,
                List.of(Path.of("fixtures/missing.txt")),
                MISSING_NOMINATION,
                "fixtures/missing.txt");

        Path invalidRoot = repository();
        Path invalid = invalidRoot.resolve("fixtures/invalid.txt");
        Files.createDirectories(invalid.getParent());
        Files.write(invalid, new byte[] {(byte) 0xc3, (byte) 0x28});
        assertSelectionFailure(
                invalidRoot,
                List.of(Path.of("fixtures/invalid.txt")),
                INVALID_UTF8,
                "fixtures/invalid.txt");

        Path oversizedRoot = repository();
        writeAsciiBytes(
                oversizedRoot.resolve("fixtures/oversized.txt"),
                UNSUPPORTED_ENCODED_BYTES);
        assertSelectionFailure(
                oversizedRoot,
                List.of(Path.of("fixtures/oversized.txt")),
                UNSUPPORTED_OVERSIZED_INPUT,
                "fixtures/oversized.txt");

        Path emptyRoot = repository();
        write(emptyRoot, "fixtures/unsupported.bin", "placeholder only");
        assertSelectionFailure(
                emptyRoot,
                List.of(Path.of("fixtures")),
                ZERO_SELECTED_FILES,
                null);
    }

    @Test
    void repeatedSuccessAndDelegatedFailuresAreDeterministic() throws Exception {
        Path root = repository();
        write(root, "fixtures/finding.txt", "alpha@fixture.dev");
        List<Path> nominations = List.of(Path.of("fixtures/finding.txt"));
        List<SafeFinding> findings = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, nominations, Set.of("email"));
        ExactFingerprintWaiver waiver =
                waiver(findings.getFirst().fingerprint(), "2026-04-30");

        List<EvaluatedFinding> first =
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, Set.of("email"), List.of(waiver), REFERENCE_DATE);
        List<EvaluatedFinding> second =
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, Set.of("email"), List.of(waiver), REFERENCE_DATE);
        RuntimeException firstFailure = duplicateFailure(root, nominations, waiver);
        RuntimeException secondFailure = duplicateFailure(root, nominations, waiver);

        assertEquals(first, second);
        assertEquals(firstFailure.getClass(), secondFailure.getClass());
        assertEquals(firstFailure.getMessage(), secondFailure.getMessage());
    }

    private Path repository() throws IOException {
        return Files.createTempDirectory(temporaryDirectory, "repository-");
    }

    private static Path write(Path root, String relativePath, String content) throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, UTF_8);
    }

    private static void writeAsciiBytes(Path file, long byteCount) throws IOException {
        Files.createDirectories(file.getParent());
        byte[] buffer = new byte[8192];
        Arrays.fill(buffer, (byte) 'x');
        try (OutputStream output = Files.newOutputStream(file)) {
            long remaining = byteCount;
            while (remaining > 0L) {
                int count = (int) Math.min((long) buffer.length, remaining);
                output.write(buffer, 0, count);
                remaining -= count;
            }
        }
    }

    private static ExactFingerprintWaiver waiver(String fingerprint, String expiry) {
        return ExactFingerprintWaiver.create(fingerprint, "reviewed", expiry);
    }

    private static boolean isNaturallySorted(List<EvaluatedFinding> findings) {
        for (int index = 1; index < findings.size(); index++) {
            if (findings.get(index - 1).compareTo(findings.get(index)) > 0) {
                return false;
            }
        }
        return true;
    }

    private static void assertFindingValuesPreserved(
            List<SafeFinding> source, List<EvaluatedFinding> evaluated) {
        assertEquals(source.size(), evaluated.size());
        for (int index = 0; index < source.size(); index++) {
            SafeFinding finding = source.get(index);
            EvaluatedFinding result = evaluated.get(index);
            assertEquals(finding.detectorId(), result.detectorId());
            assertEquals(finding.severity(), result.severity());
            assertEquals(finding.repositoryRelativePath(), result.repositoryRelativePath());
            assertEquals(finding.line(), result.line());
            assertEquals(finding.column(), result.column());
            assertEquals(finding.fingerprint(), result.fingerprint());
            assertEquals(finding.message(), result.message());
        }
    }

    private static RuntimeException duplicateFailure(
            Path root, List<Path> nominations, ExactFingerprintWaiver waiver) {
        return assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root,
                        nominations,
                        Set.of("email"),
                        List.of(waiver, waiver),
                        REFERENCE_DATE));
    }

    private static void assertSelectionFailure(
            Path root,
            List<Path> nominations,
            dev.fixtureguard.core.selection.FixtureSelectionError expected,
            String expectedPath) {
        FixtureSelectionException failure = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE));
        assertEquals(expected, failure.error());
        assertEquals(expectedPath, failure.relativePath().orElse(null));
        assertFalse(failure.getMessage().isEmpty());
    }
}
