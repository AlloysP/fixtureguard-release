package dev.fixtureguard.core.detector;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Aggregates safe findings across caller-supplied already loaded fixtures. */
public final class ExplicitFixtureBatchOrchestrator {
    private ExplicitFixtureBatchOrchestrator() {}

    public static List<SafeFinding> createFindings(
            List<LoadedFixture> fixtures, Set<String> detectorIds) {
        Objects.requireNonNull(fixtures, "fixtures are required");
        if (fixtures.isEmpty()) {
            throw new IllegalArgumentException("at least one fixture is required");
        }
        for (LoadedFixture fixture : fixtures) {
            Objects.requireNonNull(fixture, "fixture is required");
        }

        List<SafeFinding> findings = new ArrayList<>();
        for (LoadedFixture fixture : fixtures) {
            findings.addAll(ExplicitDetectorOrchestrator.createFindings(fixture, detectorIds));
        }
        findings.sort(null);
        return List.copyOf(findings);
    }
}
