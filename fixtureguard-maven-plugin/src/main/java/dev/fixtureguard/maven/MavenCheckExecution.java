package dev.fixtureguard.maven;

import static java.nio.charset.CodingErrorAction.REPORT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.time.ZoneOffset.UTC;

import dev.fixtureguard.core.report.CanonicalReportV1;
import dev.fixtureguard.core.report.CanonicalReportV1TextRenderer;
import dev.fixtureguard.core.report.ConfigurationResolvedReportOrchestrator;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.project.MavenProject;

/** Executes the field-free D021 Maven-to-core mapping. */
final class MavenCheckExecution {
    private MavenCheckExecution() {}

    static void execute(String config, MavenProject project, Log log)
            throws MojoExecutionException, MojoFailureException {
        execute(
                config,
                project,
                log,
                Clock::systemUTC,
                ConfigurationResolvedReportOrchestrator::createReport,
                CanonicalReportV1TextRenderer::render);
    }

    static void execute(
            String config,
            MavenProject project,
            Log log,
            ClockSource clockSource,
            ReportCreator reportCreator,
            TextRenderer textRenderer)
            throws MojoExecutionException, MojoFailureException {
        if (config == null || config.isEmpty() || config.isBlank()) {
            throw MavenDiagnosticV1.invalidConfigurationFailure();
        }

        Path configurationPath;
        try {
            configurationPath = Path.of(config);
            if (!configurationPath.isAbsolute()) {
                configurationPath =
                        project.getBasedir().toPath().resolve(configurationPath);
            }
        } catch (InvalidPathException failure) {
            throw MavenDiagnosticV1.invalidConfigurationFailure();
        } catch (RuntimeException failure) {
            throw MavenDiagnosticV1.toolFailure();
        }

        boolean clean;
        List<String> lines;
        try {
            Clock clock = clockSource.systemUTC();
            LocalDate referenceDate = LocalDate.ofInstant(clock.instant(), UTC);
            CanonicalReportV1 report =
                    reportCreator.create(configurationPath, referenceDate);
            clean = report.isClean();
            byte[] rendered = textRenderer.render(report);
            lines = framedLines(rendered);
        } catch (FixtureSelectionException failure) {
            throw MavenDiagnosticV1.failure(failure);
        } catch (RuntimeException failure) {
            throw MavenDiagnosticV1.toolFailure();
        }

        try {
            for (String line : lines) {
                log.info(line);
            }
        } catch (RuntimeException failure) {
            throw MavenDiagnosticV1.toolFailure();
        }

        if (!clean) {
            throw new MojoFailureException("FixtureGuard findings detected.");
        }
    }

    private static List<String> framedLines(byte[] rendered) {
        if (rendered == null || rendered.length == 0 || hasUtf8Bom(rendered)) {
            throw invalidText();
        }

        String text;
        try {
            text = UTF_8.newDecoder()
                    .onMalformedInput(REPORT)
                    .onUnmappableCharacter(REPORT)
                    .decode(ByteBuffer.wrap(rendered))
                    .toString();
        } catch (CharacterCodingException failure) {
            throw invalidText();
        }

        if (text.isEmpty()
                || text.charAt(text.length() - 1) != '\n'
                || (text.length() > 1 && text.charAt(text.length() - 2) == '\n')
                || text.indexOf('\r') >= 0) {
            throw invalidText();
        }

        List<String> lines = new ArrayList<>();
        int lineStart = 0;
        for (int index = 0; index < text.length(); index++) {
            if (text.charAt(index) != '\n') {
                continue;
            }
            if (index == lineStart) {
                throw invalidText();
            }
            lines.add(text.substring(lineStart, index));
            lineStart = index + 1;
        }
        if (lineStart != text.length() || lines.isEmpty()) {
            throw invalidText();
        }
        return List.copyOf(lines);
    }

    private static boolean hasUtf8Bom(byte[] rendered) {
        return rendered.length >= 3
                && (rendered[0] & 0xff) == 0xef
                && (rendered[1] & 0xff) == 0xbb
                && (rendered[2] & 0xff) == 0xbf;
    }

    private static IllegalStateException invalidText() {
        return new IllegalStateException("invalid canonical text framing");
    }

    @FunctionalInterface
    interface ClockSource {
        Clock systemUTC();
    }

    @FunctionalInterface
    interface ReportCreator {
        CanonicalReportV1 create(Path configurationPath, LocalDate referenceDate)
                throws FixtureSelectionException;
    }

    @FunctionalInterface
    interface TextRenderer {
        byte[] render(CanonicalReportV1 report);
    }

}
