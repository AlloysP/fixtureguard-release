package dev.fixtureguard.core.detector;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExplicitFixtureBatchOrchestratorTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void aggregatesDirectResultsAndSortsGloballyAcrossInputOrders() throws Exception {
        List<LoadedFixture> selected = loadFixtures(
                "fixtures/z-last.txt",
                String.join("\n", "safe@fixture.dev", "11.22.33.44"),
                "fixtures/a-first.txt",
                "0124567891");
        List<LoadedFixture> reverseFixtures = new ArrayList<>(selected);
        Collections.reverse(reverseFixtures);
        Set<String> reverseDetectorOrder = new LinkedHashSet<>(List.of(
                FrenchPhoneDetector.ID, PublicIpv4Detector.ID, EmailDetector.ID));
        Set<String> unorderedDetectorIds = new HashSet<>(reverseDetectorOrder);
        List<SafeFinding> expected = directFindings(reverseFixtures, reverseDetectorOrder);

        List<SafeFinding> first = ExplicitFixtureBatchOrchestrator.createFindings(
                reverseFixtures, reverseDetectorOrder);
        List<SafeFinding> second =
                ExplicitFixtureBatchOrchestrator.createFindings(selected, unorderedDetectorIds);

        assertFalse(first.isEmpty());
        assertEquals(expected, first);
        assertEquals(first, second);
        assertEquals("fixtures/a-first.txt", first.getFirst().repositoryRelativePath());
        assertEquals(
                Set.of(EmailDetector.ID, PublicIpv4Detector.ID, FrenchPhoneDetector.ID),
                first.stream().map(SafeFinding::detectorId).collect(Collectors.toSet()));
        List<SafeFinding> independentlySorted = new ArrayList<>(first);
        independentlySorted.sort(null);
        assertEquals(independentlySorted, first);
        assertThrows(UnsupportedOperationException.class, () -> first.add(first.getFirst()));
    }

    @Test
    void repeatedFixtureEntriesRepeatTheirCompleteFindingContribution() throws Exception {
        LoadedFixture repeated =
                loadFixtures("fixtures/repeated.txt", "safe@fixture.dev").getFirst();
        Set<String> detectorIds = Set.of(EmailDetector.ID);
        List<LoadedFixture> fixtures = List.of(repeated, repeated);
        List<SafeFinding> single = directFindings(List.of(repeated), detectorIds);
        List<SafeFinding> expected = directFindings(fixtures, detectorIds);

        List<SafeFinding> actual =
                ExplicitFixtureBatchOrchestrator.createFindings(fixtures, detectorIds);

        assertFalse(single.isEmpty());
        assertEquals(expected, actual);
        assertEquals(single.size() * 2, actual.size());
        assertEquals(actual.getFirst(), actual.getLast());
    }

    @Test
    void noFindingFixtureContributesNothingWithoutHidingOtherFindings() throws Exception {
        List<LoadedFixture> fixtures = loadFixtures(
                "fixtures/none.txt",
                "placeholder only",
                "fixtures/finding.txt",
                "safe@fixture.dev");
        Set<String> detectorIds = Set.of(EmailDetector.ID);
        List<SafeFinding> expected = directFindings(fixtures, detectorIds);

        List<SafeFinding> actual =
                ExplicitFixtureBatchOrchestrator.createFindings(fixtures, detectorIds);

        assertEquals(expected, actual);
        assertEquals(1, actual.size());
    }

    @Test
    void validBatchWithoutFindingsReturnsImmutableEmptyList() throws Exception {
        List<LoadedFixture> fixtures =
                loadFixtures("fixtures/empty.txt", "placeholder only");

        List<SafeFinding> findings = ExplicitFixtureBatchOrchestrator.createFindings(
                fixtures, Set.of(EmailDetector.ID));

        assertTrue(findings.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> findings.add(null));
    }

    @Test
    void repeatedInvocationIsValueEqualAndDeterministic() throws Exception {
        List<LoadedFixture> fixtures = loadFixtures(
                "fixtures/one.txt",
                "safe@fixture.dev",
                "fixtures/two.txt",
                "11.22.33.44");
        Set<String> detectorIds = Set.of(EmailDetector.ID, PublicIpv4Detector.ID);

        List<SafeFinding> first =
                ExplicitFixtureBatchOrchestrator.createFindings(fixtures, detectorIds);
        List<SafeFinding> second =
                ExplicitFixtureBatchOrchestrator.createFindings(fixtures, detectorIds);

        assertEquals(first, second);
    }

    @Test
    void validatesTheCompleteFixtureListBeforeDelegation() throws Exception {
        LoadedFixture fixture =
                loadFixtures("fixtures/validation.txt", "placeholder only").getFirst();
        List<LoadedFixture> containingNull = new ArrayList<>();
        containingNull.add(fixture);
        containingNull.add(null);

        NullPointerException missingList = assertThrows(
                NullPointerException.class,
                () -> ExplicitFixtureBatchOrchestrator.createFindings(
                        null, Set.of(EmailDetector.ID)));
        IllegalArgumentException emptyList = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitFixtureBatchOrchestrator.createFindings(
                        List.of(), Set.of(EmailDetector.ID)));
        NullPointerException missingFixture = assertThrows(
                NullPointerException.class,
                () -> ExplicitFixtureBatchOrchestrator.createFindings(
                        containingNull, Set.of(EmailDetector.ID)));
        NullPointerException validatedBeforeDetectorSet = assertThrows(
                NullPointerException.class,
                () -> ExplicitFixtureBatchOrchestrator.createFindings(containingNull, null));

        assertEquals("fixtures are required", missingList.getMessage());
        assertEquals("at least one fixture is required", emptyList.getMessage());
        assertEquals("fixture is required", missingFixture.getMessage());
        assertEquals("fixture is required", validatedBeforeDetectorSet.getMessage());
    }

    @Test
    void delegatesDetectorSetValidationWithUnchangedDiagnostics() throws Exception {
        LoadedFixture fixture =
                loadFixtures("fixtures/detectors.txt", "placeholder only").getFirst();
        Set<String> containingNull = new HashSet<>();
        containingNull.add(EmailDetector.ID);
        containingNull.add(null);

        NullPointerException missingSet = assertThrows(
                NullPointerException.class,
                () -> ExplicitFixtureBatchOrchestrator.createFindings(List.of(fixture), null));
        IllegalArgumentException emptySet = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitFixtureBatchOrchestrator.createFindings(
                        List.of(fixture), Set.of()));
        NullPointerException missingId = assertThrows(
                NullPointerException.class,
                () -> ExplicitFixtureBatchOrchestrator.createFindings(
                        List.of(fixture), containingNull));
        IllegalArgumentException unsupportedId = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitFixtureBatchOrchestrator.createFindings(
                        List.of(fixture), Set.of("unsupported")));

        assertEquals("detector IDs are required", missingSet.getMessage());
        assertEquals("at least one detector ID is required", emptySet.getMessage());
        assertEquals("detector ID is required", missingId.getMessage());
        assertEquals("unsupported detector ID", unsupportedId.getMessage());
    }

    private List<LoadedFixture> loadFixtures(String... pathAndContent) throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        List<Path> nominations = new ArrayList<>();
        for (int index = 0; index < pathAndContent.length; index += 2) {
            Path relativePath = Path.of(pathAndContent[index]);
            Path fixture = root.resolve(relativePath);
            Files.createDirectories(fixture.getParent());
            Files.writeString(fixture, pathAndContent[index + 1], UTF_8);
            nominations.add(relativePath);
        }
        return FixtureSelector.selectAndLoad(root, nominations);
    }

    private static List<SafeFinding> directFindings(
            List<LoadedFixture> fixtures, Set<String> detectorIds) {
        List<SafeFinding> expected = new ArrayList<>();
        for (LoadedFixture fixture : fixtures) {
            expected.addAll(ExplicitDetectorOrchestrator.createFindings(fixture, detectorIds));
        }
        expected.sort(null);
        return expected;
    }
}
