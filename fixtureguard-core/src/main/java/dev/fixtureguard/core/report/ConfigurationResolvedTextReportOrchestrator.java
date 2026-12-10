package dev.fixtureguard.core.report;

import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.nio.file.Path;
import java.time.LocalDate;

/** Renders canonical text after complete configuration-resolved report creation. */
public final class ConfigurationResolvedTextReportOrchestrator {
    private ConfigurationResolvedTextReportOrchestrator() {}

    public static byte[] render(
            Path configurationPath, LocalDate referenceDate)
            throws FixtureSelectionException {
        CanonicalReportV1 report =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configurationPath, referenceDate);
        return CanonicalReportV1TextRenderer.render(report);
    }
}
