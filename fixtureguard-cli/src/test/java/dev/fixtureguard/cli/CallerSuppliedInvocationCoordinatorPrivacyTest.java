package dev.fixtureguard.cli;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.TimeZone;

public final class CallerSuppliedInvocationCoordinatorPrivacyTest {
    public void testCoordinatorAndSeamsRemainPackagePrivateFieldFreeAndStatic()
            throws Exception {
        Class<CallerSuppliedInvocationCoordinator> type =
                CallerSuppliedInvocationCoordinator.class;
        CliTestSupport.assertFalse(
                Modifier.isPublic(type.getModifiers()),
                "coordinator must remain package-private");
        CliTestSupport.assertTrue(
                Modifier.isFinal(type.getModifiers()),
                "coordinator must remain final");
        CliTestSupport.assertEquals(
                0, type.getDeclaredFields().length, "coordinator retained state");
        CliTestSupport.assertEquals(
                1,
                type.getDeclaredConstructors().length,
                "coordinator constructor inventory changed");
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            CliTestSupport.assertTrue(
                    Modifier.isPrivate(constructor.getModifiers()),
                    "coordinator constructor must remain private");
        }
        CliTestSupport.assertEquals(
                9,
                type.getDeclaredMethods().length,
                "coordinator method inventory changed");
        for (Method method : type.getDeclaredMethods()) {
            CliTestSupport.assertFalse(
                    Modifier.isPublic(method.getModifiers()),
                    "coordinator exposed a public API");
            CliTestSupport.assertTrue(
                    Modifier.isStatic(method.getModifiers()),
                    "coordinator retained instance behavior");
        }

        Method coordinate =
                type.getDeclaredMethod(
                        "coordinate",
                        String[].class,
                        RuntimeOutputTransport.ByteChannel.class,
                        RuntimeOutputTransport.ByteChannel.class);
        CliTestSupport.assertEquals(
                int.class,
                coordinate.getReturnType(),
                "production coordinate return type changed");

