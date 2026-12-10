package dev.fixtureguard.core.report;

import static dev.fixtureguard.core.selection.FixtureSelectionError.ESCAPING_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_IO;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_REPOSITORY_ROOT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNREADABLE_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ZERO_SELECTED_FILES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import dev.fixtureguard.core.waiver.ExplicitNominatedFixtureWaiverOrchestrator;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExplicitNominatedFixtureReportOrchestratorTest {
    private static final long UNSUPPORTED_ENCODED_BYTES = 8_388_609L;
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void equalsManualCompositionForMultipleFilesDetectorsAndWaiverStates() throws Exception {
        Path root = repository();
        write(root, "fixtures/a-first.txt", "alpha@fixture.dev\nbravo@fixture.dev");
        write(root, "fixtures/z-last.txt", "11.22.33.44\n0124567891");
        List<Path> nominations =
                List.of(Path.of("fixtures/z-last.txt"), Path.of("fixtures/a-first.txt"));
        Set<String> detectorIds = Set.of("email", "public_ipv4", "fr_phone");
        List<EvaluatedFinding> unwaived =
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, detectorIds, List.of(), REFERENCE_DATE);
        assertEquals(4, unwaived.size());
        List<ExactFingerprintWaiver> waivers = List.of(
                waiver(unwaived.get(0).fingerprint(), "2026-05-01"),
                waiver(unwaived.get(1).fingerprint(), "2026-04-30"),
                waiver(unwaived.get(2).fingerprint(), "2026-04-29"),
                waiver("fgfp1:" + "0".repeat(64), "2026-05-01"));
        CanonicalReportV1 expected = CanonicalReportV1.create(
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        root, nominations, detectorIds, waivers, REFERENCE_DATE));

        CanonicalReportV1 actual =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, detectorIds, waivers, REFERENCE_DATE);

        assertReportsEqual(expected, actual);
        assertEquals(
                List.of(
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.EXPIRED,
                        EvaluatedFinding.WaiverState.UNWAIVED),
                actual.findings().stream().map(EvaluatedFinding::waiverState).toList());
        assertFalse(actual.isClean());
        assertSame(actual.findings(), actual.findings());
        assertTrue(isNaturallySorted(actual.findings()));
    }

    @Test
    void supportsDirectFileDirectoryAndRepeatedOverlappingNominations() throws Exception {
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
        List<Path> overlapping = List.of(
                Path.of("fixtures"),
                Path.of("fixtures/a-first.txt"),
                Path.of("fixtures"),
                Path.of("fixtures/z-last.txt"));

        CanonicalReportV1 files =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, forward, forwardDetectors, List.of(), REFERENCE_DATE);
        CanonicalReportV1 reversed =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, reverse, reverseDetectors, List.of(), REFERENCE_DATE);
        CanonicalReportV1 directory =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root,
                        List.of(Path.of("fixtures")),
                        forwardDetectors,
                        List.of(),
                        REFERENCE_DATE);
        CanonicalReportV1 deduplicated =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, overlapping, reverseDetectors, List.of(), REFERENCE_DATE);

        assertReportsEqual(files, reversed);
        assertReportsEqual(files, directory);
        assertReportsEqual(files, deduplicated);
        assertEquals(2, deduplicated.findings().size());
        assertEquals(
                2L,
                deduplicated.findings().stream()
                        .map(EvaluatedFinding::repositoryRelativePath)
                        .distinct()
                        .count());
    }

    @Test
    void createsCleanEmptyActiveOnlyUnwaivedExpiredMixedAndUnmatchedReports()
            throws Exception {
        Path emptyRoot = repository();
        write(emptyRoot, "fixtures/none.txt", "placeholder only");
        CanonicalReportV1 empty =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        emptyRoot,
                        List.of(Path.of("fixtures/none.txt")),
                        Set.of("email"),
                        List.of(),
                        REFERENCE_DATE);
        assertTrue(empty.findings().isEmpty());
        assertTrue(empty.isClean());

        Path root = repository();
        write(
                root,
                "fixtures/findings.txt",
                "alpha@fixture.dev\nbravo@fixture.dev\ncharlie@fixture.dev");
        List<Path> nominations = List.of(Path.of("fixtures/findings.txt"));
        Set<String> detectors = Set.of("email");
        CanonicalReportV1 unwaived =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, detectors, List.of(), REFERENCE_DATE);
        assertEquals(3, unwaived.findings().size());
        assertFalse(unwaived.isClean());
        assertTrue(unwaived.findings().stream()
                .allMatch(finding ->
                        finding.waiverState() == EvaluatedFinding.WaiverState.UNWAIVED));

        List<ExactFingerprintWaiver> activeWaivers = unwaived.findings().stream()
                .map(finding -> waiver(finding.fingerprint(), "2026-04-30"))
                .toList();
        List<ExactFingerprintWaiver> expiredWaivers = unwaived.findings().stream()
                .map(finding -> waiver(finding.fingerprint(), "2026-04-29"))
                .toList();
        CanonicalReportV1 active =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, detectors, activeWaivers, REFERENCE_DATE);
        CanonicalReportV1 expired =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, detectors, expiredWaivers, REFERENCE_DATE);
        CanonicalReportV1 mixed =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root,
                        nominations,
                        detectors,
                        List.of(activeWaivers.get(0), expiredWaivers.get(1)),
                        REFERENCE_DATE);
        CanonicalReportV1 unmatched =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root,
                        nominations,
                        detectors,
                        List.of(waiver("fgfp1:" + "0".repeat(64), "2026-04-30")),
                        REFERENCE_DATE);

        assertTrue(active.isClean());
        assertTrue(active.findings().stream()
                .allMatch(finding ->
                        finding.waiverState() == EvaluatedFinding.WaiverState.ACTIVE));
        assertFalse(expired.isClean());
        assertTrue(expired.findings().stream()
                .allMatch(finding ->
                        finding.waiverState() == EvaluatedFinding.WaiverState.EXPIRED));
        assertFalse(mixed.isClean());
        assertEquals(
                List.of(
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.EXPIRED,
                        EvaluatedFinding.WaiverState.UNWAIVED),
                mixed.findings().stream().map(EvaluatedFinding::waiverState).toList());
        assertReportsEqual(unwaived, unmatched);
    }

    @Test
    void preservesCandidateMultiplicityAndRepeatedEqualReportContract() throws Exception {
        Path root = repository();
        write(root, "fixtures/findings.txt", "alpha@fixture.dev\nalpha@fixture.dev");
        List<Path> nominations = List.of(Path.of("fixtures/findings.txt"));

        CanonicalReportV1 first =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);
        CanonicalReportV1 second =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);

        assertEquals(2, first.findings().size());
        assertReportsEqual(first, second);
        assertSame(first.findings(), first.findings());
        EvaluatedFinding finding = first.findings().getFirst();
        CanonicalReportV1 repeatedEqual = CanonicalReportV1.create(List.of(finding, finding));
        assertEquals(2, repeatedEqual.findings().size());
        assertSame(finding, repeatedEqual.findings().get(0));
        assertSame(finding, repeatedEqual.findings().get(1));
    }

    @Test
    void zeroFindingsStillRejectInvalidDuplicateAndNullWaiverInputs() throws Exception {
        Path root = repository();
        write(root, "fixtures/none.txt", "placeholder only");
        List<Path> nominations = List.of(Path.of("fixtures/none.txt"));
        ExactFingerprintWaiver duplicate =
                waiver("fgfp1:" + "0".repeat(64), "2026-04-30");
        List<ExactFingerprintWaiver> containingNull = Arrays.asList(duplicate, null);

        NullPointerException missingWaivers = assertThrows(
                NullPointerException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, Set.of("email"), null, REFERENCE_DATE));
        NullPointerException missingMember = assertThrows(
                NullPointerException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, Set.of("email"), containingNull, REFERENCE_DATE));
        IllegalArgumentException duplicates = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root,
                        nominations,
                        Set.of("email"),
                        List.of(duplicate, duplicate),
                        REFERENCE_DATE));
        NullPointerException missingReference = assertThrows(
                NullPointerException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, Set.of("email"), List.of(), null));
        IllegalArgumentException invalidWaiver = assertThrows(
                IllegalArgumentException.class,
                () -> ExactFingerprintWaiver.create("invalid", "reviewed", "2026-04-30"));

        assertFailure(missingWaivers, "waivers are required");
        assertFailure(missingMember, "waiver is required");
        assertFailure(duplicates, "duplicate waiver fingerprint");
        assertFailure(missingReference, "reference date is required");
        assertFailure(invalidWaiver, "invalid waiver fingerprint");
    }

    @Test
    void selectionFailuresPropagateWithoutPartialReports() throws Exception {
        Path missingRoot = repository();
        assertSelectionFailure(
                missingRoot,
                List.of(Path.of("fixtures/missing.txt")),
                MISSING_NOMINATION,
                "fixtures/missing.txt");

        Path zeroRoot = repository();
        write(zeroRoot, "fixtures/ignored.bin", "placeholder only");
        assertSelectionFailure(
                zeroRoot, List.of(Path.of("fixtures")), ZERO_SELECTED_FILES, null);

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
    }

    @Test
    void symlinkAndIncompleteFailuresPropagateWithoutReports() throws Exception {
        Path escapingRoot = repository();
        Path outside = temporaryDirectory.resolve("outside.txt");
        Files.writeString(outside, "placeholder only", UTF_8);
        Path escapingLink = escapingRoot.resolve("fixtures/outside.txt");
        Files.createDirectories(escapingLink.getParent());
        createSymlink(escapingLink, outside);
        assertSelectionFailure(
                escapingRoot,
                List.of(Path.of("fixtures")),
                ESCAPING_SYMLINK,
                "fixtures/outside.txt");

        Path incompleteRoot = repository();
        Path broken = incompleteRoot.resolve("fixtures/broken.txt");
        Files.createDirectories(broken.getParent());
        createSymlink(broken, Path.of("absent.txt"));
        assertSelectionFailure(
                incompleteRoot,
                List.of(Path.of("fixtures/broken.txt")),
                INCOMPLETE_IO,
                "fixtures/broken.txt");
    }

    @Test
    void unreadableInputFailurePropagatesWithoutReportOnPosix() throws Exception {
        Path root = repository();
        Path unreadable = write(root, "fixtures/private.txt", "placeholder only");
        FileStore store = Files.getFileStore(unreadable);
        if (!store.supportsFileAttributeView(PosixFileAttributeView.class)) {
            assumeTrue(false);
        }
        Set<PosixFilePermission> original = Files.getPosixFilePermissions(unreadable);
        try {
            try {
                Files.setPosixFilePermissions(unreadable, Set.of());
            } catch (UnsupportedOperationException | IOException | SecurityException exception) {
                assumeTrue(false);
            }
            assumeFalse(Files.isReadable(unreadable));
            assertSelectionFailure(
                    root,
                    List.of(Path.of("fixtures/private.txt")),
                    UNREADABLE_INPUT,
                    "fixtures/private.txt");
        } finally {
            Files.setPosixFilePermissions(unreadable, original);
        }
    }

    @Test
    void selectionAndDetectorFailuresPrecedeWaiverValidation() throws Exception {
        Path root = repository();
        ExactFingerprintWaiver duplicate =
                waiver("fgfp1:" + "0".repeat(64), "2026-04-30");
        List<Path> missing = List.of(Path.of("fixtures/missing.txt"));
        FixtureSelectionException unsupportedAfterMissing = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root,
                        missing,
                        Set.of("unsupported"),
                        List.of(duplicate, duplicate),
                        null));
        FixtureSelectionException nullsAfterMissing = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, missing, null, null, null));
        assertEquals(MISSING_NOMINATION, unsupportedAfterMissing.error());
        assertEquals(MISSING_NOMINATION, nullsAfterMissing.error());

        write(root, "fixtures/valid.txt", "placeholder only");
        List<Path> valid = List.of(Path.of("fixtures/valid.txt"));
        IllegalArgumentException unsupported = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, valid, Set.of("unsupported"), null, null));
        NullPointerException missingDetectorSet = assertThrows(
                NullPointerException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, valid, null, null, null));
        IllegalArgumentException emptyDetectorSet = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, valid, Set.of(), null, null));
        Set<String> containingNullDetector = new HashSet<>();
        containingNullDetector.add(null);
        NullPointerException missingDetector = assertThrows(
                NullPointerException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, valid, containingNullDetector, null, null));

        assertFailure(unsupported, "unsupported detector ID");
        assertFailure(missingDetectorSet, "detector IDs are required");
        assertFailure(emptyDetectorSet, "at least one detector ID is required");
        assertFailure(missingDetector, "detector ID is required");
    }

    @Test
    void nullDelegatedInputsKeepExactSelectionSemantics() throws Exception {
        Path root = repository();
        write(root, "fixtures/valid.txt", "placeholder only");

        assertSelectionFailure(
                null,
                List.of(Path.of("fixtures/valid.txt")),
                INVALID_REPOSITORY_ROOT,
                null);
        assertSelectionFailure(root, null, INVALID_NOMINATION, null);
        assertSelectionFailure(
                root, Arrays.asList(Path.of("fixtures/valid.txt"), null), INVALID_NOMINATION, null);
    }

    @Test
    void repeatedSuccessAndDelegatedFailuresAreDeterministic() throws Exception {
        Path root = repository();
        write(root, "fixtures/finding.txt", "alpha@fixture.dev");
        List<Path> nominations = List.of(Path.of("fixtures/finding.txt"));
        CanonicalReportV1 baseline =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);
        ExactFingerprintWaiver duplicate =
                waiver(baseline.findings().getFirst().fingerprint(), "2026-04-30");

        CanonicalReportV1 first =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, Set.of("email"), List.of(duplicate), REFERENCE_DATE);
        CanonicalReportV1 second =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, Set.of("email"), List.of(duplicate), REFERENCE_DATE);
        RuntimeException firstWaiverFailure = duplicateFailure(root, nominations, duplicate);
        RuntimeException secondWaiverFailure = duplicateFailure(root, nominations, duplicate);
        FixtureSelectionException firstSelectionFailure =
                missingFailure(root, Path.of("fixtures/missing.txt"));
        FixtureSelectionException secondSelectionFailure =
                missingFailure(root, Path.of("fixtures/missing.txt"));

        assertReportsEqual(first, second);
        assertThrowableEquivalent(firstWaiverFailure, secondWaiverFailure);
        assertThrowableEquivalent(firstSelectionFailure, secondSelectionFailure);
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

    private static void createSymlink(Path link, Path target) {
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }
    }

    private static ExactFingerprintWaiver waiver(String fingerprint, String expiry) {
        return ExactFingerprintWaiver.create(fingerprint, "reviewed", expiry);
    }

    private static void assertReportsEqual(
            CanonicalReportV1 expected, CanonicalReportV1 actual) {
        assertEquals(expected.schema(), actual.schema());
        assertEquals(expected.findings(), actual.findings());
        assertEquals(expected.isClean(), actual.isClean());
    }

    private static boolean isNaturallySorted(List<EvaluatedFinding> findings) {
        for (int index = 1; index < findings.size(); index++) {
            if (findings.get(index - 1).compareTo(findings.get(index)) > 0) {
                return false;
            }
        }
        return true;
    }

    private static RuntimeException duplicateFailure(
            Path root, List<Path> nominations, ExactFingerprintWaiver waiver) {
        return assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root,
                        nominations,
                        Set.of("email"),
                        List.of(waiver, waiver),
                        REFERENCE_DATE));
    }

    private static FixtureSelectionException missingFailure(Path root, Path nomination) {
        return assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root,
                        List.of(nomination),
                        Set.of("email"),
                        List.of(),
                        REFERENCE_DATE));
    }

    private static void assertThrowableEquivalent(Throwable expected, Throwable actual) {
        assertEquals(expected.getClass(), actual.getClass());
        assertEquals(expected.getMessage(), actual.getMessage());
        assertEquals(expected.getCause(), actual.getCause());
        assertEquals(expected.getSuppressed().length, actual.getSuppressed().length);
        if (expected instanceof FixtureSelectionException expectedSelection
                && actual instanceof FixtureSelectionException actualSelection) {
            assertEquals(expectedSelection.error(), actualSelection.error());
            assertEquals(expectedSelection.relativePath(), actualSelection.relativePath());
        }
    }

    private static void assertFailure(RuntimeException failure, String message) {
        assertEquals(message, failure.getMessage());
        assertNull(failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }

    private static void assertSelectionFailure(
            Path root,
            List<Path> nominations,
            FixtureSelectionError expected,
            String expectedPath) {
        FixtureSelectionException failure = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE));
        assertEquals(expected, failure.error());
        assertEquals(expectedPath, failure.relativePath().orElse(null));
        assertNull(failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }
}
