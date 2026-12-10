package dev.fixtureguard.core.detector;

import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ZERO_SELECTED_FILES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExplicitNominatedFixtureOrchestratorTest {
    private static final long UNSUPPORTED_ENCODED_BYTES = 8_388_609L;

    @TempDir
    Path temporaryDirectory;

    @Test
    void equalsDirectCompositionForMultipleFilesAndDetectors() throws Exception {
        Path root = repository();
        write(root, "fixtures/z-last.txt", "safe@fixture.dev\n11.22.33.44");
        write(root, "fixtures/a-first.txt", "0124567891");
        List<Path> nominations =
                List.of(Path.of("fixtures/z-last.txt"), Path.of("fixtures/a-first.txt"));
        Set<String> detectorIds = Set.of(
                EmailDetector.ID, PublicIpv4Detector.ID, FrenchPhoneDetector.ID);
        List<SafeFinding> expected = ExplicitFixtureBatchOrchestrator.createFindings(
                FixtureSelector.selectAndLoad(root, nominations), detectorIds);

        List<SafeFinding> actual = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, nominations, detectorIds);

        assertFalse(actual.isEmpty());
        assertEquals(expected, actual);
        assertEquals(
                Set.of("fixtures/a-first.txt", "fixtures/z-last.txt"),
                actual.stream()
                        .map(SafeFinding::repositoryRelativePath)
                        .collect(Collectors.toSet()));
        assertEquals(
                detectorIds,
                actual.stream().map(SafeFinding::detectorId).collect(Collectors.toSet()));
    }

    @Test
    void preservesCanonicalOrderAcrossArgumentIterationOrders() throws Exception {
        Path root = repository();
        write(root, "fixtures/z-last.txt", "safe@fixture.dev\n11.22.33.44");
        write(root, "fixtures/a-first.txt", "0124567891");
        List<Path> forward =
                List.of(Path.of("fixtures/a-first.txt"), Path.of("fixtures/z-last.txt"));
        List<Path> reverse =
                List.of(Path.of("fixtures/z-last.txt"), Path.of("fixtures/a-first.txt"));
        Set<String> reverseDetectorOrder = new LinkedHashSet<>(List.of(
                FrenchPhoneDetector.ID, PublicIpv4Detector.ID, EmailDetector.ID));
        Set<String> unorderedDetectorIds = new HashSet<>(reverseDetectorOrder);

        List<SafeFinding> first = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, reverse, reverseDetectorOrder);
        List<SafeFinding> second = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, forward, unorderedDetectorIds);

        assertFalse(first.isEmpty());
        assertEquals(first, second);
        assertTrue(isNaturallySorted(first));
    }

    @Test
    void supportsDirectFileAndDirectoryNominations() throws Exception {
        Path root = repository();
        write(root, "fixtures/one.txt", "alpha@fixture.dev");
        write(root, "fixtures/two.txt", "bravo@fixture.dev");
        Set<String> detectorIds = Set.of(EmailDetector.ID);

        List<SafeFinding> direct = ExplicitNominatedFixtureOrchestrator.createFindings(
                root,
                List.of(Path.of("fixtures/two.txt"), Path.of("fixtures/one.txt")),
                detectorIds);
        List<SafeFinding> directory = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, List.of(Path.of("fixtures")), detectorIds);

        assertFalse(direct.isEmpty());
        assertEquals(direct, directory);
    }

    @Test
    void repeatedAndOverlappingNominationsContributeEachSelectedPathOnce() throws Exception {
        Path root = repository();
        write(root, "fixtures/one.txt", "alpha@fixture.dev");
        write(root, "fixtures/two.txt", "bravo@fixture.dev");
        List<Path> nominations = List.of(
                Path.of("fixtures"),
                Path.of("fixtures/one.txt"),
                Path.of("fixtures"),
                Path.of("fixtures/one.txt"));
        Set<String> detectorIds = Set.of(EmailDetector.ID);
        List<LoadedFixture> selected = FixtureSelector.selectAndLoad(root, nominations);
        List<SafeFinding> expected =
                ExplicitFixtureBatchOrchestrator.createFindings(selected, detectorIds);

        List<SafeFinding> actual = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, nominations, detectorIds);

        assertEquals(2, selected.size());
        assertEquals(expected, actual);
        assertEquals(2, actual.size());
        assertEquals(
                2L,
                actual.stream().map(SafeFinding::repositoryRelativePath).distinct().count());
    }

    @Test
    void everySelectedFileContributesExactlyItsDirectCompositionFindings() throws Exception {
        Path root = repository();
        write(root, "fixtures/email.txt", "safe@fixture.dev");
        write(root, "fixtures/ip.txt", "11.22.33.44");
        write(root, "fixtures/phone.txt", "0124567891");
        List<Path> nominations = List.of(Path.of("fixtures"));
        Set<String> detectorIds = Set.of(
                EmailDetector.ID, PublicIpv4Detector.ID, FrenchPhoneDetector.ID);
        List<LoadedFixture> selected = FixtureSelector.selectAndLoad(root, nominations);
        List<SafeFinding> expected =
                ExplicitFixtureBatchOrchestrator.createFindings(selected, detectorIds);

        List<SafeFinding> actual = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, nominations, detectorIds);

        assertEquals(expected, actual);
        assertEquals(
                selected.stream()
                        .map(LoadedFixture::relativePath)
                        .collect(Collectors.toSet()),
                actual.stream()
                        .map(SafeFinding::repositoryRelativePath)
                        .collect(Collectors.toSet()));
    }

    @Test
    void successfulSelectionWithoutCandidatesReturnsImmutableEmptyList() throws Exception {
        Path root = repository();
        write(root, "fixtures/none.txt", "placeholder only");

        List<SafeFinding> findings = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, List.of(Path.of("fixtures/none.txt")), Set.of(EmailDetector.ID));

        assertTrue(findings.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> findings.add(null));
    }

    @Test
    void preservesMissingNominationFailureAndSafePath() throws Exception {
        Path root = repository();

        FixtureSelectionException failure = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                        root,
                        List.of(Path.of("fixtures/missing.txt")),
                        Set.of(EmailDetector.ID)));

        assertEquals(MISSING_NOMINATION, failure.error());
        assertEquals("fixtures/missing.txt", failure.relativePath().orElseThrow());
    }

    @Test
    void preservesInvalidUtf8FailureAndSafePath() throws Exception {
        Path root = repository();
        Path file = root.resolve("fixtures/bad.txt");
        Files.createDirectories(file.getParent());
        Files.write(file, new byte[] {(byte) 0xc3, (byte) 0x28});

        FixtureSelectionException failure = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                        root, List.of(Path.of("fixtures/bad.txt")), Set.of(EmailDetector.ID)));

        assertEquals(INVALID_UTF8, failure.error());
        assertEquals("fixtures/bad.txt", failure.relativePath().orElseThrow());
    }

    @Test
    void preservesStableOversizedFailureWithoutReturningPartialFindings() throws Exception {
        Path root = repository();
        write(root, "fixtures/a-finding.txt", "safe@fixture.dev");
        writeAsciiBytes(root.resolve("fixtures/z-oversized.txt"), UNSUPPORTED_ENCODED_BYTES);

        FixtureSelectionException failure = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                        root, List.of(Path.of("fixtures")), Set.of(EmailDetector.ID)));

        assertEquals(UNSUPPORTED_OVERSIZED_INPUT, failure.error());
        assertEquals("fixtures/z-oversized.txt", failure.relativePath().orElseThrow());
    }

    @Test
    void preservesZeroSelectedFailure() throws Exception {
        Path root = repository();
        write(root, "fixtures/unsupported.bin", "placeholder only");

        FixtureSelectionException failure = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                        root, List.of(Path.of("fixtures")), Set.of(EmailDetector.ID)));

        assertEquals(ZERO_SELECTED_FILES, failure.error());
        assertTrue(failure.relativePath().isEmpty());
    }

    @Test
    void selectionFailurePrecedesDetectorSetValidation() throws Exception {
        Path root = repository();

        FixtureSelectionException unsupportedSetFailure = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                        root,
                        List.of(Path.of("fixtures/missing.txt")),
                        Set.of("unsupported")));
        FixtureSelectionException nullSetFailure = assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                        root, List.of(Path.of("fixtures/missing.txt")), null));

        assertEquals(MISSING_NOMINATION, unsupportedSetFailure.error());
        assertEquals(MISSING_NOMINATION, nullSetFailure.error());
    }

    @Test
    void successfulSelectionPreservesDetectorValidationDiagnostics() throws Exception {
        Path root = repository();
        write(root, "fixtures/valid.txt", "placeholder only");
        List<Path> nominations = List.of(Path.of("fixtures/valid.txt"));
        Set<String> containingNull = new HashSet<>();
        containingNull.add(EmailDetector.ID);
        containingNull.add(null);

        NullPointerException missingSet = assertThrows(
                NullPointerException.class,
                () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                        root, nominations, null));
        IllegalArgumentException emptySet = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                        root, nominations, Set.of()));
        NullPointerException missingId = assertThrows(
                NullPointerException.class,
                () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                        root, nominations, containingNull));
        IllegalArgumentException unsupportedId = assertThrows(
                IllegalArgumentException.class,
                () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                        root, nominations, Set.of("unsupported")));

        assertEquals("detector IDs are required", missingSet.getMessage());
        assertEquals("at least one detector ID is required", emptySet.getMessage());
        assertEquals("detector ID is required", missingId.getMessage());
        assertEquals("unsupported detector ID", unsupportedId.getMessage());
    }

    @Test
    void repeatedResultsAndSelectionFailuresAreDeterministic() throws Exception {
        Path root = repository();
        write(root, "fixtures/finding.txt", "safe@fixture.dev\n11.22.33.44");
        List<Path> validNominations = List.of(Path.of("fixtures/finding.txt"));
        Set<String> detectorIds = Set.of(EmailDetector.ID, PublicIpv4Detector.ID);

        List<SafeFinding> first = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, validNominations, detectorIds);
        List<SafeFinding> second = ExplicitNominatedFixtureOrchestrator.createFindings(
                root, validNominations, detectorIds);
        FixtureSelectionException firstFailure = missingFailure(root);
        FixtureSelectionException secondFailure = missingFailure(root);

        assertEquals(first, second);
        assertEquals(firstFailure.error(), secondFailure.error());
        assertEquals(firstFailure.relativePath(), secondFailure.relativePath());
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

    private static boolean isNaturallySorted(List<SafeFinding> findings) {
        for (int index = 1; index < findings.size(); index++) {
            if (findings.get(index - 1).compareTo(findings.get(index)) > 0) {
                return false;
            }
        }
        return true;
    }

    private static FixtureSelectionException missingFailure(Path root) {
        return assertThrows(
                FixtureSelectionException.class,
                () -> ExplicitNominatedFixtureOrchestrator.createFindings(
                        root,
                        List.of(Path.of("fixtures/missing.txt")),
                        Set.of(EmailDetector.ID)));
    }
}
