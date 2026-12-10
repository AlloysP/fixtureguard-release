package dev.fixtureguard.cli;

import dev.fixtureguard.core.report.CanonicalReportV1;
import dev.fixtureguard.core.report.CanonicalReportV1JsonRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1SarifRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1TextRenderer;
import dev.fixtureguard.core.report.ConfigurationResolvedReportOrchestrator;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Plans one complete configuration-resolved check without performing channel I/O. */
final class ConfigurationResolvedCheckOutcomePlanner {
    private ConfigurationResolvedCheckOutcomePlanner() {}

    static ConfigurationResolvedCheckOutcome plan(
            Path configurationPath, Clock clock) {
        return plan(configurationPath, clock, ReportFormat.TEXT);
    }

    static ConfigurationResolvedCheckOutcome plan(
            Path configurationPath, Clock clock, ReportFormat format) {
        return planForTest(
                configurationPath,
                clock,
                format,
                ConfigurationResolvedReportOrchestrator::createReport,
                CanonicalReportV1TextRenderer::render,
                CanonicalReportV1JsonRenderer::render,
                CanonicalReportV1SarifRenderer::render);
    }

    static ConfigurationResolvedCheckOutcome planForTest(
            Path configurationPath,
            Clock clock,
            ReportCreator reportCreator,
            ReportRenderer textRenderer) {
        return planForTest(
                configurationPath,
                clock,
                ReportFormat.TEXT,
                reportCreator,
                textRenderer,
                null,
                null);
    }

    static ConfigurationResolvedCheckOutcome planForTest(
            Path configurationPath,
            Clock clock,
            ReportFormat format,
            ReportCreator reportCreator,
            ReportRenderer textRenderer,
            ReportRenderer jsonRenderer,
            ReportRenderer sarifRenderer) {
        try {
            ReportRenderer renderer = switch (format) {
                case TEXT -> textRenderer;
                case JSON -> jsonRenderer;
                case SARIF -> sarifRenderer;
            };
            return attempt(
                    configurationPath, clock, reportCreator, renderer);
        } catch (RuntimeException ignored) {
            return ConfigurationResolvedCheckOutcome.failure(
                    DiagnosticV1.unexpectedToolFailure());
        }
    }

    private static ConfigurationResolvedCheckOutcome attempt(
            Path configurationPath,
            Clock clock,
            ReportCreator reportCreator,
            ReportRenderer renderer) {
        Instant runStart = clock.instant();
        LocalDate referenceDate =
                LocalDate.ofInstant(runStart, ZoneOffset.UTC);
        CanonicalReportV1 report;
        try {
            report = reportCreator.create(configurationPath, referenceDate);
        } catch (FixtureSelectionException failure) {
            return ConfigurationResolvedCheckOutcome.failure(
                    DiagnosticV1Mapper.mapConfigurationResolved(failure));
        }
        boolean clean = report.isClean();
        byte[] canonicalOutput = renderer.render(report);
        return ConfigurationResolvedCheckOutcome.complete(
                clean, canonicalOutput);
    }

    enum ReportFormat {
        TEXT,
        JSON,
        SARIF
    }

    @FunctionalInterface
    interface ReportCreator {
        CanonicalReportV1 create(Path configurationPath, LocalDate referenceDate)
                throws FixtureSelectionException;
    }

    @FunctionalInterface
    interface ReportRenderer {
        byte[] render(CanonicalReportV1 report);
    }
}
