package dev.fixtureguard.cli;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;

public final class CallerSuppliedInvocationCoordinatorTest {
    private static final Clock FIXED_CLOCK =
            Clock.fixed(
                    Instant.parse("2026-07-30T12:34:56Z"),
                    ZoneOffset.UTC);

    public void testProductionVersionRendersAndTransportsExactBytesOnce()
            throws Exception {
        String[] arguments = {"version"};
        String[] originalArguments = arguments.clone();
        RecordingChannel stdout = new RecordingChannel();
        RecordingChannel stderr = new RecordingChannel();

        int exit =
                coordinateLegacy(
                        arguments,
                        "1.2.3-rc.1",
                        explosivePath(),
                        explosiveClock(),
                        stdout,
                        stderr);

        CliTestSupport.assertEquals(0, exit, "version exit changed");
        CliTestSupport.assertBytes(
                "fixtureguard.version.v1 artifactVersion=1.2.3-rc.1\n",
                stdout.bytes(),
                "version bytes changed");
        assertSuccessfulChannel(stdout, "version stdout");
        assertUntouchedChannel(stderr, "version stderr");
        CliTestSupport.assertTrue(
                Arrays.equals(originalArguments, arguments),
                "version arguments were mutated");
    }

    public void testProductionRuntimeVersionLoadsFilteredResourceOnce()
            throws Exception {
        RecordingChannel stdout = new RecordingChannel();
        RecordingChannel stderr = new RecordingChannel();

        int exit =
                CallerSuppliedInvocationCoordinator.coordinate(
                        new String[] {"version"}, stdout, stderr);

        CliTestSupport.assertEquals(0, exit, "runtime version exit changed");
        CliTestSupport.assertBytes(
                "fixtureguard.version.v1 artifactVersion=0.1.0-SNAPSHOT\n",
                stdout.bytes(),
                "filtered runtime version bytes changed");
        assertSuccessfulChannel(stdout, "runtime version stdout");
        assertUntouchedChannel(stderr, "runtime version stderr");
    }

    public void testLazySourcesAreStrictlyBranchIsolatedAndAcquiredOnce()
            throws Exception {
        int[] malformedSourceCalls = {0};
        CapturingCheckTransport malformedTransport =
                new CapturingCheckTransport();
        int malformedExit =
                CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                        new String[] {"VERSION"},
                        () -> {
                            malformedSourceCalls[0]++;
                            throw new AssertionError(
                                    "malformed invocation acquired artifact version");
                        },
                        () -> {
                            malformedSourceCalls[0]++;
                            throw new AssertionError(
                                    "malformed invocation acquired working directory");
                        },
                        () -> {
                            malformedSourceCalls[0]++;
                            throw new AssertionError(
                                    "malformed invocation acquired clock");
                        },
                        new RecordingChannel(),
                        new RecordingChannel(),
                        operand -> {
                            throw new AssertionError(
                                    "malformed invocation parsed a path");
                        },
                        artifactVersion -> {
                            throw new AssertionError(
                                    "malformed invocation rendered a version");
                        },
                        (path, clock, format) -> {
                            throw new AssertionError(
                                    "malformed invocation planned a check");
                        },
                        (bytes, stdout, stderr) -> {
                            throw new AssertionError(
                                    "malformed invocation used version transport");
                        },
                        malformedTransport);
        CliTestSupport.assertEquals(
                2, malformedExit, "malformed lazy-source exit changed");
        CliTestSupport.assertEquals(
                0,
                malformedSourceCalls[0],
                "malformed invocation acquired an ambient source");
        CliTestSupport.assertEquals(
                1,
                malformedTransport.calls,
                "malformed diagnostic transport count changed");
        assertFailureOutcome(
                malformedTransport.outcome,
                "fixtureguard.diagnostic.v1 category=malformed-usage\n");

