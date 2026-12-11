package dev.fixtureguard.cli;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.report.CanonicalReportV1;
import dev.fixtureguard.core.report.CanonicalReportV1JsonRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1SarifRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1TextRenderer;
import dev.fixtureguard.core.report.ConfigurationResolvedReportOrchestrator;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public final class GlobalRawValueLeakageEvidenceTest {
    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-06-01T12:00:00Z"), ZoneOffset.UTC);
    private static final byte[] TOOL_FAILURE =
            bytes("fixtureguard.diagnostic.v1 category=tool-failure\n");

    public void testAbsenceCheckerRejectsTestOnlyLeakWithCategoryOnlyFailure() {
        runEvidence(this::absenceCheckerRejectsTestOnlyLeak);
    }

    private void absenceCheckerRejectsTestOnlyLeak() {
        String marker = RawValueLeakageTestSupport.runtimeMarker();
        ConfigurationResolvedCheckOutcomePlanner.ReportRenderer leakingCollaborator =
                ignored -> bytes(marker);

        AssertionError detected = null;
        try {
            RawValueLeakageTestSupport.assertAbsent(
                    marker,
                    leakingCollaborator.render(CanonicalReportV1.create(List.of())));
        } catch (AssertionError failure) {
            detected = failure;
        }

        CliTestSupport.assertTrue(
                detected != null,
                "positive-control leak was not detected");

        if (!RawValueLeakageTestSupport.FAILURE_CATEGORY.equals(
                        detected.getMessage())
                || detected.getCause() != null
                || detected.getSuppressed().length != 0
                || detected.getStackTrace().length != 0) {
            throw RawValueLeakageTestSupport.categoryFailure();
        }
        RawValueLeakageTestSupport.assertAbsent(marker, detected);
    }

    public void testPlannerAndDiagnosticsExposeOnlyExactSafeSurfaces() {
        runEvidence(this::plannerAndDiagnosticsExposeOnlySafeSurfaces);
    }

    private void plannerAndDiagnosticsExposeOnlySafeSurfaces()
            throws Exception {
        String marker = RawValueLeakageTestSupport.runtimeMarker();
        CanonicalReportV1 report = failingReport();
        Path suppliedPath = Path.of(marker + ".yml");

        for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format :
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()) {
            int[] reportCalls = {0};
            int[] rendererCalls = {0, 0, 0};
            byte[] expected = render(format, report);
            ConfigurationResolvedCheckOutcome outcome =
                    ConfigurationResolvedCheckOutcomePlanner.planForTest(
                            suppliedPath,
                            FIXED_CLOCK,
                            format,
                            (path, date) -> {
                                reportCalls[0]++;
                                CliTestSupport.assertSame(
                                        suppliedPath,
                                        path,
                                        "planner changed configuration identity");
                                return report;
                            },
                            recordingRenderer(report, rendererCalls, 0),
                            recordingRenderer(report, rendererCalls, 1),
                            recordingRenderer(report, rendererCalls, 2));

            CliTestSupport.assertEquals(
                    1, reportCalls[0], "planner report count changed");
            for (int index = 0; index < rendererCalls.length; index++) {
                CliTestSupport.assertEquals(
                        index == format.ordinal() ? 1 : 0,
                        rendererCalls[index],
                        "planner selected-renderer count changed");
            }
            assertOutcome(outcome, 1, expected, new byte[0]);
            RawValueLeakageTestSupport.assertAbsent(
                    marker,
                    outcome.stdout(),
                    outcome.stderr(),
                    outcome.toString(),
                    report.toString(),
                    report.findings());
        }

        MarkerRuntimeException reportFailure = new MarkerRuntimeException(marker);
        int[] forbiddenRendererCalls = {0};
        ConfigurationResolvedCheckOutcome failedReport =
                ConfigurationResolvedCheckOutcomePlanner.planForTest(
                        suppliedPath,
                        FIXED_CLOCK,
                        (path, date) -> {
                            throw reportFailure;
                        },
                        ignored -> {
                            forbiddenRendererCalls[0]++;
                            return bytes("unreachable\n");
                        });
        CliTestSupport.assertEquals(
                0,
                forbiddenRendererCalls[0],
                "renderer ran after report failure");
        assertOutcome(failedReport, 2, new byte[0], TOOL_FAILURE);
        RawValueLeakageTestSupport.assertAbsent(
                marker,
                failedReport.stdout(),
                failedReport.stderr(),
                failedReport.toString());

        for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format :
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()) {
            int[] calls = {0, 0, 0};
            ConfigurationResolvedCheckOutcome failedRenderer =
                    ConfigurationResolvedCheckOutcomePlanner.planForTest(
                            suppliedPath,
                            FIXED_CLOCK,
                            format,
                            (path, date) -> report,
                            failingRenderer(marker, calls, 0),
                            failingRenderer(marker, calls, 1),
                            failingRenderer(marker, calls, 2));
            for (int index = 0; index < calls.length; index++) {
                CliTestSupport.assertEquals(
                        index == format.ordinal() ? 1 : 0,
                        calls[index],
                        "renderer failure crossed format boundary");
            }
            assertOutcome(failedRenderer, 2, new byte[0], TOOL_FAILURE);
            RawValueLeakageTestSupport.assertAbsent(
                    marker,
                    failedRenderer.stdout(),
                    failedRenderer.stderr(),
                    failedRenderer.toString());
        }

        Constructor<FixtureSelectionException> constructor =
                FixtureSelectionException.class.getDeclaredConstructor(
                        FixtureSelectionError.class, String.class);
        constructor.setAccessible(true);
        FixtureSelectionException unsafeCoordinate =
                constructor.newInstance(
                        FixtureSelectionError.INVALID_CONFIGURATION,
                        "/" + marker);
        DiagnosticV1 diagnostic =
                DiagnosticV1Mapper.mapConfigurationResolved(unsafeCoordinate);
        CliTestSupport.assertTrue(
                diagnostic.path().isEmpty(),
                "unsafe diagnostic coordinate was retained");
        byte[] diagnosticBytes = DiagnosticV1Renderer.render(diagnostic);
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=invalid-configuration\n",
                diagnosticBytes,
                "mapped diagnostic bytes changed");
        RawValueLeakageTestSupport.assertAbsent(
                marker,
                diagnostic.path(),
                diagnostic.toString(),
                diagnosticBytes,
                DiagnosticV1Renderer.render(DiagnosticV1.unexpectedToolFailure()),
                DiagnosticV1Renderer.render(DiagnosticV1.malformedUsage()));
    }

    public void testCoordinatorUsesOnlySafePlansDiagnosticsAndChannels() {
        runEvidence(this::coordinatorUsesOnlySafePlansDiagnosticsAndChannels);
    }

    private void coordinatorUsesOnlySafePlansDiagnosticsAndChannels() {
        String marker = RawValueLeakageTestSupport.runtimeMarker();

        RecordingChannel malformedOut = new RecordingChannel();
        RecordingChannel malformedErr = new RecordingChannel();
        int[] malformedTransportCalls = {0};
        int malformedExit =
                CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                        new String[] {"check", "--config", marker, "extra"},
                        () -> {
                            throw new AssertionError("malformed route acquired version");
                        },
                        () -> {
                            throw new AssertionError("malformed route acquired directory");
                        },
                        () -> {
                            throw new AssertionError("malformed route acquired clock");
                        },
                        malformedOut,
                        malformedErr,
                        operand -> {
                            throw new AssertionError("malformed route parsed a path");
                        },
                        version -> {
                            throw new AssertionError("malformed route rendered version");
                        },
                        (path, clock, format) -> {
                            throw new AssertionError("malformed route planned a check");
                        },
                        (version, stdout, stderr) -> {
                            throw new AssertionError("malformed route transported version");
                        },
                        (outcome, stdout, stderr) -> {
                            malformedTransportCalls[0]++;
                            return RuntimeOutputTransport.transportCheck(
                                    outcome, stdout, stderr);
                        });
        CliTestSupport.assertEquals(2, malformedExit, "malformed exit changed");
        CliTestSupport.assertEquals(
                1,
                malformedTransportCalls[0],
                "malformed diagnostic transport count changed");
        assertUntouched(malformedOut, "malformed stdout");
        assertChannel(
                malformedErr,
                bytes("fixtureguard.diagnostic.v1 category=malformed-usage\n"),
                "malformed stderr");
        RawValueLeakageTestSupport.assertAbsent(
                marker, malformedOut.bytes(), malformedErr.bytes());

        RecordingChannel versionOut = new RecordingChannel();
        RecordingChannel versionErr = new RecordingChannel();
        int invalidVersionExit =
                CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                        new String[] {"version"},
                        () -> marker,
                        () -> Path.of("unreachable"),
                        () -> FIXED_CLOCK,
                        versionOut,
                        versionErr,
                        Path::of,
                        VersionOutputV1Renderer::render,
                        (path, clock, format) ->
                                ConfigurationResolvedCheckOutcome.complete(
                                        true, bytes("unreachable\n")),
                        RuntimeOutputTransport::transportVersion,
                        RuntimeOutputTransport::transportCheck);
        CliTestSupport.assertEquals(
                2, invalidVersionExit, "invalid-version exit changed");
        assertUntouched(versionOut, "invalid-version stdout");
        assertChannel(versionErr, TOOL_FAILURE, "invalid-version stderr");
        RawValueLeakageTestSupport.assertAbsent(
                marker, versionOut.bytes(), versionErr.bytes());

        CanonicalReportV1 report;
        try {
            report = failingReport();
        } catch (Exception failure) {
            throw RawValueLeakageTestSupport.categoryFailure();
        }
        byte[] expected = CanonicalReportV1SarifRenderer.render(report);
        ConfigurationResolvedCheckOutcome planned =
                ConfigurationResolvedCheckOutcome.complete(false, expected);
        RecordingChannel checkOut = new RecordingChannel();
        RecordingChannel checkErr = new RecordingChannel();
        int[] plannerCalls = {0};
        int checkExit =
                CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                        new String[] {
                            "check", "--config", "fixtureguard.yml", "--format", "sarif"
                        },
                        () -> "unreachable",
                        () -> Path.of("synthetic-root"),
                        () -> FIXED_CLOCK,
                        checkOut,
                        checkErr,
                        Path::of,
                        VersionOutputV1Renderer::render,
                        (path, clock, format) -> {
                            plannerCalls[0]++;
                            CliTestSupport.assertSame(
                                    ConfigurationResolvedCheckOutcomePlanner.ReportFormat.SARIF,
                                    format,
                                    "coordinator format changed");
                            return planned;
                        },
                        RuntimeOutputTransport::transportVersion,
                        RuntimeOutputTransport::transportCheck);
        CliTestSupport.assertEquals(1, checkExit, "coordinated check exit changed");
        CliTestSupport.assertEquals(
                1, plannerCalls[0], "coordinated planner count changed");
        assertChannel(checkOut, expected, "coordinated stdout");
        assertUntouched(checkErr, "coordinated stderr");
        RawValueLeakageTestSupport.assertAbsent(
                marker, checkOut.bytes(), checkErr.bytes(), planned.toString());

        RecordingChannel failureOut = new RecordingChannel();
        RecordingChannel failureErr = new RecordingChannel();
        int failedExit =
                CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                        new String[] {"check", "--config", "fixtureguard.yml"},
                        () -> "unreachable",
                        () -> Path.of("synthetic-root"),
                        () -> FIXED_CLOCK,
                        failureOut,
                        failureErr,
                        operand -> {
                            throw new MarkerRuntimeException(marker);
                        },
                        VersionOutputV1Renderer::render,
                        (path, clock, format) -> planned,
                        RuntimeOutputTransport::transportVersion,
                        RuntimeOutputTransport::transportCheck);
        CliTestSupport.assertEquals(2, failedExit, "coordinator failure exit changed");
        assertUntouched(failureOut, "coordinator-failure stdout");
        assertChannel(failureErr, TOOL_FAILURE, "coordinator-failure stderr");
        RawValueLeakageTestSupport.assertAbsent(
                marker, failureOut.bytes(), failureErr.bytes());
    }

    public void testTransportFailuresRemainCategoryOnlyAndAreNeverRetried() {
        runEvidence(this::transportFailuresRemainCategoryOnlyAndAreNeverRetried);
    }

    private void transportFailuresRemainCategoryOnlyAndAreNeverRetried() {
        String marker = RawValueLeakageTestSupport.runtimeMarker();
        byte[] payload = bytes("fixtureguard.text.v1 outcome=clean\n");
        ConfigurationResolvedCheckOutcome success =
                ConfigurationResolvedCheckOutcome.complete(true, payload);

        RecordingChannel successfulOut = new RecordingChannel();
        RecordingChannel successfulErr = new RecordingChannel();
        int successExit =
                RuntimeOutputTransport.transportCheck(
                        success, successfulOut, successfulErr);
        CliTestSupport.assertEquals(0, successExit, "transport success exit changed");
        assertChannel(successfulOut, payload, "transport-success stdout");
        assertUntouched(successfulErr, "transport-success stderr");

        for (FailurePoint point : FailurePoint.values()) {
            FailingChannel stdout = new FailingChannel(marker, point);
            RecordingChannel stderr = new RecordingChannel();
            int exit = RuntimeOutputTransport.transportCheck(success, stdout, stderr);

            CliTestSupport.assertEquals(2, exit, "stdout failure exit changed");
            CliTestSupport.assertEquals(
                    1, stdout.writeCalls(), "stdout failure write was retried");
            CliTestSupport.assertEquals(
                    point.failsOnFlush() ? 1 : 0,
                    stdout.flushCalls(),
                    "stdout failure flush count changed");
            assertChannel(stderr, TOOL_FAILURE, "stdout-failure diagnostic");
            RawValueLeakageTestSupport.assertAbsent(
                    marker, stdout.bytes(), stderr.bytes());
        }

        ConfigurationResolvedCheckOutcome plannedFailure =
                ConfigurationResolvedCheckOutcome.failure(
                        DiagnosticV1.malformedUsage());
        for (FailurePoint point : FailurePoint.values()) {
            RecordingChannel stdout = new RecordingChannel();
            FailingChannel stderr = new FailingChannel(marker, point);
            int exit =
                    RuntimeOutputTransport.transportCheck(
                            plannedFailure, stdout, stderr);

            CliTestSupport.assertEquals(
                    2, exit, "diagnostic failure exit changed");
            assertUntouched(stdout, "planned-failure stdout");
            CliTestSupport.assertEquals(
                    1, stderr.writeCalls(), "diagnostic write was retried");
            CliTestSupport.assertEquals(
                    point.failsOnFlush() ? 1 : 0,
                    stderr.flushCalls(),
                    "diagnostic flush count changed");
            RawValueLeakageTestSupport.assertAbsent(
                    marker, stdout.bytes(), stderr.bytes());
        }
    }

    public void testClassNameProcessOutputsRemainExactAndAmbientIndependent() {
        runEvidence(this::classNameProcessOutputsRemainExactAndAmbientIndependent);
    }

    private void classNameProcessOutputsRemainExactAndAmbientIndependent()
            throws Exception {
        String marker = RawValueLeakageTestSupport.runtimeMarker();
        Path root = Files.createTempDirectory("fixtureguard-global-cli-");
        try {
            Path executionDirectory = Files.createDirectory(root.resolve("execution"));
            Path fixtures = Files.createDirectory(root.resolve("fixtures"));
            Path cleanFixture = fixtures.resolve("clean.txt");
            Path findingFixture = fixtures.resolve("input.txt");
            Path cleanConfiguration = root.resolve("fixtureguard-clean.yml");
            Path findingConfiguration = root.resolve("fixtureguard-finding.yml");
            Path invalidConfiguration = root.resolve("fixtureguard-invalid.yml");
            Path waiverConfiguration = root.resolve("fixtureguard-waiver.yml");
            Path waiverFile = root.resolve("waiver.yml");

            Files.writeString(
                    cleanFixture, "synthetic placeholder\n", StandardCharsets.UTF_8);
            Files.writeString(
                    findingFixture,
                    marker + "@" + String.join(".", "fixture", "dev") + "\n",
                    StandardCharsets.UTF_8);
            Files.writeString(
                    cleanConfiguration,
                    configuration("fixtures/clean.txt", null),
                    StandardCharsets.UTF_8);
            Files.writeString(
                    findingConfiguration,
                    configuration("fixtures/input.txt", null),
                    StandardCharsets.UTF_8);
            Files.writeString(
                    invalidConfiguration,
                    configuration("fixtures/clean.txt", null)
                            + marker
                            + ": true\n",
                    StandardCharsets.UTF_8);
            Files.writeString(
                    waiverConfiguration,
                    configuration("fixtures/clean.txt", "waiver.yml"),
                    StandardCharsets.UTF_8);
            Files.writeString(
                    waiverFile,
                    "schema: fixtureguard.waivers.v1\n"
                            + "waivers:\n"
                            + "  - fingerprint: \"fgfp1:"
                            + "0".repeat(64)
                            + "\"\n"
                            + "    reason: \""
                            + marker
                            + "\"\n"
                            + "    expiry: \""
                            + marker
                            + "\"\n",
                    StandardCharsets.UTF_8);

            CanonicalReportV1 cleanReport =
                    ConfigurationResolvedReportOrchestrator.createReport(
                            cleanConfiguration, LocalDate.parse("2026-06-01"));
            CanonicalReportV1 findingReport =
                    ConfigurationResolvedReportOrchestrator.createReport(
                            findingConfiguration, LocalDate.parse("2026-06-01"));

            ProcessFormat[] formats = {
                new ProcessFormat(null,
                        ConfigurationResolvedCheckOutcomePlanner.ReportFormat.TEXT),
                new ProcessFormat("text",
                        ConfigurationResolvedCheckOutcomePlanner.ReportFormat.TEXT),
                new ProcessFormat("json",
                        ConfigurationResolvedCheckOutcomePlanner.ReportFormat.JSON),
                new ProcessFormat("sarif",
                        ConfigurationResolvedCheckOutcomePlanner.ReportFormat.SARIF)
            };
            for (ProcessFormat format : formats) {
                assertProcess(
                        marker,
                        runCheck(
                                executionDirectory,
                                marker,
                                cleanConfiguration,
                                format.argument()),
                        0,
                        render(format.format(), cleanReport),
                        new byte[0]);
                assertProcess(
                        marker,
                        runCheck(
                                executionDirectory,
                                marker,
                                findingConfiguration,
                                format.argument()),
                        1,
                        render(format.format(), findingReport),
                        new byte[0]);
            }

            assertProcess(
                    marker,
                    runSubprocess(
                            executionDirectory,
                            marker,
                            "check",
                            "--config",
                            marker,
                            "--format",
                            "JSON"),
                    2,
                    new byte[0],
                    bytes("fixtureguard.diagnostic.v1 category=malformed-usage\n"));
            assertProcess(
                    marker,
                    runCheck(
                            executionDirectory,
                            marker,
                            root.resolve("missing.yml"),
                            "sarif"),
                    2,
                    new byte[0],
                    bytes(
                            "fixtureguard.diagnostic.v1 category=unavailable-input"
                                    + " path=\"missing.yml\"\n"));
            assertProcess(
                    marker,
                    runCheck(
                            executionDirectory,
                            marker,
                            invalidConfiguration,
                            "json"),
                    2,
                    new byte[0],
                    bytes(
                            "fixtureguard.diagnostic.v1"
                                    + " category=invalid-configuration\n"));
            assertProcess(
                    marker,
                    runCheck(
                            executionDirectory,
                            marker,
                            waiverConfiguration,
                            "text"),
                    2,
                    new byte[0],
                    bytes("fixtureguard.diagnostic.v1 category=invalid-waiver\n"));
        } catch (AssertionError failure) {
            throw failure;
        } catch (Exception failure) {
            throw RawValueLeakageTestSupport.categoryFailure();
        } finally {
            deleteTree(root);
        }
    }

    private static ConfigurationResolvedCheckOutcomePlanner.ReportRenderer
            recordingRenderer(
                    CanonicalReportV1 expected,
                    int[] calls,
                    int index) {
        return report -> {
            calls[index]++;
            CliTestSupport.assertSame(
                    expected,
                    report,
                    "selected renderer received another report");
            return switch (index) {
                case 0 -> CanonicalReportV1TextRenderer.render(report);
                case 1 -> CanonicalReportV1JsonRenderer.render(report);
                case 2 -> CanonicalReportV1SarifRenderer.render(report);
                default -> throw new AssertionError("renderer inventory changed");
            };
        };
    }

    private static ConfigurationResolvedCheckOutcomePlanner.ReportRenderer
            failingRenderer(String marker, int[] calls, int index) {
        return report -> {
            calls[index]++;
            throw new MarkerRuntimeException(marker);
        };
    }

    private static CanonicalReportV1 failingReport() throws Exception {
        Constructor<SafeFinding> findingConstructor =
                SafeFinding.class.getDeclaredConstructor(
                        String.class,
                        String.class,
                        String.class,
                        int.class,
                        int.class,
                        String.class,
                        String.class);
        findingConstructor.setAccessible(true);
        SafeFinding finding =
                findingConstructor.newInstance(
                        "email",
                        "error",
                        "fixtures/input.txt",
                        1,
                        1,
                        "fgfp1:" + "0".repeat(64),
                        "Potential email candidate");
        Constructor<EvaluatedFinding> evaluatedConstructor =
                EvaluatedFinding.class.getDeclaredConstructor(
                        SafeFinding.class, EvaluatedFinding.WaiverState.class);
        evaluatedConstructor.setAccessible(true);
        EvaluatedFinding evaluated =
                evaluatedConstructor.newInstance(
                        finding, EvaluatedFinding.WaiverState.UNWAIVED);
        return CanonicalReportV1.create(List.of(evaluated));
    }

    private static byte[] render(
            ConfigurationResolvedCheckOutcomePlanner.ReportFormat format,
            CanonicalReportV1 report) {
        return switch (format) {
            case TEXT -> CanonicalReportV1TextRenderer.render(report);
            case JSON -> CanonicalReportV1JsonRenderer.render(report);
            case SARIF -> CanonicalReportV1SarifRenderer.render(report);
        };
    }

    private static void assertOutcome(
            ConfigurationResolvedCheckOutcome outcome,
            int expectedExit,
            byte[] expectedOut,
            byte[] expectedErr) {
        CliTestSupport.assertEquals(
                expectedExit, outcome.exitCode(), "planned exit changed");
        CliTestSupport.assertArrayEquals(
                expectedOut, outcome.stdout(), "planned stdout changed");
        CliTestSupport.assertArrayEquals(
                expectedErr, outcome.stderr(), "planned stderr changed");
    }

    private static void assertChannel(
            RecordingChannel channel, byte[] expected, String label) {
        CliTestSupport.assertEquals(
                1, channel.writeCalls(), label + " write count changed");
        CliTestSupport.assertEquals(
                1, channel.flushCalls(), label + " flush count changed");
        CliTestSupport.assertArrayEquals(
                expected, channel.bytes(), label + " bytes changed");
    }

    private static void assertUntouched(RecordingChannel channel, String label) {
        CliTestSupport.assertEquals(
                0, channel.writeCalls(), label + " write count changed");
        CliTestSupport.assertEquals(
                0, channel.flushCalls(), label + " flush count changed");
        CliTestSupport.assertEquals(
                0, channel.bytes().length, label + " bytes changed");
    }

    private static String configuration(String nomination, String waiver) {
        return "schema: fixtureguard.config.v1\n"
                + "paths: [\""
                + nomination
                + "\"]\n"
                + "detectors: [email]\n"
                + (waiver == null ? "" : "waiverFile: \"" + waiver + "\"\n");
    }

    private static ProcessResult runCheck(
            Path directory,
            String marker,
            Path configuration,
            String format) {
        if (format == null) {
            return runSubprocess(
                    directory,
                    marker,
                    "check",
                    "--config",
                    configuration.toString());
        }
        return runSubprocess(
                directory,
                marker,
                "check",
                "--config",
                configuration.toString(),
                "--format",
                format);
    }

    private static ProcessResult runSubprocess(
            Path directory, String marker, String... arguments) {
        ExecutorService readers = Executors.newFixedThreadPool(2);
        Process process = null;
        try {
            String configuredClasspath =
                    System.getProperty("surefire.test.class.path");
            if (configuredClasspath == null || configuredClasspath.isEmpty()) {
                throw RawValueLeakageTestSupport.categoryFailure();
            }
            String java =
                    Path.of(System.getProperty("java.home"), "bin", "java")
                            .toString();
            List<String> command = new ArrayList<>();
            command.add(java);
            command.add("-Duser.language=tr");
            command.add("-Duser.country=TR");
            command.add("-Duser.timezone=Pacific/Kiritimati");
            command.add("-Dfixtureguard.test.unrelated=" + marker);
            command.add("-cp");
            command.add(configuredClasspath);
            command.add("dev.fixtureguard.cli.FixturePrivacyLintCli");
            command.addAll(List.of(arguments));

            ProcessBuilder builder = new ProcessBuilder(command);
            builder.directory(directory.toFile());
            builder.environment().put("LANG", "tr_TR.UTF-8");
            builder.environment().put("LC_ALL", "tr_TR.UTF-8");
            builder.environment().put("TZ", "Pacific/Kiritimati");
            builder.environment().put("FIXTUREGUARD_TEST_UNRELATED", marker);
            process = builder.start();
            Process started = process;
            Future<byte[]> stdout =
                    readers.submit(() -> readAll(started.getInputStream()));
            Future<byte[]> stderr =
                    readers.submit(() -> readAll(started.getErrorStream()));
            if (!process.waitFor(30, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw RawValueLeakageTestSupport.categoryFailure();
            }
            return new ProcessResult(
                    process.exitValue(), stdout.get(), stderr.get());
        } catch (AssertionError failure) {
            throw failure;
        } catch (Exception failure) {
            throw RawValueLeakageTestSupport.categoryFailure();
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
            readers.shutdownNow();
        }
    }

    private static byte[] readAll(InputStream input) throws IOException {
        try (input) {
            return input.readAllBytes();
        }
    }

    private static void assertProcess(
            String marker,
            ProcessResult result,
            int expectedExit,
            byte[] expectedOut,
            byte[] expectedErr) {
        CliTestSupport.assertEquals(
                expectedExit, result.exit(), "subprocess exit changed");
        CliTestSupport.assertArrayEquals(
                expectedOut, result.stdout(), "subprocess stdout changed");
        CliTestSupport.assertArrayEquals(
                expectedErr, result.stderr(), "subprocess stderr changed");
        RawValueLeakageTestSupport.assertAbsent(
                marker, result.stdout(), result.stderr(), result.toString());
    }

    private static void deleteTree(Path root) {
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException failure) {
            throw RawValueLeakageTestSupport.categoryFailure();
        }
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static void runEvidence(Evidence evidence) {
        try {
            evidence.run();
        } catch (AssertionError failure) {
            throw RawValueLeakageTestSupport.categoryFailure();
        } catch (RuntimeException failure) {
            throw RawValueLeakageTestSupport.categoryFailure();
        } catch (Exception failure) {
            throw RawValueLeakageTestSupport.categoryFailure();
        }
    }

    private static final class RecordingChannel
            implements RuntimeOutputTransport.ByteChannel {
        private final ByteArrayOutputStream output = new ByteArrayOutputStream();
        private int writeCalls;
        private int flushCalls;

        @Override
        public void write(byte[] value) {
            writeCalls++;
            output.writeBytes(value);
        }

        @Override
        public void flush() {
            flushCalls++;
        }

        byte[] bytes() {
            return output.toByteArray();
        }

        int writeCalls() {
            return writeCalls;
        }

        int flushCalls() {
            return flushCalls;
        }
    }

    private static final class FailingChannel
            implements RuntimeOutputTransport.ByteChannel {
        private final String marker;
        private final FailurePoint point;
        private final ByteArrayOutputStream output = new ByteArrayOutputStream();
        private int writeCalls;
        private int flushCalls;

        private FailingChannel(String marker, FailurePoint point) {
            this.marker = marker;
            this.point = point;
        }

        @Override
        public void write(byte[] value) throws IOException {
            writeCalls++;
            if (!point.failsOnFlush()) {
                throw point.failure(marker);
            }
            output.writeBytes(value);
        }

        @Override
        public void flush() throws IOException {
            flushCalls++;
            throw point.failure(marker);
        }

        byte[] bytes() {
            return output.toByteArray();
        }

        int writeCalls() {
            return writeCalls;
        }

        int flushCalls() {
            return flushCalls;
        }
    }

    private static final class MarkerRuntimeException extends RuntimeException {
        private MarkerRuntimeException(String marker) {
            super(marker, new IllegalStateException(marker), true, false);
            addSuppressed(new IllegalArgumentException(marker));
        }
    }

    private enum FailurePoint {
        CHECKED_WRITE(false, true),
        CHECKED_FLUSH(true, true),
        UNCHECKED_WRITE(false, false),
        UNCHECKED_FLUSH(true, false);

        private final boolean flush;
        private final boolean checked;

        FailurePoint(boolean flush, boolean checked) {
            this.flush = flush;
            this.checked = checked;
        }

        boolean failsOnFlush() {
            return flush;
        }

        IOException failure(String marker) {
            if (!checked) {
                throw new MarkerRuntimeException(marker);
            }
            IOException failure =
                    new IOException(marker, new IllegalStateException(marker));
            failure.addSuppressed(new IllegalArgumentException(marker));
            return failure;
        }
    }

    private record ProcessFormat(
            String argument,
            ConfigurationResolvedCheckOutcomePlanner.ReportFormat format) {}

    private record ProcessResult(int exit, byte[] stdout, byte[] stderr) {}

    @FunctionalInterface
    private interface Evidence {
        void run() throws Exception;
    }
}
