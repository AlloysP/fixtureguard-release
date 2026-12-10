package dev.fixtureguard.core.report;

import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Renders canonical JSON after complete caller-supplied nominated report creation. */
public final class ExplicitNominatedFixtureJsonReportOrchestrator {
    private ExplicitNominatedFixtureJsonReportOrchestrator() {}

    public static byte[] render(
            Path repositoryRoot,
            List<Path> nominations,
            Set<String> detectorIds,
            List<ExactFingerprintWaiver> waivers,
            LocalDate referenceDate)
            throws FixtureSelectionException {
        CanonicalReportV1 report =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        repositoryRoot, nominations, detectorIds, waivers, referenceDate);
        return CanonicalReportV1JsonRenderer.render(report);
    }
}
