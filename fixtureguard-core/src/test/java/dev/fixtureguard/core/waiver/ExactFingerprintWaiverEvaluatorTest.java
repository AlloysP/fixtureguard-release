package dev.fixtureguard.core.waiver;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.finding.SafeFindingFactory;
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExactFingerprintWaiverEvaluatorTest {
    private static final String VALID_FINGERPRINT = "fgfp1:" + "0".repeat(64);
    private static final String OTHER_FINGERPRINT = "fgfp1:" + "1".repeat(64);

    @TempDir
    Path temporaryDirectory;

    @Test
    void acceptsCanonicalOrdinaryLeapAndYearZeroDates() {
        ExactFingerprintWaiver.create(VALID_FINGERPRINT, "reviewed", "2026-04-30");
        ExactFingerprintWaiver.create(VALID_FINGERPRINT, "reviewed", "2024-02-29");
        ExactFingerprintWaiver.create(VALID_FINGERPRINT, "reviewed", "0000-02-29");
    }

    @Test
    void rejectsMalformedFingerprintsWithFixedDiagnostics() {
        List<String> malformed = List.of(
                "0".repeat(64),
                "fgfp1:" + "0".repeat(63),
                "fgfp1:" + "0".repeat(63) + "A",
                "fgfp1:" + "0".repeat(63) + "g",
                "fgfp2:" + "0".repeat(64),
                " fgfp1:" + "0".repeat(64));

        for (String fingerprint : malformed) {
            IllegalArgumentException failure = assertThrows(
                    IllegalArgumentException.class,
                    () -> ExactFingerprintWaiver.create(fingerprint, "reviewed", "2026-04-30"));
            assertEquals("invalid waiver fingerprint", failure.getMessage());
        }
    }

    @Test
    void validatesReasonByJavaWhitespaceCodePointsWithoutNormalization() {
        assertDomainFailure(
                NullPointerException.class,
                "waiver reason is required",
                () -> ExactFingerprintWaiver.create(VALID_FINGERPRINT, null, "2026-04-30"));
        for (String reason : List.of("", " \t\r\n", "\u2003\t")) {
            assertDomainFailure(
                    IllegalArgumentException.class,
                    "invalid waiver reason",
                    () -> ExactFingerprintWaiver.create(
                            VALID_FINGERPRINT, reason, "2026-04-30"));
        }

        ExactFingerprintWaiver.create(VALID_FINGERPRINT, " \u00a0 ", "2026-04-30");
        ExactFingerprintWaiver.create(VALID_FINGERPRINT, "\u2003x\u2003", "2026-04-30");
    }

    @Test
    void rejectsNoncanonicalAndImpossibleDatesWithFixedDiagnostics() {
        List<String> invalid = List.of(
                "2026-4-30",
                " 2026-04-30",
                "2026-04-30 ",
                "２０２６-04-30",
                "2026-02-29",
                "2026-04-31",
                "2026-04-30T00:00:00",
                "2026-04-30Z",
                "+2026-04-30",
                "-001-04-30",
                "02026-04-30");

        for (String expiry : invalid) {
            assertDomainFailure(
                    IllegalArgumentException.class,
                    "invalid waiver expiry",
                    () -> ExactFingerprintWaiver.create(
                            VALID_FINGERPRINT, "reviewed", expiry));
        }
    }

    @Test
    void domainNullDiagnosticsAreExact() {
        assertDomainFailure(
                NullPointerException.class,
                "waiver fingerprint is required",
                () -> ExactFingerprintWaiver.create(null, "reviewed", "2026-04-30"));
        assertDomainFailure(
                NullPointerException.class,
                "waiver expiry is required",
                () -> ExactFingerprintWaiver.create(VALID_FINGERPRINT, "reviewed", null));
    }

    @Test
    void evaluatesNoMatchAndAllExpiryBoundaries() throws Exception {
        SafeFinding finding = finding("fixtures/item.txt", "placeholder", "email", 0);
        ExactFingerprintWaiver unmatched =
                waiver(OTHER_FINGERPRINT, "2026-04-30");
        ExactFingerprintWaiver matched = waiver(finding.fingerprint(), "2026-04-30");

        assertEquals(
                EvaluatedFinding.WaiverState.UNWAIVED,
                evaluateOne(finding, List.of(unmatched), "2026-04-29").waiverState());
        assertEquals(
                EvaluatedFinding.WaiverState.ACTIVE,
                evaluateOne(finding, List.of(matched), "2026-04-29").waiverState());
        assertEquals(
                EvaluatedFinding.WaiverState.ACTIVE,
                evaluateOne(finding, List.of(matched), "2026-04-30").waiverState());
        assertEquals(
                EvaluatedFinding.WaiverState.EXPIRED,
                evaluateOne(finding, List.of(matched), "2026-05-01").waiverState());
    }

    @Test
    void preservesSafeFindingValuesAndChangesOnlyWaiverState() throws Exception {
        SafeFinding finding = finding("fixtures/item.txt", "placeholder", "email", 0);
        ExactFingerprintWaiver waiver = waiver(finding.fingerprint(), "2026-04-30");
        EvaluatedFinding evaluated = evaluateOne(finding, List.of(waiver), "2026-04-30");

        assertEquals(finding.detectorId(), evaluated.detectorId());
        assertEquals(finding.severity(), evaluated.severity());
        assertEquals(finding.repositoryRelativePath(), evaluated.repositoryRelativePath());
        assertEquals(finding.line(), evaluated.line());
        assertEquals(finding.column(), evaluated.column());
        assertEquals(finding.fingerprint(), evaluated.fingerprint());
        assertEquals(finding.message(), evaluated.message());
    }

    @Test
    void unmatchedWaiversAreInertAndEmptyInputsAreSupported() throws Exception {
        SafeFinding finding = finding("fixtures/item.txt", "placeholder", "email", 0);
        List<EvaluatedFinding> withoutWaivers = ExactFingerprintWaiverEvaluator.evaluate(
                List.of(finding), List.of(), LocalDate.parse("2026-04-30"));
        List<EvaluatedFinding> withUnmatched = ExactFingerprintWaiverEvaluator.evaluate(
                List.of(finding),
                List.of(waiver(OTHER_FINGERPRINT, "2026-04-30")),
                LocalDate.parse("2026-04-30"));

        assertEquals(withoutWaivers, withUnmatched);
        assertEquals(
                List.of(),
                ExactFingerprintWaiverEvaluator.evaluate(
                        List.of(), List.of(), LocalDate.parse("2026-04-30")));
    }

    @Test
    void rejectsDuplicatesBeforeAssociationEvenWithNoFindings() {
        ExactFingerprintWaiver first = waiver(VALID_FINGERPRINT, "2026-04-30");
        ExactFingerprintWaiver second = waiver(VALID_FINGERPRINT, "2027-04-30");

        assertDuplicateFailure(List.of(first, second));
        assertDuplicateFailure(List.of(second, first));
        assertDuplicateFailure(List.of(first, first));
    }

    @Test
    void validatesListsMembersAndReferenceDateWithFixedDiagnostics() throws Exception {
        SafeFinding finding = finding("fixtures/item.txt", "placeholder", "email", 0);
        ExactFingerprintWaiver waiver = waiver(finding.fingerprint(), "2026-04-30");
        LocalDate referenceDate = LocalDate.parse("2026-04-30");

        assertEvaluatorFailure(
                "findings are required",
                () -> ExactFingerprintWaiverEvaluator.evaluate(
                        null, List.of(waiver), referenceDate));
        assertEvaluatorFailure(
                "finding is required",
                () -> ExactFingerprintWaiverEvaluator.evaluate(
                        listContainingNull(finding), List.of(waiver), referenceDate));
        assertEvaluatorFailure(
                "waivers are required",
                () -> ExactFingerprintWaiverEvaluator.evaluate(
                        List.of(finding), null, referenceDate));
        assertEvaluatorFailure(
                "waiver is required",
                () -> ExactFingerprintWaiverEvaluator.evaluate(
                        List.of(finding), listContainingNull(waiver), referenceDate));
        assertEvaluatorFailure(
                "reference date is required",
                () -> ExactFingerprintWaiverEvaluator.evaluate(
                        List.of(finding), List.of(waiver), null));
    }

    @Test
    void mixedStatesAreCanonicalAndInputOrderIndependent() throws Exception {
        SafeFinding first = finding("fixtures/a.txt", "placeholder", "email", 0);
        SafeFinding second =
                finding("fixtures/b.txt", "placeholder", "payment_card", 0);
        SafeFinding third = finding("fixtures/c.txt", "placeholder", "iban", 0);
        ExactFingerprintWaiver active = waiver(first.fingerprint(), "2026-04-30");
        ExactFingerprintWaiver expired = waiver(second.fingerprint(), "2026-04-28");
        LocalDate referenceDate = LocalDate.parse("2026-04-29");

        List<EvaluatedFinding> forward = ExactFingerprintWaiverEvaluator.evaluate(
                List.of(third, first, second),
                List.of(active, expired),
                referenceDate);
        List<EvaluatedFinding> reverse = ExactFingerprintWaiverEvaluator.evaluate(
                List.of(second, first, third),
                List.of(expired, active),
                referenceDate);

        assertEquals(forward, reverse);
        assertEquals(
                List.of(
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.EXPIRED,
                        EvaluatedFinding.WaiverState.UNWAIVED),
                forward.stream().map(EvaluatedFinding::waiverState).toList());
    }

    @Test
    void preservesRepeatedEqualFindingsAndReturnsImmutableLists() throws Exception {
        SafeFinding finding = finding("fixtures/item.txt", "placeholder", "email", 0);
        LocalDate referenceDate = LocalDate.parse("2026-04-30");
        List<EvaluatedFinding> nonempty = ExactFingerprintWaiverEvaluator.evaluate(
                List.of(finding, finding), List.of(), referenceDate);
        List<EvaluatedFinding> empty =
                ExactFingerprintWaiverEvaluator.evaluate(List.of(), List.of(), referenceDate);

        assertEquals(2, nonempty.size());
        assertEquals(nonempty.get(0), nonempty.get(1));
        assertThrows(UnsupportedOperationException.class, () -> nonempty.add(nonempty.getFirst()));
        assertThrows(
                UnsupportedOperationException.class,
                () -> empty.add(new EvaluatedFinding(
                        finding, EvaluatedFinding.WaiverState.UNWAIVED)));
    }

    @Test
    void waiverStateAffectsEqualityButNotCanonicalComparison() throws Exception {
        SafeFinding finding = finding("fixtures/item.txt", "placeholder", "email", 0);
        EvaluatedFinding unwaived =
                new EvaluatedFinding(finding, EvaluatedFinding.WaiverState.UNWAIVED);
        EvaluatedFinding active =
                new EvaluatedFinding(finding, EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding activeCopy =
                new EvaluatedFinding(finding, EvaluatedFinding.WaiverState.ACTIVE);

        assertEquals(0, unwaived.compareTo(active));
        assertNotEquals(unwaived, active);
        assertEquals(active, activeCopy);
        assertEquals(active.hashCode(), activeCopy.hashCode());
    }

    @Test
    void repeatedSuccessAndFailureAreDeterministic() throws Exception {
        SafeFinding finding = finding("fixtures/item.txt", "placeholder", "email", 0);
        ExactFingerprintWaiver waiver = waiver(finding.fingerprint(), "2026-04-30");
        LocalDate referenceDate = LocalDate.parse("2026-04-30");

        List<EvaluatedFinding> first = ExactFingerprintWaiverEvaluator.evaluate(
                List.of(finding), List.of(waiver), referenceDate);
        List<EvaluatedFinding> second = ExactFingerprintWaiverEvaluator.evaluate(
                List.of(finding), List.of(waiver), referenceDate);
        assertEquals(first, second);

        for (int attempt = 0; attempt < 2; attempt++) {
            assertDuplicateFailure(List.of(waiver, waiver));
        }
    }

    private EvaluatedFinding evaluateOne(
            SafeFinding finding, List<ExactFingerprintWaiver> waivers, String referenceDate) {
        return ExactFingerprintWaiverEvaluator.evaluate(
                        List.of(finding), waivers, LocalDate.parse(referenceDate))
                .getFirst();
    }

    private static ExactFingerprintWaiver waiver(String fingerprint, String expiry) {
        return ExactFingerprintWaiver.create(fingerprint, "reviewed", expiry);
    }

    private void assertDuplicateFailure(List<ExactFingerprintWaiver> waivers) {
        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class,
                () -> ExactFingerprintWaiverEvaluator.evaluate(
                        List.of(), waivers, LocalDate.parse("2026-04-30")));
        assertEquals("duplicate waiver fingerprint", failure.getMessage());
        assertEquals(null, failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }

    private SafeFinding finding(String relativePath, String content, String detectorId, int offset)
            throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        Path path = root.resolve(relativePath);
        Files.createDirectories(path.getParent());
        Files.writeString(path, content, UTF_8);
        LoadedFixture fixture =
                FixtureSelector.selectAndLoad(root, List.of(Path.of(relativePath))).getFirst();
        return SafeFindingFactory.create(fixture, detectorId, offset);
    }

    private static <T> List<T> listContainingNull(T value) {
        List<T> values = new ArrayList<>();
        values.add(value);
        values.add(null);
        return values;
    }

    private static void assertEvaluatorFailure(String message, ThrowingAction action) {
        NullPointerException failure = assertThrows(NullPointerException.class, action::run);
        assertEquals(message, failure.getMessage());
        assertEquals(null, failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }

    private static void assertDomainFailure(
            Class<? extends RuntimeException> type, String message, ThrowingAction action) {
        RuntimeException failure = assertThrows(type, action::run);
        assertEquals(message, failure.getMessage());
        assertEquals(null, failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run();
    }
}
