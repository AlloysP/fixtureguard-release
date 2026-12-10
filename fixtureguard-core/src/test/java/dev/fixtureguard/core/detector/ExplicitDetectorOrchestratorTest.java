package dev.fixtureguard.core.detector;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.finding.SafeFindingFactory;
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExplicitDetectorOrchestratorTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void convertsEveryDirectCandidateStartAndSortsNaturally() throws Exception {
        LoadedFixture fixture = loadAllCandidateCategories();
        Set<String> detectorIds = Set.of(
                EmailDetector.ID,
                PaymentCardDetector.ID,
                IbanDetector.ID,
                PublicIpv4Detector.ID,
                FrenchPhoneDetector.ID);
        List<SafeFinding> dispatchOrder = findingsFromDirectCandidateStarts(fixture, detectorIds);

        List<SafeFinding> actual =
                ExplicitDetectorOrchestrator.createFindings(fixture, detectorIds);

        assertNotEquals(dispatchOrder, actual);
        dispatchOrder.sort(null);
        assertEquals(dispatchOrder, actual);
        assertEquals(directCandidateCount(fixture, detectorIds), actual.size());
        assertEquals(
                detectorIds,
                actual.stream()
                        .map(SafeFinding::detectorId)
                        .collect(Collectors.toSet()));
        assertThrows(UnsupportedOperationException.class, () -> actual.add(actual.getFirst()));
    }

    @Test
    void supportsEachDetectorOnlyWhenExplicitlySelected() throws Exception {
        LoadedFixture fixture = loadAllCandidateCategories();

        for (String detectorId : List.of(
                EmailDetector.ID,
                PaymentCardDetector.ID,
                IbanDetector.ID,
                PublicIpv4Detector.ID,
                FrenchPhoneDetector.ID)) {
            Set<String> selection = Set.of(detectorId);
            List<SafeFinding> expected = findingsFromDirectCandidateStarts(fixture, selection);
            expected.sort(null);

            List<SafeFinding> actual =
                    ExplicitDetectorOrchestrator.createFindings(fixture, selection);

            assertFalse(expected.isEmpty());
            assertEquals(expected, actual);
            assertTrue(actual.stream()
                    .allMatch(finding -> finding.detectorId().equals(detectorId)));
        }
    }

    @Test
    void setImplementationAndIterationOrderDoNotAffectMixedSelection() throws Exception {
        LoadedFixture fixture = loadAllCandidateCategories();
        Set<String> reverseOrder = new LinkedHashSet<>(List.of(
                FrenchPhoneDetector.ID, IbanDetector.ID, EmailDetector.ID));
        Set<String> unordered = new HashSet<>(reverseOrder);
        List<SafeFinding> expected = findingsFromDirectCandidateStarts(fixture, reverseOrder);
        expected.sort(null);

        List<SafeFinding> first =
                ExplicitDetectorOrchestrator.createFindings(fixture, reverseOrder);
        List<SafeFinding> second =
                ExplicitDetectorOrchestrator.createFindings(fixture, unordered);

        assertEquals(expected, first);
        assertEquals(first, second);
    }

    @Test
    void repeatedInvocationIsDeterministicAndPreservesFactorySemantics() throws Exception {
        LoadedFixture fixture = loadAllCandidateCategories();
        Set<String> detectorIds = Set.of(EmailDetector.ID, PublicIpv4Detector.ID);

        List<SafeFinding> first =
                ExplicitDetectorOrchestrator.createFindings(fixture, detectorIds);
        List<SafeFinding> second =
                ExplicitDetectorOrchestrator.createFindings(fixture, detectorIds);

        assertEquals(first, second);
        for (SafeFinding finding : first) {
            assertEquals("error", finding.severity());
            assertTrue(finding.fingerprint().matches("fgfp1:[0-9a-f]{64}"));
        }
    }

    @Test
    void validSelectionWithoutCandidatesReturnsImmutableEmptyList() throws Exception {
        LoadedFixture fixture = load("fixtures/empty.txt", "placeholder only");

        List<SafeFinding> findings =
                ExplicitDetectorOrchestrator.createFindings(fixture, Set.of(EmailDetector.ID));

        assertTrue(findings.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> findings.add(null));
    }

    @Test
    void rejectsInvalidSelectionsWithFixedDiagnostics() throws Exception {
        LoadedFixture fixture = load("fixtures/validation.txt", "placeholder only");
        Set<String> containingNull = new HashSet<>();
        containingNull.add(EmailDetector.ID);
        containingNull.add(null);

        NullPointerException fixtureFailure = assertThrows(
                NullPointerException.class,
                () -> ExplicitDetectorOrchestrator.createFindings(null, Set.of(EmailDetector.ID)));
        NullPointerException setFailure = assertThrows(
                NullPointerException.class,
                () -> ExplicitDetectorOrchestrator.createFindings(fixture, null));
        IllegalArgumentException emptyFailure = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitDetectorOrchestrator.createFindings(fixture, Set.of()));
        NullPointerException elementFailure = assertThrows(
                NullPointerException.class,
                () -> ExplicitDetectorOrchestrator.createFindings(fixture, containingNull));
        IllegalArgumentException unsupportedFailure = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitDetectorOrchestrator.createFindings(
                        fixture, Set.of(EmailDetector.ID, "unsupported")));

        assertEquals("fixture is required", fixtureFailure.getMessage());
        assertEquals("detector IDs are required", setFailure.getMessage());
        assertEquals("at least one detector ID is required", emptyFailure.getMessage());
        assertEquals("detector ID is required", elementFailure.getMessage());
        assertEquals("unsupported detector ID", unsupportedFailure.getMessage());
    }

    private LoadedFixture loadAllCandidateCategories() throws Exception {
        String content = String.join(
                "\n",
                "0124567891",
                "11.22.33.44",
                "8852963074185290",
                "ZZ89A1B2C3D4E5F6G7H8",
                "safe@fixture.dev");
        return load("fixtures/all.txt", content);
    }

    private LoadedFixture load(String relativePath, String content) throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        Path fixture = root.resolve(relativePath);
        Files.createDirectories(fixture.getParent());
        Files.writeString(fixture, content, UTF_8);
        return FixtureSelector.selectAndLoad(root, List.of(Path.of(relativePath))).getFirst();
    }

    private static List<SafeFinding> findingsFromDirectCandidateStarts(
            LoadedFixture fixture, Set<String> detectorIds) {
        String content = fixture.content();
        List<SafeFinding> findings = new ArrayList<>();
        if (detectorIds.contains(EmailDetector.ID)) {
            for (EmailCandidate candidate : EmailDetector.detect(content)) {
                findings.add(SafeFindingFactory.create(
                        fixture, EmailDetector.ID, candidate.startInclusive()));
            }
        }
        if (detectorIds.contains(PaymentCardDetector.ID)) {
            for (PaymentCardCandidate candidate : PaymentCardDetector.detect(content)) {
                findings.add(SafeFindingFactory.create(
                        fixture, PaymentCardDetector.ID, candidate.startInclusive()));
            }
        }
        if (detectorIds.contains(IbanDetector.ID)) {
            for (IbanCandidate candidate : IbanDetector.detect(content)) {
                findings.add(SafeFindingFactory.create(
                        fixture, IbanDetector.ID, candidate.startInclusive()));
            }
        }
        if (detectorIds.contains(PublicIpv4Detector.ID)) {
            for (PublicIpv4Candidate candidate : PublicIpv4Detector.detect(content)) {
                findings.add(SafeFindingFactory.create(
                        fixture, PublicIpv4Detector.ID, candidate.startInclusive()));
            }
        }
        if (detectorIds.contains(FrenchPhoneDetector.ID)) {
            for (FrenchPhoneCandidate candidate : FrenchPhoneDetector.detect(content)) {
                findings.add(SafeFindingFactory.create(
                        fixture, FrenchPhoneDetector.ID, candidate.startInclusive()));
            }
        }
        return findings;
    }

    private static int directCandidateCount(
            LoadedFixture fixture, Set<String> detectorIds) {
        String content = fixture.content();
        int count = 0;
        if (detectorIds.contains(EmailDetector.ID)) {
            count += EmailDetector.detect(content).size();
        }
        if (detectorIds.contains(PaymentCardDetector.ID)) {
            count += PaymentCardDetector.detect(content).size();
        }
        if (detectorIds.contains(IbanDetector.ID)) {
            count += IbanDetector.detect(content).size();
        }
        if (detectorIds.contains(PublicIpv4Detector.ID)) {
            count += PublicIpv4Detector.detect(content).size();
        }
        if (detectorIds.contains(FrenchPhoneDetector.ID)) {
            count += FrenchPhoneDetector.detect(content).size();
        }
        return count;
    }
}