        String artifactVersion = new String("2.4.6");
        byte[] versionBytes =
                text("fixtureguard.version.v1 artifactVersion=2.4.6\n");
        int[] versionSourceCalls = {0};
        int[] versionRendererCalls = {0};
        int[] versionTransportCalls = {0};
        int versionExit =
                CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                        new String[] {"version"},
                        () -> {
                            versionSourceCalls[0]++;
                            return artifactVersion;
                        },
                        () -> {
                            throw new AssertionError(
                                    "version acquired working directory");
                        },
                        () -> {
                            throw new AssertionError("version acquired clock");
                        },
                        new RecordingChannel(),
                        new RecordingChannel(),
                        operand -> {
                            throw new AssertionError("version parsed a path");
                        },
                        suppliedVersion -> {
                            versionRendererCalls[0]++;
                            CliTestSupport.assertSame(
                                    artifactVersion,
                                    suppliedVersion,
                                    "version source identity changed");
                            return versionBytes;
                        },
                        (path, clock, format) -> {
                            throw new AssertionError("version planned a check");
                        },
                        (suppliedBytes, stdout, stderr) -> {
                            versionTransportCalls[0]++;
                            CliTestSupport.assertSame(
                                    versionBytes,
                                    suppliedBytes,
                                    "rendered version identity changed");
                            return 17;
                        },
                        (outcome, stdout, stderr) -> {
                            throw new AssertionError(
                                    "version used check transport");
                        });
        CliTestSupport.assertEquals(
                17, versionExit, "lazy version transport exit changed");
        CliTestSupport.assertEquals(
                1, versionSourceCalls[0], "version source call count changed");
        CliTestSupport.assertEquals(
                1,
                versionRendererCalls[0],
                "version renderer call count changed");
        CliTestSupport.assertEquals(
                1,
                versionTransportCalls[0],
                "version transport call count changed");

        Path workingDirectory = Path.of("synthetic/work");
        Path parsedPath = Path.of("/synthetic/config.yml");
        Clock clock = FIXED_CLOCK;
        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcome.complete(
                        true, text("fixtureguard.text.v1 outcome=clean\n"));
        int[] workingDirectoryCalls = {0};
        int[] clockCalls = {0};
        int[] parserCalls = {0};
        int[] plannerCalls = {0};
        int[] checkTransportCalls = {0};
        int checkExit =
                CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                        new String[] {
                            "check", "--config", "/synthetic/config.yml"
                        },
                        () -> {
                            throw new AssertionError(
                                    "check acquired artifact version");
                        },
                        () -> {
                            workingDirectoryCalls[0]++;
                            return workingDirectory;
                        },
                        () -> {
                            clockCalls[0]++;
                            return clock;
                        },
                        new RecordingChannel(),
                        new RecordingChannel(),
                        operand -> {
                            parserCalls[0]++;
                            return parsedPath;
                        },
                        artifact -> {
                            throw new AssertionError(
                                    "check rendered artifact version");
                        },
                        (configurationPath, suppliedClock, format) -> {
                            plannerCalls[0]++;
                            CliTestSupport.assertSame(
                                    parsedPath,
                                    configurationPath,
                                    "absolute path identity changed");
                            CliTestSupport.assertSame(
                                    clock,
                                    suppliedClock,
                                    "clock source identity changed");
                            CliTestSupport.assertSame(
                                    ConfigurationResolvedCheckOutcomePlanner
                                            .ReportFormat.TEXT,
                                    format,
                                    "omitted selector did not select text");
                            return outcome;
                        },
                        (bytes, stdout, stderr) -> {
                            throw new AssertionError(
                                    "check used version transport");
                        },
                        (suppliedOutcome, stdout, stderr) -> {
                            checkTransportCalls[0]++;
                            CliTestSupport.assertSame(
                                    outcome,
                                    suppliedOutcome,
                                    "check outcome identity changed");
                            return 19;
                        });
        CliTestSupport.assertEquals(
                19, checkExit, "lazy check transport exit changed");
        CliTestSupport.assertEquals(
                1,
                workingDirectoryCalls[0],
                "working-directory source call count changed");
        CliTestSupport.assertEquals(
                1, clockCalls[0], "clock source call count changed");
        CliTestSupport.assertEquals(
                1, parserCalls[0], "path parser call count changed");
        CliTestSupport.assertEquals(
                1, plannerCalls[0], "check planner call count changed");
        CliTestSupport.assertEquals(
                1,
                checkTransportCalls[0],
                "check transport call count changed");
    }

    public void testLazySourceFailuresAreSafeAndFatalErrorsPropagate() {
        RecordingChannel versionStdout = new RecordingChannel();
        RecordingChannel versionStderr = new RecordingChannel();
        int versionExit =
                CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                        new String[] {"version"},
                        () -> {
                            throw new ExplosiveRuntimeException();
                        },
                        () -> explosivePath(),
                        CallerSuppliedInvocationCoordinatorTest::explosiveClock,
                        versionStdout,
                        versionStderr,
                        Path::of,
                        VersionOutputV1Renderer::render,
                        ConfigurationResolvedCheckOutcomePlanner::plan,
                        RuntimeOutputTransport::transportVersion,
                        RuntimeOutputTransport::transportCheck);
        assertToolFailure(versionExit, versionStdout, versionStderr);

        RecordingChannel checkStdout = new RecordingChannel();
        RecordingChannel checkStderr = new RecordingChannel();
        int checkExit =
                CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                        new String[] {
                            "check", "--config", "synthetic/config.yml"
                        },
                        () -> "unused",
                        () -> {
                            throw new ExplosiveRuntimeException();
                        },
                        () -> FIXED_CLOCK,
                        checkStdout,
                        checkStderr,
                        Path::of,
                        VersionOutputV1Renderer::render,
                        ConfigurationResolvedCheckOutcomePlanner::plan,
                        RuntimeOutputTransport::transportVersion,
                        RuntimeOutputTransport::transportCheck);
        assertToolFailure(checkExit, checkStdout, checkStderr);

        AssertionError fatal =
                new AssertionError("synthetic fatal acquisition failure");
        AssertionError observed =
                CliTestSupport.assertThrows(
                        AssertionError.class,
                        () ->
                                CallerSuppliedInvocationCoordinator
                                        .coordinateWithSourcesForTest(
                                                new String[] {"version"},
                                                () -> {
                                                    throw fatal;
                                                },
                                                () -> explosivePath(),
                                                CallerSuppliedInvocationCoordinatorTest
                                                        ::explosiveClock,
                                                new RecordingChannel(),
                                                new RecordingChannel(),
                                                Path::of,
                                                VersionOutputV1Renderer::render,
                                                ConfigurationResolvedCheckOutcomePlanner
                                                        ::plan,
                                                RuntimeOutputTransport
                                                        ::transportVersion,
                                                RuntimeOutputTransport
                                                        ::transportCheck),
                        "fatal acquisition failure was converted");
        CliTestSupport.assertSame(
                fatal, observed, "fatal acquisition identity changed");
    }

    public void testVersionSeamForwardsExactIdentitiesAndTouchesNoCheckInput()
            throws Exception {
        String command = new String("version");
        String[] arguments = {command};
        String artifactVersion = new String("2.3.4-beta.1");
        byte[] rendered = text(
                "fixtureguard.version.v1 artifactVersion=2.3.4-beta.1\n");
        RecordingChannel stdout = new RecordingChannel();
        RecordingChannel stderr = new RecordingChannel();
        int[] rendererCalls = {0};
        int[] transportCalls = {0};

        int exit =
                coordinateForTestLegacy(
                        arguments,
                        artifactVersion,
                        explosivePath(),
                        explosiveClock(),
                        stdout,
                        stderr,
                        operand -> {
                            throw new AssertionError(
                                    "version parsed a configuration operand");
                        },
                        suppliedVersion -> {
                            rendererCalls[0]++;
                            CliTestSupport.assertSame(
                                    artifactVersion,
                                    suppliedVersion,
                                    "artifact-version identity changed");
                            return rendered;
                        },
                        (path, clock, format) -> {
                            throw new AssertionError(
                                    "version invoked check planning");
                        },
                        (bytes, suppliedStdout, suppliedStderr) -> {
                            transportCalls[0]++;
                            CliTestSupport.assertSame(
                                    rendered,
                                    bytes,
                                    "rendered version byte identity changed");
                            CliTestSupport.assertSame(
                                    stdout,
                                    suppliedStdout,
                                    "version stdout identity changed");
                            CliTestSupport.assertSame(
                                    stderr,
                                    suppliedStderr,
                                    "version stderr identity changed");
                            return 37;
                        },
                        (outcome, suppliedStdout, suppliedStderr) -> {
                            throw new AssertionError(
                                    "successful version used check transport");
                        });

        CliTestSupport.assertEquals(
                37, exit, "version transport exit was not returned");
        CliTestSupport.assertEquals(
                1, rendererCalls[0], "version renderer call count changed");
        CliTestSupport.assertEquals(
                1, transportCalls[0], "version transport call count changed");
    }

    public void testMissingInvalidAndUnexpectedVersionFailuresUseOneToolDiagnostic()
            throws Exception {
        String[] invalidVersions = {
            null, "", "v1.2.3", "1.2.3+build", " 1.2.3", "1.2.3 "
        };
        for (String invalidVersion : invalidVersions) {
            RecordingChannel stdout = new RecordingChannel();
            RecordingChannel stderr = new RecordingChannel();

            int exit =
                    coordinateLegacy(
                            new String[] {"version"},
                            invalidVersion,
                            null,
                            null,
                            stdout,
                            stderr);

            assertToolFailure(exit, stdout, stderr);
        }

        assertExplosiveVersionFailureUsesToolDiagnostic();
    }

    public void testVersionTransportPreservesExistingWriteAndFlushFailureBehavior()
            throws Exception {
        RecordingChannel stderrAfterWrite = new RecordingChannel();
        FailingChannel writeFailure = FailingChannel.failWrite();
        int writeExit =
                coordinateLegacy(
                        new String[] {"version"},
                        "3.4.5",
                        null,
                        null,
                        writeFailure,
                        stderrAfterWrite);
        CliTestSupport.assertEquals(
                2, writeExit, "version write failure exit changed");
        CliTestSupport.assertEquals(
                1, writeFailure.writeCalls(), "version write was retried");
        CliTestSupport.assertEquals(
                0, writeFailure.flushCalls(), "version flushed after write failure");
        assertToolDiagnosticChannel(stderrAfterWrite);

        RecordingChannel stderrAfterFlush = new RecordingChannel();
        FailingChannel flushFailure = FailingChannel.failFlush();
        int flushExit =
                coordinateLegacy(
                        new String[] {"version"},
                        "3.4.6",
                        null,
                        null,
                        flushFailure,
                        stderrAfterFlush);
        CliTestSupport.assertEquals(
                2, flushExit, "version flush failure exit changed");
        CliTestSupport.assertEquals(
                1, flushFailure.writeCalls(), "version stdout write count changed");
        CliTestSupport.assertEquals(
                1, flushFailure.flushCalls(), "version stdout flush was retried");
        CliTestSupport.assertBytes(
                "fixtureguard.version.v1 artifactVersion=3.4.6\n",
                flushFailure.bytes(),
                "version flush failure changed intended bytes");
        assertToolDiagnosticChannel(stderrAfterFlush);
    }

    public void testRelativeCheckParsesResolvesPlansAndTransportsExactValuesOnce() {
        String operand =
                new String(" synthetic/$FG_CONFIG/../fixtureguard.yml ");
        String[] arguments = {"check", "--config", operand};
        String[] originalArguments = arguments.clone();
        int[] absoluteChecks = {0};
        Path parsed = classifiedPath(false, absoluteChecks);
        Path resolved = Path.of("workspace/synthetic/../fixtureguard.yml");
        int[] resolveCalls = {0};
        Path workingDirectory =
                resolvingPath(parsed, resolved, resolveCalls, null);
        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcome.complete(
                        false,
                        text("fixtureguard.text.v1 outcome=failing\n"));
        RecordingChannel stdout = new RecordingChannel();
        RecordingChannel stderr = new RecordingChannel();
        int[] parserCalls = {0};
        int[] plannerCalls = {0};
        int[] transportCalls = {0};

        int exit =
                coordinateForTestLegacy(
                        arguments,
                        null,
                        workingDirectory,
                        FIXED_CLOCK,
                        stdout,
                        stderr,
                        suppliedOperand -> {
                            parserCalls[0]++;
                            CliTestSupport.assertSame(
                                    operand,
                                    suppliedOperand,
                                    "configuration operand identity changed");
                            return parsed;
                        },
                        version -> {
                            throw new AssertionError(
                                    "check rendered artifact version");
                        },
                        (configurationPath, clock, format) -> {
                            plannerCalls[0]++;
                            CliTestSupport.assertSame(
                                    resolved,
                                    configurationPath,
                                    "resolved path identity changed");
                            CliTestSupport.assertSame(
                                    FIXED_CLOCK,
                                    clock,
                                    "check clock identity changed");
                            CliTestSupport.assertSame(
                                    ConfigurationResolvedCheckOutcomePlanner
                                            .ReportFormat.TEXT,
                                    format,
                                    "omitted selector did not select text");
                            return outcome;
                        },
                        (bytes, suppliedStdout, suppliedStderr) -> {
                            throw new AssertionError(
                                    "check used version transport");
                        },
                        (suppliedOutcome, suppliedStdout, suppliedStderr) -> {
                            transportCalls[0]++;
                            CliTestSupport.assertSame(
                                    outcome,
                                    suppliedOutcome,
                                    "planned outcome identity changed");
                            CliTestSupport.assertSame(
                                    stdout,
                                    suppliedStdout,
                                    "check stdout identity changed");
                            CliTestSupport.assertSame(
                                    stderr,
                                    suppliedStderr,
                                    "check stderr identity changed");
                            return 41;
                        });

        CliTestSupport.assertEquals(
                41, exit, "check transport exit was not returned");
        CliTestSupport.assertEquals(
                1, parserCalls[0], "configuration operand parse count changed");
        CliTestSupport.assertEquals(
                1, absoluteChecks[0], "relative path classification count changed");
        CliTestSupport.assertEquals(
                1, resolveCalls[0], "relative path resolve count changed");
        CliTestSupport.assertEquals(
                1, plannerCalls[0], "check planner call count changed");
        CliTestSupport.assertEquals(
                1, transportCalls[0], "check transport call count changed");
        CliTestSupport.assertTrue(
                Arrays.equals(originalArguments, arguments),
                "check arguments were mutated");
    }

    public void testAbsoluteCheckPassesParsedPathUnchangedWithoutResolution() {
        String operand = "/synthetic/../fixtureguard.yml";
        int[] absoluteChecks = {0};
        Path parsed = classifiedPath(true, absoluteChecks);
        Path workingDirectory = explosivePath();
        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcome.failure(
                        DiagnosticV1.unexpectedToolFailure());
        int[] parserCalls = {0};
        int[] plannerCalls = {0};
        int[] transportCalls = {0};

        int exit =
                coordinateForTestLegacy(
                        new String[] {"check", "--config", operand},
                        null,
                        workingDirectory,
                        FIXED_CLOCK,
                        new RecordingChannel(),
                        new RecordingChannel(),
                        suppliedOperand -> {
                            parserCalls[0]++;
                            CliTestSupport.assertSame(
                                    operand,
                                    suppliedOperand,
                                    "absolute operand identity changed");
                            return parsed;
                        },
                        version -> {
                            throw new AssertionError(
                                    "absolute check rendered artifact version");
                        },
                        (configurationPath, clock, format) -> {
                            plannerCalls[0]++;
                            CliTestSupport.assertSame(
                                    parsed,
                                    configurationPath,
                                    "absolute path was rewritten");
                            CliTestSupport.assertSame(
                                    FIXED_CLOCK,
                                    clock,
                                    "absolute check clock identity changed");
                            CliTestSupport.assertSame(
                                    ConfigurationResolvedCheckOutcomePlanner
                                            .ReportFormat.TEXT,
                                    format,
                                    "omitted selector did not select text");
                            return outcome;
                        },
                        (bytes, stdout, stderr) -> {
                            throw new AssertionError(
                                    "absolute check used version transport");
                        },
                        (suppliedOutcome, stdout, stderr) -> {
                            transportCalls[0]++;
                            CliTestSupport.assertSame(
                                    outcome,
                                    suppliedOutcome,
                                    "absolute check outcome identity changed");
                            return 2;
                        });

        CliTestSupport.assertEquals(2, exit, "absolute check exit changed");
        CliTestSupport.assertEquals(
                1, parserCalls[0], "absolute operand parse count changed");
        CliTestSupport.assertEquals(
                1, absoluteChecks[0], "absolute path classification count changed");
        CliTestSupport.assertEquals(
                1, plannerCalls[0], "absolute check planner count changed");
        CliTestSupport.assertEquals(
                1, transportCalls[0], "absolute check transport count changed");
    }

    public void testEveryValidFormatFormForwardsExactSelectionOnce() {
        String operand = new String("/synthetic/fixtureguard.yml");
        String[][] arguments = {
            {"check", "--config", operand},
            {"check", "--config", operand, "--format", "text"},
            {"check", "--config", operand, "--format", "json"},
            {"check", "--config", operand, "--format", "sarif"}
        };
        ConfigurationResolvedCheckOutcomePlanner.ReportFormat[] formats = {
            ConfigurationResolvedCheckOutcomePlanner.ReportFormat.TEXT,
            ConfigurationResolvedCheckOutcomePlanner.ReportFormat.TEXT,
            ConfigurationResolvedCheckOutcomePlanner.ReportFormat.JSON,
            ConfigurationResolvedCheckOutcomePlanner.ReportFormat.SARIF
        };

        for (int index = 0; index < arguments.length; index++) {
            String[] suppliedArguments = arguments[index];
            String[] originalArguments = suppliedArguments.clone();
            ConfigurationResolvedCheckOutcomePlanner.ReportFormat expectedFormat =
                    formats[index];
            Path workingDirectory = Path.of("synthetic/work");
            Path parsedPath = Path.of("/synthetic/fixtureguard.yml");
            Clock clock = FIXED_CLOCK;
            ConfigurationResolvedCheckOutcome outcome =
                    ConfigurationResolvedCheckOutcome.complete(
                            true, text("synthetic-complete-report\n"));
            RecordingChannel stdout = new RecordingChannel();
            RecordingChannel stderr = new RecordingChannel();
            int[] workingDirectoryCalls = {0};
            int[] clockCalls = {0};
            int[] parserCalls = {0};
            int[] plannerCalls = {0};
            int[] transportCalls = {0};

            int exit =
                    CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                            suppliedArguments,
                            () -> {
                                throw new AssertionError(
                                        "check acquired artifact version");
                            },
                            () -> {
                                workingDirectoryCalls[0]++;
                                return workingDirectory;
                            },
                            () -> {
                                clockCalls[0]++;
                                return clock;
                            },
                            stdout,
                            stderr,
                            suppliedOperand -> {
                                parserCalls[0]++;
                                CliTestSupport.assertSame(
                                        operand,
                                        suppliedOperand,
                                        "format form rewrote configuration operand");
                                return parsedPath;
                            },
                            version -> {
                                throw new AssertionError(
                                        "check rendered artifact version");
                            },
                            (configurationPath, suppliedClock, suppliedFormat) -> {
                                plannerCalls[0]++;
                                CliTestSupport.assertSame(
                                        parsedPath,
                                        configurationPath,
                                        "format form rewrote absolute path");
                                CliTestSupport.assertSame(
                                        clock,
                                        suppliedClock,
                                        "format form replaced clock");
                                CliTestSupport.assertSame(
                                        expectedFormat,
                                        suppliedFormat,
                                        "format form selected wrong renderer");
                                return outcome;
                            },
                            (bytes, suppliedStdout, suppliedStderr) -> {
                                throw new AssertionError(
                                        "check used version transport");
                            },
                            (suppliedOutcome, suppliedStdout, suppliedStderr) -> {
                                transportCalls[0]++;
                                CliTestSupport.assertSame(
                                        outcome,
                                        suppliedOutcome,
                                        "format form replaced planned outcome");
                                CliTestSupport.assertSame(
                                        stdout,
                                        suppliedStdout,
                                        "format form replaced stdout");
                                CliTestSupport.assertSame(
                                        stderr,
                                        suppliedStderr,
                                        "format form replaced stderr");
                                return 53;
                            });

            CliTestSupport.assertEquals(53, exit, "format transport exit changed");
            CliTestSupport.assertEquals(
                    1,
                    workingDirectoryCalls[0],
                    "format working-directory acquisition count changed");
            CliTestSupport.assertEquals(
                    1, clockCalls[0], "format clock acquisition count changed");
            CliTestSupport.assertEquals(
                    1, parserCalls[0], "format path parse count changed");
            CliTestSupport.assertEquals(
                    1, plannerCalls[0], "format planner count changed");
            CliTestSupport.assertEquals(
                    1, transportCalls[0], "format transport count changed");
            CliTestSupport.assertTrue(
                    Arrays.equals(originalArguments, suppliedArguments),
                    "format arguments were mutated");
        }
    }

    public void testNonemptyOptionLikeConfigurationOperandsRemainOperands() {
        for (String operand : new String[] {" ", "--format", "--json"}) {
            int[] parserCalls = {0};
            int exit =
                    CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                            new String[] {"check", "--config", operand},
                            () -> {
                                throw new AssertionError(
                                        "check acquired artifact version");
                            },
                            () -> Path.of("synthetic/work"),
                            () -> FIXED_CLOCK,
                            new RecordingChannel(),
                            new RecordingChannel(),
                            suppliedOperand -> {
                                parserCalls[0]++;
                                CliTestSupport.assertSame(
                                        operand,
                                        suppliedOperand,
                                        "option-like operand identity changed");
                                return Path.of("/synthetic/config.yml");
                            },
                            version -> {
                                throw new AssertionError(
                                        "check rendered artifact version");
                            },
                            (path, clock, format) -> {
                                CliTestSupport.assertSame(
                                        ConfigurationResolvedCheckOutcomePlanner
                                                .ReportFormat.TEXT,
                                        format,
                                        "option-like operand changed format");
                                return ConfigurationResolvedCheckOutcome.complete(
                                        true, text("synthetic-complete-report\n"));
                            },
                            (bytes, stdout, stderr) -> {
                                throw new AssertionError(
                                        "check used version transport");
                            },
                            (outcome, stdout, stderr) -> 61);

            CliTestSupport.assertEquals(
                    61, exit, "option-like operand was treated as malformed");
            CliTestSupport.assertEquals(
                    1, parserCalls[0], "option-like operand parse count changed");
        }
    }

    public void testCleanFailingAndPlannedFailureChecksUseExactExistingTransport()
            throws Exception {
        assertCheckOutcomeTransport(
                ConfigurationResolvedCheckOutcome.complete(
                        true,
                        text("fixtureguard.text.v1 outcome=clean\n")),
                0,
                "fixtureguard.text.v1 outcome=clean\n",
                "");
        assertCheckOutcomeTransport(
                ConfigurationResolvedCheckOutcome.complete(
                        false,
                        text("fixtureguard.text.v1 outcome=failing\n")),
                1,
                "fixtureguard.text.v1 outcome=failing\n",
                "");
        assertCheckOutcomeTransport(
                ConfigurationResolvedCheckOutcome.failure(
                        DiagnosticV1.unexpectedToolFailure()),
                2,
                "",
                "fixtureguard.diagnostic.v1 category=tool-failure\n");
    }

    public void testEveryMalformedShapeUsesOneExactDiagnosticAndNoSuccessOperation()
            throws Exception {
        String[][] malformed = malformedArguments();
        CliTestSupport.assertEquals(
                76, malformed.length, "malformed matrix cardinality changed");
        for (String[] arguments : malformed) {
            String[] originalArguments =
                    arguments == null ? null : arguments.clone();
            RecordingChannel stdout = new RecordingChannel();
            RecordingChannel stderr = new RecordingChannel();

            int exit =
                    coordinateLegacy(
                            arguments,
                            null,
                            null,
                            null,
                            stdout,
                            stderr);

            CliTestSupport.assertEquals(
                    2, exit, "malformed invocation exit changed");
            assertUntouchedChannel(stdout, "malformed stdout");
            CliTestSupport.assertBytes(
                    "fixtureguard.diagnostic.v1 category=malformed-usage\n",
                    stderr.bytes(),
                    "malformed diagnostic bytes changed");
            assertSuccessfulChannel(stderr, "malformed stderr");
            if (arguments != null) {
                CliTestSupport.assertTrue(
                        Arrays.equals(originalArguments, arguments),
                        "malformed arguments were mutated");
            }
        }
    }

    public void testMalformedClassificationPrecedesEverySuccessCollaborator() {
        for (String[] arguments : malformedArguments()) {
            int[] diagnosticTransportCalls = {0};
            int exit =
                    CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                            arguments,
                            () -> {
                                throw new AssertionError(
                                        "malformed invocation acquired artifact version");
                            },
                            () -> {
                                throw new AssertionError(
                                        "malformed invocation acquired working directory");
                            },
                            () -> {
                                throw new AssertionError(
                                        "malformed invocation acquired clock");
                            },
                            new RecordingChannel(),
                            new RecordingChannel(),
                            operand -> {
                                throw new AssertionError(
                                        "malformed invocation parsed a path");
                            },
                            artifactVersion -> {
                                throw new AssertionError(
                                        "malformed invocation rendered a version");
                            },
                            (path, clock, format) -> {
                                throw new AssertionError(
                                        "malformed invocation planned a check");
                            },
                            (bytes, stdout, stderr) -> {
                                throw new AssertionError(
                                        "malformed invocation used version transport");
                            },
                            (outcome, stdout, stderr) -> {
                                diagnosticTransportCalls[0]++;
                                assertFailureOutcome(
                                        outcome,
                                        "fixtureguard.diagnostic.v1 category="
                                                + "malformed-usage\n");
                                return 2;
                            });

            CliTestSupport.assertEquals(
                    2, exit, "malformed seam exit changed");
            CliTestSupport.assertEquals(
                    1,
                    diagnosticTransportCalls[0],
                    "malformed diagnostic transport count changed");
        }
    }

    public void testNullWorkingDirectoryInvalidPathAndNullClockFailClosed()
            throws Exception {
        int[] parserCalls = {0};
        RecordingChannel nullDirectoryStdout = new RecordingChannel();
        RecordingChannel nullDirectoryStderr = new RecordingChannel();
        int nullDirectoryExit =
                coordinateForTestLegacy(
                        new String[] {
                            "check", "--config", "synthetic/fixtureguard.yml"
                        },
                        null,
                        null,
                        FIXED_CLOCK,
                        nullDirectoryStdout,
                        nullDirectoryStderr,
                        operand -> {
                            parserCalls[0]++;
                            return Path.of(operand);
                        },
                        version -> {
                            throw new AssertionError(
                                    "check rendered artifact version");
                        },
                        (path, clock, format) -> {
                            throw new AssertionError(
                                    "null working directory reached planning");
                        },
                        (bytes, stdout, stderr) -> {
                            throw new AssertionError(
                                    "check used version transport");
                        },
                        RuntimeOutputTransport::transportCheck);
        CliTestSupport.assertEquals(
                0,
                parserCalls[0],
                "null working directory did not fail before path parsing");
        assertToolFailure(
                nullDirectoryExit,
                nullDirectoryStdout,
                nullDirectoryStderr);

        String invalidOperand =
                "synthetic" + Character.toString(0) + "fixtureguard.yml";
        RecordingChannel invalidPathStdout = new RecordingChannel();
        RecordingChannel invalidPathStderr = new RecordingChannel();
        int invalidPathExit =
                coordinateLegacy(
                        new String[] {"check", "--config", invalidOperand},
                        null,
                        Path.of("synthetic-workspace"),
                        FIXED_CLOCK,
                        invalidPathStdout,
                        invalidPathStderr);
        assertToolFailure(
                invalidPathExit, invalidPathStdout, invalidPathStderr);

        RecordingChannel nullClockStdout = new RecordingChannel();
        RecordingChannel nullClockStderr = new RecordingChannel();
        int nullClockExit =
                coordinateLegacy(
                        new String[] {
                            "check", "--config", "/synthetic/fixtureguard.yml"
                        },
                        null,
                        Path.of("synthetic-workspace"),
                        null,
                        nullClockStdout,
                        nullClockStderr);
        assertToolFailure(nullClockExit, nullClockStdout, nullClockStderr);
    }

    public void testParseResolutionAndPlanningRuntimeFailuresUseOneToolDiagnostic() {
        assertCheckStageFailure(
                Path.of("synthetic-workspace"),
                operand -> {
                    throw new ExplosiveRuntimeException();
                },
                (path, clock, format) -> {
                    throw new AssertionError(
                            "planning ran after parse failure");
                });

        Path parsedRelative = Path.of("synthetic/fixtureguard.yml");
        Path failingDirectory =
                resolvingPath(
                        parsedRelative,
                        null,
                        new int[] {0},
                        new ExplosiveRuntimeException());
        assertCheckStageFailure(
                failingDirectory,
                operand -> parsedRelative,
                (path, clock, format) -> {
                    throw new AssertionError(
                            "planning ran after resolution failure");
                });

        assertCheckStageFailure(
                explosivePath(),
                operand -> Path.of("/synthetic/fixtureguard.yml"),
                (path, clock, format) -> {
                    throw new ExplosiveRuntimeException();
                });
    }

    public void testOrdinaryFailuresAreNotInspectedRetainedRetriedOrEchoed() {
        ExplosiveRuntimeException versionFailure =
                new ExplosiveRuntimeException();
        int[] versionRendererCalls = {0};
        int[] versionTransportCalls = {0};
        CapturingCheckTransport versionDiagnostic =
                new CapturingCheckTransport();
        int versionExit =
                coordinateForTestLegacy(
                        new String[] {"version"},
                        "8.9.10",
                        null,
                        null,
                        new RecordingChannel(),
                        new RecordingChannel(),
                        operand -> {
                            throw new AssertionError(
                                    "version parsed a path");
                        },
                        artifactVersion -> {
                            versionRendererCalls[0]++;
                            throw versionFailure;
                        },
                        (path, clock, format) -> {
                            throw new AssertionError(
                                    "version planned a check");
                        },
                        (bytes, stdout, stderr) -> {
                            versionTransportCalls[0]++;
                            return 0;
                        },
                        versionDiagnostic);
        CliTestSupport.assertEquals(
                2, versionExit, "unexpected version failure exit changed");
        CliTestSupport.assertEquals(
                1,
                versionRendererCalls[0],
                "failing version renderer was retried");
        CliTestSupport.assertEquals(
                0,
                versionTransportCalls[0],
                "version success transport ran after rendering failure");
        versionDiagnostic.assertToolFailureOnce();

        ExplosiveRuntimeException plannerFailure =
                new ExplosiveRuntimeException();
        int[] plannerCalls = {0};
        CapturingCheckTransport checkDiagnostic =
                new CapturingCheckTransport();
        int checkExit =
                coordinateForTestLegacy(
                        new String[] {
                            "check", "--config", "/synthetic/fixtureguard.yml"
                        },
                        null,
                        Path.of("synthetic-workspace"),
                        FIXED_CLOCK,
                        new RecordingChannel(),
                        new RecordingChannel(),
                        Path::of,
                        version -> {
                            throw new AssertionError(
                                    "check rendered artifact version");
                        },
                        (path, clock, format) -> {
                            plannerCalls[0]++;
                            throw plannerFailure;
                        },
                        (bytes, stdout, stderr) -> {
                            throw new AssertionError(
                                    "check used version transport");
                        },
                        checkDiagnostic);
        CliTestSupport.assertEquals(
                2, checkExit, "unexpected check failure exit changed");
        CliTestSupport.assertEquals(
                1, plannerCalls[0], "failing planner was retried");
        checkDiagnostic.assertToolFailureOnce();

        CliTestSupport.assertEquals(
                0,
                CallerSuppliedInvocationCoordinator.class
                        .getDeclaredFields()
                        .length,
                "coordinator retained invocation or failure state");
    }

    public void testFatalErrorsFromEveryCoordinatorStageAreNotConverted() {
        CliTestSupport.assertThrows(
                AssertionError.class,
                () -> coordinateForTestLegacy(
                        new String[] {"version"},
                        "1.0.0",
                        null,
                        null,
                        new RecordingChannel(),
                        new RecordingChannel(),
                        operand -> {
                            throw new AssertionError(
                                    "version parsed a path");
                        },
                        artifactVersion -> {
                            throw new AssertionError(
                                    "synthetic fatal renderer error");
                        },
                        (path, clock, format) -> {
                            throw new AssertionError(
                                    "version planned a check");
                        },
                        (bytes, stdout, stderr) -> 0,
                        (outcome, stdout, stderr) -> 2),
                "fatal version renderer error was converted");

        CliTestSupport.assertThrows(
                AssertionError.class,
                () -> coordinateForTestLegacy(
                        new String[] {
                            "check", "--config", "synthetic/fixtureguard.yml"
                        },
                        null,
                        Path.of("synthetic-workspace"),
                        FIXED_CLOCK,
                        new RecordingChannel(),
                        new RecordingChannel(),
                        operand -> {
                            throw new AssertionError(
                                    "synthetic fatal parser error");
                        },
                        version -> null,
                        (path, clock, format) -> null,
                        (bytes, stdout, stderr) -> 0,
                        (outcome, stdout, stderr) -> 2),
                "fatal path parser error was converted");

        CliTestSupport.assertThrows(
                AssertionError.class,
                () -> coordinateForTestLegacy(
                        new String[] {
                            "check", "--config", "/synthetic/fixtureguard.yml"
                        },
                        null,
                        Path.of("synthetic-workspace"),
                        FIXED_CLOCK,
                        new RecordingChannel(),
                        new RecordingChannel(),
                        Path::of,
                        version -> null,
                        (path, clock, format) -> {
                            throw new AssertionError(
                                    "synthetic fatal planner error");
                        },
                        (bytes, stdout, stderr) -> 0,
                        (outcome, stdout, stderr) -> 2),
                "fatal check planner error was converted");

        CliTestSupport.assertThrows(
                AssertionError.class,
                () -> coordinateForTestLegacy(
                        new String[] {"version"},
                        "1.0.0",
                        null,
                        null,
                        new RecordingChannel(),
                        new RecordingChannel(),
                        operand -> Path.of(operand),
                        VersionOutputV1Renderer::render,
                        (path, clock, format) -> null,
                        (bytes, stdout, stderr) -> {
                            throw new AssertionError(
                                    "synthetic fatal transport error");
                        },
                        (outcome, stdout, stderr) -> 2),
                "fatal version transport error was converted");
    }

    private static void assertExplosiveVersionFailureUsesToolDiagnostic() {
        CapturingCheckTransport diagnosticTransport =
                new CapturingCheckTransport();
        int[] rendererCalls = {0};
        int[] versionTransportCalls = {0};

        int exit =
                coordinateForTestLegacy(
                        new String[] {"version"},
                        "5.6.7",
                        null,
                        null,
                        new RecordingChannel(),
                        new RecordingChannel(),
                        operand -> {
                            throw new AssertionError(
                                    "version parsed a path");
                        },
                        artifactVersion -> {
                            rendererCalls[0]++;
                            throw new ExplosiveRuntimeException();
                        },
                        (path, clock, format) -> {
                            throw new AssertionError(
                                    "version planned a check");
                        },
                        (bytes, stdout, stderr) -> {
                            versionTransportCalls[0]++;
                            return 0;
                        },
                        diagnosticTransport);

        CliTestSupport.assertEquals(
                2, exit, "unexpected version failure exit changed");
        CliTestSupport.assertEquals(
                1, rendererCalls[0], "failing version renderer was retried");
        CliTestSupport.assertEquals(
                0,
                versionTransportCalls[0],
                "version success transport ran after failure");
        diagnosticTransport.assertToolFailureOnce();
    }

    private static void assertCheckOutcomeTransport(
            ConfigurationResolvedCheckOutcome outcome,
            int expectedExit,
            String expectedStdout,
            String expectedStderr) {
        Path parsed = Path.of("/synthetic/fixtureguard.yml");
        RecordingChannel stdout = new RecordingChannel();
        RecordingChannel stderr = new RecordingChannel();
        int[] parserCalls = {0};
        int[] plannerCalls = {0};

        int exit =
                coordinateForTestLegacy(
                        new String[] {
                            "check", "--config", "/synthetic/fixtureguard.yml"
                        },
                        null,
                        explosivePath(),
                        FIXED_CLOCK,
                        stdout,
                        stderr,
                        operand -> {
                            parserCalls[0]++;
                            return parsed;
                        },
                        version -> {
                            throw new AssertionError(
                                    "check rendered artifact version");
                        },
                        (configurationPath, clock, format) -> {
                            plannerCalls[0]++;
                            CliTestSupport.assertSame(
                                    parsed,
                                    configurationPath,
                                    "planned path identity changed");
                            CliTestSupport.assertSame(
                                    FIXED_CLOCK,
                                    clock,
                                    "planned clock identity changed");
                            return outcome;
                        },
                        (bytes, suppliedStdout, suppliedStderr) -> {
                            throw new AssertionError(
                                    "check used version transport");
                        },
                        RuntimeOutputTransport::transportCheck);

        CliTestSupport.assertEquals(
                expectedExit, exit, "planned check exit changed");
        CliTestSupport.assertBytes(
                expectedStdout, stdout.bytes(), "planned check stdout changed");
        CliTestSupport.assertBytes(
                expectedStderr, stderr.bytes(), "planned check stderr changed");
        CliTestSupport.assertEquals(
                1, parserCalls[0], "planned check parse count changed");
        CliTestSupport.assertEquals(
                1, plannerCalls[0], "planned check planner count changed");
        if (expectedExit == 2) {
            assertUntouchedChannel(stdout, "planned failure stdout");
            assertSuccessfulChannel(stderr, "planned failure stderr");
        } else {
            assertSuccessfulChannel(stdout, "planned success stdout");
            assertUntouchedChannel(stderr, "planned success stderr");
        }
    }

    private static void assertCheckStageFailure(
            Path workingDirectory,
            CallerSuppliedInvocationCoordinator.PathParser parser,
            CallerSuppliedInvocationCoordinator.CheckPlanner planner) {
        RecordingChannel stdout = new RecordingChannel();
        RecordingChannel stderr = new RecordingChannel();
        int exit =
                coordinateForTestLegacy(
                        new String[] {
                            "check", "--config", "synthetic/fixtureguard.yml"
                        },
                        null,
                        workingDirectory,
                        FIXED_CLOCK,
                        stdout,
                        stderr,
                        parser,
                        version -> {
                            throw new AssertionError(
                                    "check rendered artifact version");
                        },
                        planner,
                        (bytes, suppliedStdout, suppliedStderr) -> {
                            throw new AssertionError(
                                    "check used version transport");
                        },
                        RuntimeOutputTransport::transportCheck);

        assertToolFailure(exit, stdout, stderr);
    }

    private static int coordinateLegacy(
            String[] arguments,
            String artifactVersion,
            Path workingDirectory,
            Clock clock,
            RuntimeOutputTransport.ByteChannel stdout,
            RuntimeOutputTransport.ByteChannel stderr) {
        return coordinateForTestLegacy(
                arguments,
                artifactVersion,
                workingDirectory,
                clock,
                stdout,
                stderr,
                Path::of,
                VersionOutputV1Renderer::render,
                ConfigurationResolvedCheckOutcomePlanner::plan,
                RuntimeOutputTransport::transportVersion,
                RuntimeOutputTransport::transportCheck);
    }

    private static int coordinateForTestLegacy(
            String[] arguments,
            String artifactVersion,
            Path workingDirectory,
            Clock clock,
            RuntimeOutputTransport.ByteChannel stdout,
            RuntimeOutputTransport.ByteChannel stderr,
            CallerSuppliedInvocationCoordinator.PathParser pathParser,
            CallerSuppliedInvocationCoordinator.VersionRenderer versionRenderer,
            CallerSuppliedInvocationCoordinator.CheckPlanner checkPlanner,
            CallerSuppliedInvocationCoordinator.VersionTransport versionTransport,
            CallerSuppliedInvocationCoordinator.CheckTransport checkTransport) {
        return CallerSuppliedInvocationCoordinator.coordinateWithSourcesForTest(
                arguments,
                () -> artifactVersion,
                () -> workingDirectory,
                () -> clock,
                stdout,
                stderr,
                pathParser,
                versionRenderer,
                checkPlanner,
                versionTransport,
                checkTransport);
    }

    private static void assertToolFailure(
            int exit, RecordingChannel stdout, RecordingChannel stderr) {
        CliTestSupport.assertEquals(2, exit, "tool failure exit changed");
        assertUntouchedChannel(stdout, "tool failure stdout");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=tool-failure\n",
                stderr.bytes(),
                "tool failure diagnostic changed");
        assertSuccessfulChannel(stderr, "tool failure stderr");
    }

    private static void assertFailureOutcome(
            ConfigurationResolvedCheckOutcome outcome,
            String expectedDiagnostic) {
        CliTestSupport.assertEquals(
                2, outcome.exitCode(), "diagnostic outcome exit changed");
        CliTestSupport.assertEquals(
                0,
                outcome.stdout().length,
                "diagnostic outcome contained stdout");
        CliTestSupport.assertBytes(
                expectedDiagnostic,
                outcome.stderr(),
                "diagnostic outcome bytes changed");
    }

    private static void assertSuccessfulChannel(
            RecordingChannel channel, String label) {
        CliTestSupport.assertEquals(
                1, channel.writeCalls(), label + " write count changed");
        CliTestSupport.assertEquals(
                1, channel.flushCalls(), label + " flush count changed");
        CliTestSupport.assertEquals(
                "write,flush", channel.trace(), label + " order changed");
    }

    private static void assertUntouchedChannel(
            RecordingChannel channel, String label) {
        CliTestSupport.assertEquals(
                0, channel.writeCalls(), label + " write count changed");
        CliTestSupport.assertEquals(
                0, channel.flushCalls(), label + " flush count changed");
        CliTestSupport.assertEquals(
                "", channel.trace(), label + " trace changed");
        CliTestSupport.assertEquals(
                0, channel.bytes().length, label + " bytes changed");
    }

    private static void assertToolDiagnosticChannel(
            RecordingChannel stderr) {
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=tool-failure\n",
                stderr.bytes(),
                "transport failure diagnostic changed");
        assertSuccessfulChannel(stderr, "transport failure stderr");
    }

    private static String[][] malformedArguments() {
        return new String[][] {
            null,
            {},
            {null},
            {"version", null},
            {"version", "extra"},
            {"Version"},
            {"VERSION"},
            {" version"},
            {"version "},
            {"v"},
            {"--version"},
            {"check --config synthetic.yml"},
            {"check"},
            {"check", "--config"},
            {"check", "--config", ""},
            {"check", "--config", null},
            {"check", "--config", "synthetic.yml", "extra"},
            {"check", "config", "synthetic.yml"},
            {"check", "--CONFIG", "synthetic.yml"},
            {"Check", "--config", "synthetic.yml"},
            {"CHECK", "--config", "synthetic.yml"},
            {" check", "--config", "synthetic.yml"},
            {"check ", "--config", "synthetic.yml"},
            {"check", " --config", "synthetic.yml"},
            {"check", "--config ", "synthetic.yml"},
            {"check", "--config=synthetic.yml"},
            {"check", "synthetic.yml", "--config"},
            {"--config", "synthetic.yml", "check"},
            {"check", "--config", "one.yml", "--config", "two.yml"},
            {null, "--config", "synthetic.yml"},
            {"check", null, "synthetic.yml"},
            {null, "--config", "synthetic.yml", "--format", "text"},
            {"", "--config", "synthetic.yml", "--format", "text"},
            {"check", null, "synthetic.yml", "--format", "text"},
            {"check", "", "synthetic.yml", "--format", "text"},
            {"check", "--config", null, "--format", "text"},
            {"check", "--config", "", "--format", "text"},
            {"check", "--config", "synthetic.yml", null, "text"},
            {"check", "--config", "synthetic.yml", "", "text"},
            {"check", "--config", "synthetic.yml", "--format", null},
            {"check", "--config", "synthetic.yml", "--format", ""},
            {"check", "--config", "synthetic.yml", "--format"},
            {"check", "--config", "synthetic.yml", "--format", "yaml"},
            {"check", "--config", "synthetic.yml", "--format", "TEXT"},
            {"check", "--config", "synthetic.yml", "--format", "JSON"},
            {"check", "--config", "synthetic.yml", "--format", "Sarif"},
            {"check", "--config", "synthetic.yml", "--format", " text"},
            {"check", "--config", "synthetic.yml", "--format", "text "},
            {"check", "--config", "synthetic.yml", "--format", " json "},
            {"check", "--config", "synthetic.yml", "--Format", "text"},
            {"check", "--config", "synthetic.yml", "--FORMAT", "text"},
            {"check", "--config", "synthetic.yml", "format", "text"},
            {"check", "--config", "synthetic.yml", " --format", "text"},
            {"check", "--config", "synthetic.yml", "--format ", "text"},
            {"check", "--config", "synthetic.yml", "--format=text"},
            {"check", "--config", "synthetic.yml", "--format=json"},
            {"check", "--config", "synthetic.yml", "--format=sarif"},
            {"check", "--config", "synthetic.yml", "-f", "text"},
            {"check", "--config", "synthetic.yml", "--output-format", "text"},
            {"check", "--config", "synthetic.yml", "--text"},
            {"check", "--config", "synthetic.yml", "--json"},
            {"check", "--config", "synthetic.yml", "--sarif"},
            {"check", "--format", "text", "--config", "synthetic.yml"},
            {"check", "--format", "json", "--config", "synthetic.yml"},
            {"check", "--format", "sarif", "--config", "synthetic.yml"},
            {"check", "--config", "synthetic.yml", "--format", "text", "--format", "text"},
            {"check", "--config", "synthetic.yml", "--format", "text", "--format", "json"},
            {"check", "--config", "synthetic.yml", "--format", "text", "extra"},
            {"check", "--config", "synthetic.yml", "--format", "json", "extra"},
            {"check", "--config", "synthetic.yml", "--format", "sarif", "extra"},
            {"version", "--format"},
            {"version", "--format", "text"},
            {"version", "--format", "json"},
            {"version", "--format", "sarif"},
            {"version", "--format=text"},
            {"version", "--json"}
        };
    }

    private static Path resolvingPath(
            Path expectedOperand,
            Path resolved,
            int[] resolveCalls,
            RuntimeException failure) {
        return (Path) Proxy.newProxyInstance(
                CallerSuppliedInvocationCoordinatorTest.class.getClassLoader(),
                new Class<?>[] {Path.class},
                (proxy, method, arguments) -> {
                    if ("resolve".equals(method.getName())
                            && method.getParameterCount() == 1
                            && method.getParameterTypes()[0] == Path.class) {
                        resolveCalls[0]++;
                        CliTestSupport.assertSame(
                                expectedOperand,
                                arguments[0],
                                "working directory received a rewritten operand");
                        if (failure != null) {
                            throw failure;
                        }
                        return resolved;
                    }
                    throw new AssertionError(
                            "working directory received an unexpected operation");
                });
    }

    private static Path classifiedPath(
            boolean absolute, int[] absoluteChecks) {
        return (Path) Proxy.newProxyInstance(
                CallerSuppliedInvocationCoordinatorTest.class.getClassLoader(),
                new Class<?>[] {Path.class},
                (proxy, method, arguments) -> {
                    if ("isAbsolute".equals(method.getName())
                            && method.getParameterCount() == 0) {
                        absoluteChecks[0]++;
                        return absolute;
                    }
                    throw new AssertionError(
                            "parsed configuration path received an unexpected operation");
                });
    }

    private static Path explosivePath() {
        return (Path) Proxy.newProxyInstance(
                CallerSuppliedInvocationCoordinatorTest.class.getClassLoader(),
                new Class<?>[] {Path.class},
                (proxy, method, arguments) -> {
                    throw new AssertionError(
                            "absolute path touched the working directory");
                });
    }

    private static Clock explosiveClock() {
        return new Clock() {
            @Override
            public ZoneId getZone() {
                throw new AssertionError("version touched the supplied clock");
            }

            @Override
            public Clock withZone(ZoneId zone) {
                throw new AssertionError("version touched the supplied clock");
            }

            @Override
            public Instant instant() {
                throw new AssertionError("version touched the supplied clock");
            }
        };
    }

    private static byte[] text(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static final class RecordingChannel
            implements RuntimeOutputTransport.ByteChannel {
        private final ByteArrayOutputStream output =
                new ByteArrayOutputStream();
        private final StringBuilder trace = new StringBuilder();
        private int writeCalls;
        private int flushCalls;

        @Override
        public void write(byte[] bytes) {
            writeCalls++;
            appendTrace("write");
            output.writeBytes(bytes);
        }

        @Override
        public void flush() {
            flushCalls++;
            appendTrace("flush");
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

        String trace() {
            return trace.toString();
        }

        private void appendTrace(String event) {
            if (!trace.isEmpty()) {
                trace.append(',');
            }
            trace.append(event);
        }
    }

    private static final class FailingChannel
            implements RuntimeOutputTransport.ByteChannel {
        private final ByteArrayOutputStream output =
                new ByteArrayOutputStream();
        private final boolean failWrite;
        private final boolean failFlush;
        private int writeCalls;
        private int flushCalls;

        private FailingChannel(boolean failWrite, boolean failFlush) {
            this.failWrite = failWrite;
            this.failFlush = failFlush;
        }

        static FailingChannel failWrite() {
            return new FailingChannel(true, false);
        }

        static FailingChannel failFlush() {
            return new FailingChannel(false, true);
        }

        @Override
        public void write(byte[] bytes) throws IOException {
            writeCalls++;
            if (failWrite) {
                throw new IOException("synthetic channel failure");
            }
            output.writeBytes(bytes);
        }

        @Override
        public void flush() throws IOException {
            flushCalls++;
            if (failFlush) {
                throw new IOException("synthetic channel failure");
            }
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

    private static final class CapturingCheckTransport
            implements CallerSuppliedInvocationCoordinator.CheckTransport {
        private int calls;
        private ConfigurationResolvedCheckOutcome outcome;

        @Override
        public int transport(
                ConfigurationResolvedCheckOutcome suppliedOutcome,
                RuntimeOutputTransport.ByteChannel stdout,
                RuntimeOutputTransport.ByteChannel stderr) {
            calls++;
            outcome = suppliedOutcome;
            return 2;
        }

        void assertToolFailureOnce() {
            CliTestSupport.assertEquals(
                    1, calls, "tool diagnostic transport count changed");
            assertFailureOutcome(
                    outcome,
                    "fixtureguard.diagnostic.v1 category=tool-failure\n");
        }
    }

    private static final class ExplosiveRuntimeException
            extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private ExplosiveRuntimeException() {
            super(null, null, false, false);
        }

        @Override
        public String getMessage() {
            throw new AssertionError("failure message was inspected");
        }

        @Override
        public String getLocalizedMessage() {
            throw new AssertionError("localized failure message was inspected");
        }

        @Override
        public synchronized Throwable getCause() {
            throw new AssertionError("failure cause was inspected");
        }

        @Override
        public String toString() {
            throw new AssertionError("failure string was inspected");
        }

        @Override
        public void printStackTrace() {
            throw new AssertionError("failure stack was inspected");
        }
    }
}