        Class<?>[] seams = {
            CallerSuppliedInvocationCoordinator.ArtifactVersionSource.class,
            CallerSuppliedInvocationCoordinator.WorkingDirectorySource.class,
            CallerSuppliedInvocationCoordinator.ClockSource.class,
            CallerSuppliedInvocationCoordinator.PathParser.class,
            CallerSuppliedInvocationCoordinator.VersionRenderer.class,
            CallerSuppliedInvocationCoordinator.CheckPlanner.class,
            CallerSuppliedInvocationCoordinator.VersionTransport.class,
            CallerSuppliedInvocationCoordinator.CheckTransport.class
        };
        CliTestSupport.assertEquals(
                seams.length,
                type.getDeclaredClasses().length,
                "coordinator seam inventory changed");
        for (Class<?> seam : seams) {
            CliTestSupport.assertTrue(
                    seam.isInterface(), "coordinator seam must remain an interface");
            CliTestSupport.assertFalse(
                    Modifier.isPublic(seam.getModifiers()),
                    "coordinator seam became public");
            CliTestSupport.assertEquals(
                    0, seam.getDeclaredFields().length, "coordinator seam retained state");
            CliTestSupport.assertEquals(
                    1,
                    seam.getDeclaredMethods().length,
                    "coordinator seam method inventory changed");
            CliTestSupport.assertFalse(
                    AutoCloseable.class.isAssignableFrom(seam),
                    "coordinator seam acquired resource ownership");
        }
    }

    public void testExactValuesAndIdentitiesPassThroughWithoutReinterpretation() {
        String artifactVersion = new String("2.4.6");
        byte[] versionBytes =
                text("fixtureguard.version.v1 artifactVersion=2.4.6\n");
        RecordingChannel versionStdout = new RecordingChannel();
        RecordingChannel versionStderr = new RecordingChannel();
        Object[] renderedArtifact = new Object[1];
        Object[] transportedVersionBytes = new Object[1];
        Object[] transportedVersionStdout = new Object[1];
        Object[] transportedVersionStderr = new Object[1];

        int versionExit =
                coordinateForTestLegacy(
                        new String[] {"version"},
                        artifactVersion,
                        Path.of("synthetic/work"),
                        fixedClock("2026-05-01T00:00:00Z"),
                        versionStdout,
                        versionStderr,
                        operand -> {
                            throw new AssertionError(
                                    "version route invoked the path parser");
                        },
                        suppliedVersion -> {
                            renderedArtifact[0] = suppliedVersion;
                            return versionBytes;
                        },
                        (path, clock, format) -> {
                            throw new AssertionError(
                                    "version route invoked the check planner");
                        },
                        (payload, stdout, stderr) -> {
                            transportedVersionBytes[0] = payload;
                            transportedVersionStdout[0] = stdout;
                            transportedVersionStderr[0] = stderr;
                            return 37;
                        },
                        (outcome, stdout, stderr) -> {
                            throw new AssertionError(
                                    "version route invoked check transport");
                        });

        CliTestSupport.assertEquals(
                37, versionExit, "version transport exit was reinterpreted");
        CliTestSupport.assertSame(
                artifactVersion,
                renderedArtifact[0],
                "artifact-version identity changed");
        CliTestSupport.assertSame(
                versionBytes,
                transportedVersionBytes[0],
                "rendered version payload identity changed");
        CliTestSupport.assertSame(
                versionStdout,
                transportedVersionStdout[0],
                "version stdout identity changed");
        CliTestSupport.assertSame(
                versionStderr,
                transportedVersionStderr[0],
                "version stderr identity changed");

        String operand = new String("config/synthetic.yml");
        String[] arguments = {
            "check", "--config", operand, "--format", "sarif"
        };
        Path workingDirectory = Path.of("synthetic/work");
        Path parsedPath = Path.of("config/synthetic.yml");
        Path expectedPath = workingDirectory.resolve(parsedPath);
        Clock clock = fixedClock("2026-05-02T00:00:00Z");
        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcome.complete(
                        true, text("fixtureguard.text.v1 outcome=clean\n"));
        RecordingChannel checkStdout = new RecordingChannel();
        RecordingChannel checkStderr = new RecordingChannel();
        Object[] parsedOperand = new Object[1];
        Object[] plannedPath = new Object[1];
        Object[] plannedClock = new Object[1];
        Object[] plannedFormat = new Object[1];
        Object[] transportedOutcome = new Object[1];
        Object[] transportedCheckStdout = new Object[1];
        Object[] transportedCheckStderr = new Object[1];

        int checkExit =
                coordinateForTestLegacy(
                        arguments,
                        new String("unused-synthetic-version"),
                        workingDirectory,
                        clock,
                        checkStdout,
                        checkStderr,
                        suppliedOperand -> {
                            parsedOperand[0] = suppliedOperand;
                            return parsedPath;
                        },
                        suppliedVersion -> {
                            throw new AssertionError(
                                    "check route invoked the version renderer");
                        },
                        (configurationPath, suppliedClock, format) -> {
                            plannedPath[0] = configurationPath;
                            plannedClock[0] = suppliedClock;
                            plannedFormat[0] = format;
                            return outcome;
                        },
                        (payload, stdout, stderr) -> {
                            throw new AssertionError(
                                    "check route invoked version transport");
                        },
                        (suppliedOutcome, stdout, stderr) -> {
                            transportedOutcome[0] = suppliedOutcome;
                            transportedCheckStdout[0] = stdout;
                            transportedCheckStderr[0] = stderr;
                            return 41;
                        });

        CliTestSupport.assertEquals(
                41, checkExit, "check transport exit was reinterpreted");
        CliTestSupport.assertSame(
                operand, parsedOperand[0], "configuration operand identity changed");
        CliTestSupport.assertEquals(
                expectedPath, plannedPath[0], "relative path resolution changed");
        CliTestSupport.assertSame(
                clock, plannedClock[0], "caller-supplied clock identity changed");
        CliTestSupport.assertSame(
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.SARIF,
                plannedFormat[0],
                "exact format selection changed");
        CliTestSupport.assertSame(
                outcome, transportedOutcome[0], "planned outcome identity changed");
        CliTestSupport.assertSame(
                checkStdout,
                transportedCheckStdout[0],
                "check stdout identity changed");
        CliTestSupport.assertSame(
                checkStderr,
                transportedCheckStderr[0],
                "check stderr identity changed");
    }

    public void testOrdinaryFailuresAreNeverInspectedOrRetained() {
        ExplosiveFailure versionFailure = new ExplosiveFailure();
        CapturingCheckTransport versionDiagnostic = new CapturingCheckTransport();
        int versionExit =
                coordinateForTestLegacy(
                        new String[] {"version"},
                        "3.0.0",
                        Path.of("synthetic/work"),
                        fixedClock("2026-05-03T00:00:00Z"),
                        new RecordingChannel(),
                        new RecordingChannel(),
                        operand -> Path.of(operand),
                        suppliedVersion -> {
                            throw versionFailure;
                        },
                        (path, clock, format) -> safeOutcome(),
                        (payload, stdout, stderr) -> 0,
                        versionDiagnostic);
        CliTestSupport.assertEquals(
                73, versionExit, "version failure transport exit changed");
        assertToolFailure(versionDiagnostic.outcome());

        ExplosiveFailure parserFailure = new ExplosiveFailure();
        CapturingCheckTransport parserDiagnostic = new CapturingCheckTransport();
        int parserExit =
                coordinateForTestLegacy(
                        checkArguments("synthetic.yml"),
                        "unused",
                        Path.of("synthetic/work"),
                        fixedClock("2026-05-04T00:00:00Z"),
                        new RecordingChannel(),
                        new RecordingChannel(),
                        operand -> {
                            throw parserFailure;
                        },
                        suppliedVersion -> text("unused"),
                        (path, clock, format) -> safeOutcome(),
                        (payload, stdout, stderr) -> 0,
                        parserDiagnostic);
        CliTestSupport.assertEquals(
                73, parserExit, "parser failure transport exit changed");
        assertToolFailure(parserDiagnostic.outcome());

        ExplosiveFailure plannerFailure = new ExplosiveFailure();
        CapturingCheckTransport plannerDiagnostic = new CapturingCheckTransport();
        int plannerExit =
                coordinateForTestLegacy(
                        checkArguments("synthetic.yml"),
                        "unused",
                        Path.of("synthetic/work"),
                        fixedClock("2026-05-05T00:00:00Z"),
                        new RecordingChannel(),
                        new RecordingChannel(),
                        Path::of,
                        suppliedVersion -> text("unused"),
                        (path, clock, format) -> {
                            throw plannerFailure;
                        },
                        (payload, stdout, stderr) -> 0,
                        plannerDiagnostic);
        CliTestSupport.assertEquals(
                73, plannerExit, "planner failure transport exit changed");
        assertToolFailure(plannerDiagnostic.outcome());
    }

    public void testFatalErrorsAreNotCaughtOrConverted() {
        AssertionError versionRenderFailure =
                new AssertionError("synthetic fatal collaborator failure");
        AssertionError observedVersionRender =
                CliTestSupport.assertThrows(
                        AssertionError.class,
                        () ->
                                coordinateForTestLegacy(
                                        new String[] {"version"},
                                        "4.0.0",
                                        Path.of("synthetic/work"),
                                        fixedClock("2026-05-06T00:00:00Z"),
                                        new RecordingChannel(),
                                        new RecordingChannel(),
                                        Path::of,
                                        suppliedVersion -> {
                                            throw versionRenderFailure;
                                        },
                                        (path, clock, format) -> safeOutcome(),
                                        (payload, stdout, stderr) -> 0,
                                        (outcome, stdout, stderr) -> 2),
                        "fatal version-renderer error was converted");
        CliTestSupport.assertSame(
                versionRenderFailure,
                observedVersionRender,
                "fatal version-renderer error identity changed");

        AssertionError versionTransportFailure =
                new AssertionError("synthetic fatal collaborator failure");
        AssertionError observedVersionTransport =
                CliTestSupport.assertThrows(
                        AssertionError.class,
                        () ->
                                coordinateForTestLegacy(
                                        new String[] {"version"},
                                        "4.0.1",
                                        Path.of("synthetic/work"),
                                        fixedClock("2026-05-07T00:00:00Z"),
                                        new RecordingChannel(),
                                        new RecordingChannel(),
                                        Path::of,
                                        suppliedVersion -> text("synthetic"),
                                        (path, clock, format) -> safeOutcome(),
                                        (payload, stdout, stderr) -> {
                                            throw versionTransportFailure;
                                        },
                                        (outcome, stdout, stderr) -> 2),
                        "fatal version-transport error was converted");
        CliTestSupport.assertSame(
                versionTransportFailure,
                observedVersionTransport,
                "fatal version-transport error identity changed");

        assertFatalCheckFailure(FatalStage.PARSER);
        assertFatalCheckFailure(FatalStage.PLANNER);
        assertFatalCheckFailure(FatalStage.TRANSPORT);
    }

    public void testAmbientStateCannotAffectCallerSuppliedCoordination()
            throws Exception {
        String[] arguments = checkArguments("synthetic.yml");
        Path workingDirectory = Path.of("synthetic/work");
        Clock clock = fixedClock("2026-05-08T00:00:00Z");
        ConfigurationResolvedCheckOutcome outcome = safeOutcome();
        RecordingChannel stdout = new RecordingChannel();
        RecordingChannel stderr = new RecordingChannel();
        ByteArrayOutputStream ambientOut = new ByteArrayOutputStream();
        ByteArrayOutputStream ambientErr = new ByteArrayOutputStream();
        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        String propertyName = "fixtureguard.coordinator.privacy.synthetic";
        String originalProperty = System.getProperty(propertyName);
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        Object[] observedClock = new Object[1];
        Object[] observedOutcome = new Object[1];
        int exit;
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            System.setProperty(propertyName, "synthetic-ambient-value");
            System.setOut(
                    new PrintStream(
                            ambientOut, true, StandardCharsets.UTF_8));
            System.setErr(
                    new PrintStream(
                            ambientErr, true, StandardCharsets.UTF_8));
            exit =
                    coordinateForTestLegacy(
                            arguments,
                            "unused",
                            workingDirectory,
                            clock,
                            stdout,
                            stderr,
                            Path::of,
                            suppliedVersion -> text("unused"),
                            (path, suppliedClock, format) -> {
                                observedClock[0] = suppliedClock;
                                return outcome;
                            },
                            (payload, suppliedStdout, suppliedStderr) -> 0,
                            (suppliedOutcome, suppliedStdout, suppliedStderr) -> {
                                observedOutcome[0] = suppliedOutcome;
                                return 59;
                            });
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalTimeZone);
            if (originalProperty == null) {
                System.clearProperty(propertyName);
            } else {
                System.setProperty(propertyName, originalProperty);
            }
        }

        CliTestSupport.assertEquals(
                59, exit, "ambient state changed coordination");
        CliTestSupport.assertSame(
                clock, observedClock[0], "ambient state replaced the clock");
        CliTestSupport.assertSame(
                outcome, observedOutcome[0], "ambient state replaced the outcome");
        CliTestSupport.assertEquals(
                0, ambientOut.size(), "coordinator used ambient stdout");
        CliTestSupport.assertEquals(
                0, ambientErr.size(), "coordinator used ambient stderr");
    }

    public void testDistinctCallsCannotRetainOrCrossCallerSuppliedValues() {
        CheckCapture first =
                new CheckCapture(
                        new String("first.yml"),
                        Path.of("synthetic/first.yml"),
                        fixedClock("2026-05-09T00:00:00Z"),
                        safeOutcome(),
                        new RecordingChannel(),
                        new RecordingChannel(),
                        61);
        CheckCapture second =
                new CheckCapture(
                        new String("second.yml"),
                        Path.of("synthetic/second.yml"),
                        fixedClock("2026-05-10T00:00:00Z"),
                        ConfigurationResolvedCheckOutcome.complete(
                                false,
                                text("fixtureguard.text.v1 outcome=failing\n")),
                        new RecordingChannel(),
                        new RecordingChannel(),
                        67);

        int firstExit = first.invoke();
        int secondExit = second.invoke();

        CliTestSupport.assertEquals(
                61, firstExit, "first invocation exit crossed calls");
        CliTestSupport.assertEquals(
                67, secondExit, "second invocation exit crossed calls");
        first.assertOwnValues();
        second.assertOwnValues();
    }

    public void testProductionBytecodeUsesOnlyExistingBoundedPrimitives()
            throws Exception {
        String coordinatorBytes =
                classBytes(CallerSuppliedInvocationCoordinator.class);

        for (String required : new String[] {
            "java/nio/file/Path",
            "toAbsolutePath",
            "java/time/Clock",
            "systemUTC",
            "dev/fixtureguard/cli/ArtifactVersionResourceLoader",
            "dev/fixtureguard/cli/VersionOutputV1Renderer",
            "dev/fixtureguard/cli/ConfigurationResolvedCheckOutcomePlanner",
            "dev/fixtureguard/cli/ConfigurationResolvedCheckOutcomePlanner$ReportFormat",
            "dev/fixtureguard/cli/RuntimeOutputTransport",
            "dev/fixtureguard/cli/ConfigurationResolvedCheckOutcome",
            "dev/fixtureguard/cli/DiagnosticV1"
        }) {
            requireBytecodeToken(
                    coordinatorBytes,
                    required,
                    "coordinator lost an existing bounded primitive");
        }

        String[] forbidden = {
            "java/lang/System",
            "java/io/",
            "java/net/",
            "java/nio/file/Files",
            "java/nio/file/FileSystems",
            "java/util/logging",
            "Logger",
            "OutputStream",
            "PrintStream",
            "Writer",
            "Reader",
            "ProcessBuilder",
            "getRuntime",
            "java/lang/Thread",
            "ServiceLoader",
            "CommandLine",
            "picocli",
            "org/apache/maven",
            "Destination",
            "OutputFormat",
            "package",
            "release",
            "publish",
            " main",
            "getRoot",
            "getParent",
            "getFileSystem",
            "toRealPath",
            "normalize",
            "canonical",
            "ConfigurationResolvedReportOrchestrator",
            "ConfigurationResolvedTextReportOrchestrator",
            "ConfigurationResolvedJsonReportOrchestrator",
            "ConfigurationResolvedSarifReportOrchestrator",
            "CanonicalReportV1",
            "CanonicalReportV1TextRenderer",
            "DiagnosticV1Mapper",
            "instant",
            "millis",
            "getZone",
            "getMessage",
            "getLocalizedMessage",
            "getCause",
            "getSuppressed",
            "getStackTrace",
            "printStackTrace",
            "toString",
            "getClass",
            "hashCode",
            "clone",
            "arraycopy",
            "copyOf",
            "getBytes",
            "newString",
            "exitCode",
            "write",
            "flush",
            "close"
        };
        for (String token : forbidden) {
            CliTestSupport.assertFalse(
                    coordinatorBytes.contains(token),
                    "coordinator bytecode contains a forbidden surface");
        }
    }

    private static void assertFatalCheckFailure(FatalStage stage) {
        AssertionError fatal =
                new AssertionError("synthetic fatal collaborator failure");
        AssertionError observed =
                CliTestSupport.assertThrows(
                        AssertionError.class,
                        () ->
                                coordinateForTestLegacy(
                                        checkArguments("synthetic.yml"),
                                        "unused",
                                        Path.of("synthetic/work"),
                                        fixedClock("2026-05-11T00:00:00Z"),
                                        new RecordingChannel(),
                                        new RecordingChannel(),
                                        operand -> {
                                            if (stage == FatalStage.PARSER) {
                                                throw fatal;
                                            }
                                            return Path.of(operand);
                                        },
                                        suppliedVersion -> text("unused"),
                                        (path, clock, format) -> {
                                            if (stage == FatalStage.PLANNER) {
                                                throw fatal;
                                            }
                                            return safeOutcome();
                                        },
                                        (payload, stdout, stderr) -> 0,
                                        (outcome, stdout, stderr) -> {
                                            if (stage == FatalStage.TRANSPORT) {
                                                throw fatal;
                                            }
                                            return 2;
                                        }),
                        "fatal check collaborator error was converted");
        CliTestSupport.assertSame(
                fatal, observed, "fatal check collaborator error identity changed");
    }

    private static void assertToolFailure(
            ConfigurationResolvedCheckOutcome outcome) {
        CliTestSupport.assertEquals(
                2, outcome.exitCode(), "ordinary failure exit changed");
        CliTestSupport.assertEquals(
                0, outcome.stdout().length, "ordinary failure planned stdout");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=tool-failure\n",
                outcome.stderr(),
                "ordinary failure diagnostic changed");
    }

    private static ConfigurationResolvedCheckOutcome safeOutcome() {
        return ConfigurationResolvedCheckOutcome.complete(
                true, text("fixtureguard.text.v1 outcome=clean\n"));
    }

    private static String[] checkArguments(String operand) {
        return new String[] {"check", "--config", operand};
    }

    private static Clock fixedClock(String instant) {
        return Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
    }

    private static byte[] text(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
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

    private static String classBytes(Class<?> type) throws Exception {
        try (InputStream input =
                type.getResourceAsStream(type.getSimpleName() + ".class")) {
            CliTestSupport.assertTrue(
                    input != null, "production class resource is unavailable");
            return new String(
                    input.readAllBytes(), StandardCharsets.ISO_8859_1);
        }
    }

    private static void requireBytecodeToken(
            String bytecode, String token, String message) {
        CliTestSupport.assertTrue(bytecode.contains(token), message);
    }

    private static final class RecordingChannel
            implements RuntimeOutputTransport.ByteChannel {
        @Override
        public void write(byte[] bytes) {}

        @Override
        public void flush() {}
    }

    private static final class CapturingCheckTransport
            implements CallerSuppliedInvocationCoordinator.CheckTransport {
        private ConfigurationResolvedCheckOutcome outcome;

        @Override
        public int transport(
                ConfigurationResolvedCheckOutcome suppliedOutcome,
                RuntimeOutputTransport.ByteChannel stdout,
                RuntimeOutputTransport.ByteChannel stderr) {
            outcome = suppliedOutcome;
            return 73;
        }

        ConfigurationResolvedCheckOutcome outcome() {
            return outcome;
        }
    }

    private static final class CheckCapture
            implements CallerSuppliedInvocationCoordinator.PathParser,
                    CallerSuppliedInvocationCoordinator.CheckPlanner,
                    CallerSuppliedInvocationCoordinator.CheckTransport {
        private final String operand;
        private final Path path;
        private final Clock clock;
        private final ConfigurationResolvedCheckOutcome outcome;
        private final RecordingChannel stdout;
        private final RecordingChannel stderr;
        private final int exit;
        private Object observedOperand;
        private Object observedPath;
        private Object observedClock;
        private Object observedOutcome;
        private Object observedStdout;
        private Object observedStderr;

        private CheckCapture(
                String operand,
                Path path,
                Clock clock,
                ConfigurationResolvedCheckOutcome outcome,
                RecordingChannel stdout,
                RecordingChannel stderr,
                int exit) {
            this.operand = operand;
            this.path = path;
            this.clock = clock;
            this.outcome = outcome;
            this.stdout = stdout;
            this.stderr = stderr;
            this.exit = exit;
        }

        int invoke() {
            return coordinateForTestLegacy(
                    checkArguments(operand),
                    "unused",
                    Path.of("synthetic/work"),
                    clock,
                    stdout,
                    stderr,
                    this,
                    suppliedVersion -> {
                        throw new AssertionError(
                                "check route invoked version renderer");
                    },
                    this,
                    (payload, suppliedStdout, suppliedStderr) -> {
                        throw new AssertionError(
                                "check route invoked version transport");
                    },
                    this);
        }

        @Override
        public Path parse(String suppliedOperand) {
            observedOperand = suppliedOperand;
            return path;
        }

        @Override
        public ConfigurationResolvedCheckOutcome plan(
                Path suppliedPath,
                Clock suppliedClock,
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat format) {
            observedPath = suppliedPath;
            observedClock = suppliedClock;
            CliTestSupport.assertSame(
                    ConfigurationResolvedCheckOutcomePlanner.ReportFormat.TEXT,
                    format,
                    "omitted selector format crossed calls");
            return outcome;
        }

        @Override
        public int transport(
                ConfigurationResolvedCheckOutcome suppliedOutcome,
                RuntimeOutputTransport.ByteChannel suppliedStdout,
                RuntimeOutputTransport.ByteChannel suppliedStderr) {
            observedOutcome = suppliedOutcome;
            observedStdout = suppliedStdout;
            observedStderr = suppliedStderr;
            return exit;
        }

        void assertOwnValues() {
            CliTestSupport.assertSame(
                    operand, observedOperand, "configuration operand crossed calls");
            CliTestSupport.assertEquals(
                    Path.of("synthetic/work").resolve(path),
                    observedPath,
                    "configuration Path crossed calls");
            CliTestSupport.assertSame(
                    clock, observedClock, "caller-supplied Clock crossed calls");
            CliTestSupport.assertSame(
                    outcome, observedOutcome, "planned outcome crossed calls");
            CliTestSupport.assertSame(
                    stdout, observedStdout, "stdout channel crossed calls");
            CliTestSupport.assertSame(
                    stderr, observedStderr, "stderr channel crossed calls");
        }
    }

    private static final class ExplosiveFailure extends RuntimeException {
        private ExplosiveFailure() {
            super(null, null, false, false);
        }

        @Override
        public String getMessage() {
            throw new AssertionError("ordinary failure message was inspected");
        }

        @Override
        public String getLocalizedMessage() {
            throw new AssertionError(
                    "ordinary localized failure was inspected");
        }

        @Override
        public synchronized Throwable getCause() {
            throw new AssertionError("ordinary failure cause was inspected");
        }

        @Override
        public StackTraceElement[] getStackTrace() {
            throw new AssertionError("ordinary failure stack was inspected");
        }

        @Override
        public void printStackTrace() {
            throw new AssertionError("ordinary failure stack was printed");
        }

        @Override
        public void printStackTrace(PrintStream stream) {
            throw new AssertionError("ordinary failure stack was printed");
        }

        @Override
        public void printStackTrace(java.io.PrintWriter writer) {
            throw new AssertionError("ordinary failure stack was printed");
        }

        @Override
        public String toString() {
            throw new AssertionError("ordinary failure string was inspected");
        }

        @Override
        public int hashCode() {
            throw new AssertionError("ordinary failure hash was inspected");
        }

        @Override
        public boolean equals(Object other) {
            throw new AssertionError("ordinary failure identity was inspected");
        }
    }

    private enum FatalStage {
        PARSER,
        PLANNER,
        TRANSPORT
    }
}
