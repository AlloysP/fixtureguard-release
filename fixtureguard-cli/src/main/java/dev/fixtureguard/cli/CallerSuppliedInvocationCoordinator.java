package dev.fixtureguard.cli;

import java.nio.file.Path;
import java.time.Clock;

/**
 * Coordinates one exact invocation through existing CLI primitives.
 */
final class CallerSuppliedInvocationCoordinator {
    private CallerSuppliedInvocationCoordinator() {}

    static int coordinate(
            String[] arguments,
            RuntimeOutputTransport.ByteChannel stdout,
            RuntimeOutputTransport.ByteChannel stderr) {
        return coordinateWithSourcesForTest(
                arguments,
                ArtifactVersionResourceLoader::load,
                () -> Path.of("").toAbsolutePath(),
                Clock::systemUTC,
                stdout,
                stderr,
                Path::of,
                VersionOutputV1Renderer::render,
                ConfigurationResolvedCheckOutcomePlanner::plan,
                RuntimeOutputTransport::transportVersion,
                RuntimeOutputTransport::transportCheck);
    }

    static int coordinateWithSourcesForTest(
            String[] arguments,
            ArtifactVersionSource artifactVersionSource,
            WorkingDirectorySource workingDirectorySource,
            ClockSource clockSource,
            RuntimeOutputTransport.ByteChannel stdout,
            RuntimeOutputTransport.ByteChannel stderr,
            PathParser pathParser,
            VersionRenderer versionRenderer,
            CheckPlanner checkPlanner,
            VersionTransport versionTransport,
            CheckTransport checkTransport) {
        if (isVersion(arguments)) {
            return coordinateVersion(
                    artifactVersionSource,
                    stdout,
                    stderr,
                    versionRenderer,
                    versionTransport,
                    checkTransport);
        }
        ConfigurationResolvedCheckOutcomePlanner.ReportFormat format =
                checkFormat(arguments);
        if (format != null) {
            return coordinateCheck(
                    arguments[2],
                    format,
                    workingDirectorySource,
                    clockSource,
                    stdout,
                    stderr,
                    pathParser,
                    checkPlanner,
                    checkTransport);
        }
        return transportFailure(
                DiagnosticV1.malformedUsage(),
                stdout,
                stderr,
                checkTransport);
    }

    private static boolean isVersion(String[] arguments) {
        return arguments != null
                && arguments.length == 1
                && "version".equals(arguments[0]);
    }

    private static ConfigurationResolvedCheckOutcomePlanner.ReportFormat checkFormat(
            String[] arguments) {
        if (arguments == null
                || (arguments.length != 3 && arguments.length != 5)
                || !"check".equals(arguments[0])
                || !"--config".equals(arguments[1])
                || arguments[2] == null
                || arguments[2].isEmpty()) {
            return null;
        }
        if (arguments.length == 3) {
            return ConfigurationResolvedCheckOutcomePlanner.ReportFormat.TEXT;
        }
        if (!"--format".equals(arguments[3])) {
            return null;
        }
        if ("text".equals(arguments[4])) {
            return ConfigurationResolvedCheckOutcomePlanner.ReportFormat.TEXT;
        }
        if ("json".equals(arguments[4])) {
            return ConfigurationResolvedCheckOutcomePlanner.ReportFormat.JSON;
        }
        if ("sarif".equals(arguments[4])) {
            return ConfigurationResolvedCheckOutcomePlanner.ReportFormat.SARIF;
        }
        return null;
    }

    private static int coordinateVersion(
            ArtifactVersionSource artifactVersionSource,
            RuntimeOutputTransport.ByteChannel stdout,
            RuntimeOutputTransport.ByteChannel stderr,
            VersionRenderer versionRenderer,
            VersionTransport versionTransport,
            CheckTransport checkTransport) {
        byte[] versionBytes;
        try {
            String artifactVersion = artifactVersionSource.load();
            versionBytes = versionRenderer.render(artifactVersion);
        } catch (InvalidArtifactVersionException | RuntimeException ignored) {
            return transportFailure(
                    DiagnosticV1.unexpectedToolFailure(),
                    stdout,
                    stderr,
                    checkTransport);
        }
        return versionTransport.transport(
                versionBytes, stdout, stderr);
    }

    private static int coordinateCheck(
            String operand,
            ConfigurationResolvedCheckOutcomePlanner.ReportFormat format,
            WorkingDirectorySource workingDirectorySource,
            ClockSource clockSource,
            RuntimeOutputTransport.ByteChannel stdout,
            RuntimeOutputTransport.ByteChannel stderr,
            PathParser pathParser,
            CheckPlanner checkPlanner,
            CheckTransport checkTransport) {
        ConfigurationResolvedCheckOutcome outcome;
        try {
            Path workingDirectory = workingDirectorySource.acquire();
            if (workingDirectory == null) {
                throw new NullPointerException();
            }
            Clock clock = clockSource.acquire();
            Path parsedPath = pathParser.parse(operand);
            Path resolvedPath = parsedPath.isAbsolute()
                    ? parsedPath
                    : workingDirectory.resolve(parsedPath);
            outcome = checkPlanner.plan(resolvedPath, clock, format);
        } catch (RuntimeException ignored) {
            return transportFailure(
                    DiagnosticV1.unexpectedToolFailure(),
                    stdout,
                    stderr,
                    checkTransport);
        }
        return checkTransport.transport(outcome, stdout, stderr);
    }

    private static int transportFailure(
            DiagnosticV1 diagnostic,
            RuntimeOutputTransport.ByteChannel stdout,
            RuntimeOutputTransport.ByteChannel stderr,
            CheckTransport checkTransport) {
        return checkTransport.transport(
                ConfigurationResolvedCheckOutcome.failure(diagnostic),
                stdout,
                stderr);
    }

    @FunctionalInterface
    interface ArtifactVersionSource {
        String load() throws InvalidArtifactVersionException;
    }

    @FunctionalInterface
    interface WorkingDirectorySource {
        Path acquire();
    }

    @FunctionalInterface
    interface ClockSource {
        Clock acquire();
    }

    @FunctionalInterface
    interface PathParser {
        Path parse(String operand);
    }

    @FunctionalInterface
    interface VersionRenderer {
        byte[] render(String artifactVersion)
                throws InvalidArtifactVersionException;
    }

    @FunctionalInterface
    interface CheckPlanner {
        ConfigurationResolvedCheckOutcome plan(
                Path configurationPath,
                Clock clock,
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat format);
    }

    @FunctionalInterface
    interface VersionTransport {
        int transport(
                byte[] versionBytes,
                RuntimeOutputTransport.ByteChannel stdout,
                RuntimeOutputTransport.ByteChannel stderr);
    }

    @FunctionalInterface
    interface CheckTransport {
        int transport(
                ConfigurationResolvedCheckOutcome outcome,
                RuntimeOutputTransport.ByteChannel stdout,
                RuntimeOutputTransport.ByteChannel stderr);
    }
}
