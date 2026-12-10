package dev.fixtureguard.core.waiver;

import dev.fixtureguard.core.detector.ExplicitNominatedFixtureOrchestrator;
import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Evaluates caller-supplied waivers after complete nominated finding creation. */
public final class ExplicitNominatedFixtureWaiverOrchestrator {
    private ExplicitNominatedFixtureWaiverOrchestrator() {}

    public static List<EvaluatedFinding> evaluate(
            Path repositoryRoot,
            List<Path> nominations,
            Set<String> detectorIds,
            List<ExactFingerprintWaiver> waivers,
            LocalDate referenceDate)
            throws FixtureSelectionException {
        List<SafeFinding> findings =
                ExplicitNominatedFixtureOrchestrator.createFindings(
                        repositoryRoot, nominations, detectorIds);
        return ExactFingerprintWaiverEvaluator.evaluate(findings, waivers, referenceDate);
    }
}
