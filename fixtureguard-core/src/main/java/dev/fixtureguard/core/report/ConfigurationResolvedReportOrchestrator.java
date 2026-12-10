package dev.fixtureguard.core.report;

import dev.fixtureguard.core.detector.ExplicitFixtureBatchOrchestrator;
import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.selection.ResolvedFixtureSelection;
import dev.fixtureguard.core.selection.ResolvedFixtureSelector;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiverEvaluator;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/** Creates a semantic report from one complete configuration-resolved selection. */
public final class ConfigurationResolvedReportOrchestrator {
    private ConfigurationResolvedReportOrchestrator() {}

    public static CanonicalReportV1 createReport(
            Path configurationPath, LocalDate referenceDate)
            throws FixtureSelectionException {
        ResolvedFixtureSelection resolved =
                ResolvedFixtureSelector.resolveAndLoad(configurationPath);
        List<SafeFinding> findings =
                ExplicitFixtureBatchOrchestrator.createFindings(
                        resolved.fixtures(), resolved.detectorIds());
        List<EvaluatedFinding> evaluatedFindings =
                ExactFingerprintWaiverEvaluator.evaluate(
                        findings, resolved.waivers(), referenceDate);
        return CanonicalReportV1.create(evaluatedFindings);
    }
}
