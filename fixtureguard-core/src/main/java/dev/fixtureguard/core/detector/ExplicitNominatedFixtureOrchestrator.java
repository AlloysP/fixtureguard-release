package dev.fixtureguard.core.detector;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/** Creates safe findings for explicit detectors after complete nominated fixture selection. */
public final class ExplicitNominatedFixtureOrchestrator {
    private ExplicitNominatedFixtureOrchestrator() {}

    public static List<SafeFinding> createFindings(
            Path repositoryRoot, List<Path> nominations, Set<String> detectorIds)
            throws FixtureSelectionException {
        List<LoadedFixture> loadedFixtures =
                FixtureSelector.selectAndLoad(repositoryRoot, nominations);
        return ExplicitFixtureBatchOrchestrator.createFindings(loadedFixtures, detectorIds);
    }
}
