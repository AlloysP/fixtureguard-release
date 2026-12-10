package dev.fixtureguard.core.report;

import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import dev.fixtureguard.core.waiver.ExplicitNominatedFixtureWaiverOrchestrator;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Creates a semantic report after complete caller-supplied nominated waiver evaluation. */
public final class ExplicitNominatedFixtureReportOrchestrator {
    private ExplicitNominatedFixtureReportOrchestrator() {}

    public static CanonicalReportV1 createReport(
            Path repositoryRoot,
            List<Path> nominations,
            Set<String> detectorIds,
            List<ExactFingerprintWaiver> waivers,
            LocalDate referenceDate)
            throws FixtureSelectionException {
        List<EvaluatedFinding> evaluatedFindings =
                ExplicitNominatedFixtureWaiverOrchestrator.evaluate(
                        repositoryRoot, nominations, detectorIds, waivers, referenceDate);
        return CanonicalReportV1.create(evaluatedFindings);
    }
}
