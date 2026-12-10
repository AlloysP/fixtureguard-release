package dev.fixtureguard.core.report;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.finding.SafeFindingFactory;
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiverEvaluator;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CanonicalReportV1Test {
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void exposesExactSchemaAndCleanImmutableEmptyFindings() {
        CanonicalReportV1 report = CanonicalReportV1.create(List.of());

        assertEquals("fixtureguard.report.v1", report.schema());
        assertTrue(report.isClean());
        assertTrue(report.findings().isEmpty());
        assertSame(report.findings(), report.findings());
        assertThrows(UnsupportedOperationException.class, () -> report.findings().add(null));
    }

    @Test
    void activeOnlyReportIsCleanAndPreservesEveryFinding() throws Exception {
        EvaluatedFinding first =
                finding("fixtures/a.txt", "email", EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding second =
                finding("fixtures/b.txt", "iban", EvaluatedFinding.WaiverState.ACTIVE);

        CanonicalReportV1 report = CanonicalReportV1.create(List.of(first, second));

        assertTrue(report.isClean());
        assertEquals(2, report.findings().size());
        assertSame(first, report.findings().get(0));
        assertSame(second, report.findings().get(1));
    }

    @Test
    void unwaivedExpiredAndMixedReportsAreFailing() throws Exception {
        EvaluatedFinding active =
                finding("fixtures/a.txt", "email", EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding unwaived =
                finding("fixtures/b.txt", "iban", EvaluatedFinding.WaiverState.UNWAIVED);
        EvaluatedFinding expired =
                finding("fixtures/c.txt", "payment_card", EvaluatedFinding.WaiverState.EXPIRED);

        assertFalse(CanonicalReportV1.create(List.of(unwaived)).isClean());
        assertFalse(CanonicalReportV1.create(List.of(expired)).isClean());
        assertFalse(CanonicalReportV1.create(List.of(active, unwaived, expired)).isClean());
    }

    @Test
    void preservesCanonicalOrderObjectIdentityStateAndMultiplicity() throws Exception {
        EvaluatedFinding first =
                finding("fixtures/a.txt", "email", EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding second =
                finding("fixtures/b.txt", "iban", EvaluatedFinding.WaiverState.UNWAIVED);
        EvaluatedFinding third =
                finding("fixtures/c.txt", "payment_card", EvaluatedFinding.WaiverState.EXPIRED);

        CanonicalReportV1 report =
                CanonicalReportV1.create(List.of(first, second, second, third));

        assertEquals(4, report.findings().size());
        assertSame(first, report.findings().get(0));
        assertSame(second, report.findings().get(1));
        assertSame(second, report.findings().get(2));
        assertSame(third, report.findings().get(3));
        assertEquals(
                List.of(
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.UNWAIVED,
                        EvaluatedFinding.WaiverState.UNWAIVED,
                        EvaluatedFinding.WaiverState.EXPIRED),
                report.findings().stream().map(EvaluatedFinding::waiverState).toList());
    }

    @Test
    void acceptsEqualAdjacentFindingsWithoutDeduplication() throws Exception {
        SafeFinding safeFinding = safeFinding("fixtures/item.txt", "email");
        EvaluatedFinding active =
                evaluate(safeFinding, EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding unwaived =
                evaluate(safeFinding, EvaluatedFinding.WaiverState.UNWAIVED);

        assertEquals(0, active.compareTo(unwaived));
        assertFalse(active == unwaived);
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(active, unwaived));

        assertEquals(2, report.findings().size());
        assertSame(active, report.findings().get(0));
        assertSame(unwaived, report.findings().get(1));
        assertEquals(EvaluatedFinding.WaiverState.ACTIVE, report.findings().get(0).waiverState());
        assertEquals(
                EvaluatedFinding.WaiverState.UNWAIVED,
                report.findings().get(1).waiverState());
    }

    @Test
    void defensiveCopyResistsSourceMutationAndReturnedListIsImmutable() throws Exception {
        EvaluatedFinding first =
                finding("fixtures/a.txt", "email", EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding second =
                finding("fixtures/b.txt", "iban", EvaluatedFinding.WaiverState.ACTIVE);
        List<EvaluatedFinding> source = new ArrayList<>();
        source.add(first);

        CanonicalReportV1 report = CanonicalReportV1.create(source);
        source.clear();
        source.add(second);

        assertEquals(1, report.findings().size());
        assertSame(first, report.findings().getFirst());
        assertThrows(
                UnsupportedOperationException.class,
                () -> report.findings().add(second));
        assertThrows(
                UnsupportedOperationException.class,
                () -> report.findings().remove(first));
    }

    @Test
    void repeatedCreationAndAccessAreDeterministic() throws Exception {
        EvaluatedFinding first =
                finding("fixtures/a.txt", "email", EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding second =
                finding("fixtures/b.txt", "iban", EvaluatedFinding.WaiverState.UNWAIVED);
        List<EvaluatedFinding> input = List.of(first, second);

        CanonicalReportV1 firstReport = CanonicalReportV1.create(input);
        CanonicalReportV1 secondReport = CanonicalReportV1.create(input);

        assertEquals(firstReport.schema(), secondReport.schema());
        assertEquals(firstReport.findings(), secondReport.findings());
        assertEquals(firstReport.isClean(), secondReport.isClean());
        assertSame(firstReport.findings(), firstReport.findings());
        assertSame(secondReport.findings(), secondReport.findings());
    }

    @Test
    void rejectsNullListWithExactSafeDiagnostic() {
        NullPointerException failure =
                assertThrows(NullPointerException.class, () -> CanonicalReportV1.create(null));

        assertFailure(failure, "findings are required");
    }

    @Test
    void rejectsNullMemberWithExactSafeDiagnostic() throws Exception {
        EvaluatedFinding finding =
                finding("fixtures/item.txt", "email", EvaluatedFinding.WaiverState.UNWAIVED);
        List<EvaluatedFinding> input = new ArrayList<>();
        input.add(finding);
        input.add(null);

        NullPointerException failure =
                assertThrows(NullPointerException.class, () -> CanonicalReportV1.create(input));

        assertFailure(failure, "finding is required");
    }

    @Test
    void validatesEveryMemberBeforeCanonicalOrder() throws Exception {
        EvaluatedFinding first =
                finding("fixtures/a.txt", "email", EvaluatedFinding.WaiverState.UNWAIVED);
        EvaluatedFinding second =
                finding("fixtures/b.txt", "email", EvaluatedFinding.WaiverState.UNWAIVED);
        List<EvaluatedFinding> input = new ArrayList<>();
        input.add(second);
        input.add(first);
        input.add(null);

        NullPointerException failure =
                assertThrows(NullPointerException.class, () -> CanonicalReportV1.create(input));

        assertFailure(failure, "finding is required");
    }

    @Test
    void rejectsOutOfOrderInputInsteadOfSortingOrRepairing() throws Exception {
        EvaluatedFinding first =
                finding("fixtures/a.txt", "email", EvaluatedFinding.WaiverState.UNWAIVED);
        EvaluatedFinding second =
                finding("fixtures/b.txt", "email", EvaluatedFinding.WaiverState.UNWAIVED);
        List<EvaluatedFinding> input = new ArrayList<>(List.of(second, first));

        IllegalArgumentException failure =
                assertThrows(IllegalArgumentException.class, () -> CanonicalReportV1.create(input));

        assertFailure(failure, "findings must be in canonical order");
        assertSame(second, input.get(0));
        assertSame(first, input.get(1));
    }

    @Test
    void isCleanDoesNotMutateOrReorderFindings() throws Exception {
        EvaluatedFinding first =
                finding("fixtures/a.txt", "email", EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding second =
                finding("fixtures/b.txt", "iban", EvaluatedFinding.WaiverState.ACTIVE);
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(first, second));
        List<EvaluatedFinding> retained = report.findings();

        assertTrue(report.isClean());
        assertTrue(report.isClean());
        assertSame(retained, report.findings());
        assertSame(first, report.findings().get(0));
        assertSame(second, report.findings().get(1));
    }

    private EvaluatedFinding finding(
            String relativePath, String detectorId, EvaluatedFinding.WaiverState state)
            throws Exception {
        return evaluate(safeFinding(relativePath, detectorId), state);
    }

    private SafeFinding safeFinding(String relativePath, String detectorId) throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        Path path = root.resolve(relativePath);
        Files.createDirectories(path.getParent());
        Files.writeString(path, "placeholder", UTF_8);
        LoadedFixture fixture =
                FixtureSelector.selectAndLoad(root, List.of(Path.of(relativePath))).getFirst();
        return SafeFindingFactory.create(fixture, detectorId, 0);
    }

    private static EvaluatedFinding evaluate(
            SafeFinding finding, EvaluatedFinding.WaiverState state) {
        List<ExactFingerprintWaiver> waivers = switch (state) {
            case UNWAIVED -> List.of();
            case ACTIVE -> List.of(ExactFingerprintWaiver.create(
                    finding.fingerprint(), "reviewed-placeholder", "2026-04-30"));
            case EXPIRED -> List.of(ExactFingerprintWaiver.create(
                    finding.fingerprint(), "reviewed-placeholder", "2026-04-29"));
        };
        return ExactFingerprintWaiverEvaluator.evaluate(
                        List.of(finding), waivers, REFERENCE_DATE)
                .getFirst();
    }

    private static void assertFailure(RuntimeException failure, String message) {
        assertEquals(message, failure.getMessage());
        assertEquals(null, failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }
}
