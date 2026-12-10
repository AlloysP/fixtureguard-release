package dev.fixtureguard.cli;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.report.CanonicalReportV1;
import dev.fixtureguard.core.report.CanonicalReportV1JsonRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1SarifRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1TextRenderer;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public final class ConfigurationResolvedCheckOutcomePlannerTest {
    private static final Instant RUN_START =
            Instant.parse("2026-04-30T23:59:59.999999999Z");
    private static final Clock FIXED_CLOCK =
            Clock.fixed(RUN_START, ZoneOffset.UTC);

    public void testReadsOneInstantDerivesUtcDateAndForwardsExactValuesOnce() {
        Path configurationPath = Path.of("synthetic/fixtureguard.yml");
        CountingClock clock =
                new CountingClock(
                        Instant.parse("2026-05-01T00:00:00Z"),
                        ZoneId.of("Pacific/Honolulu"));
        CanonicalReportV1 report = CanonicalReportV1.create(List.of());
        int[] reportCalls = {0};
        int[] rendererCalls = {0};
        Path[] observedPath = {null};
        LocalDate[] observedDate = {null};

        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcomePlanner.planForTest(
                        configurationPath,
                        clock,
                        (path, date) -> {
                            reportCalls[0]++;
                            observedPath[0] = path;
                            observedDate[0] = date;
                            return report;
                        },
                        actual -> {
                            rendererCalls[0]++;
                            CliTestSupport.assertSame(
                                    report,
                                    actual,
                                    "renderer did not receive the exact report");
                            return CanonicalReportV1TextRenderer.render(actual);
                        });

        CliTestSupport.assertEquals(1, clock.instantReads(), "clock read count changed");
        CliTestSupport.assertEquals(
                0, clock.zoneReads(), "clock source zone must not be read");
        CliTestSupport.assertEquals(
                0, clock.withZoneCalls(), "clock source must not be rewritten");
        CliTestSupport.assertEquals(1, reportCalls[0], "report call count changed");
        CliTestSupport.assertEquals(1, rendererCalls[0], "renderer call count changed");
        CliTestSupport.assertSame(
                configurationPath,
                observedPath[0],
                "configuration Path identity changed");
        CliTestSupport.assertEquals(
                LocalDate.parse("2026-05-01"),
                observedDate[0],
                "reference date was not derived in UTC");
        assertSuccessfulBytes(outcome, 0, CanonicalReportV1TextRenderer.render(report));
    }

    public void testEachFormatCreatesOneReportAndInvokesOnlyItsSelectedRenderer()
            throws Exception {
        CanonicalReportV1 report =
                reportWithStates(EvaluatedFinding.WaiverState.UNWAIVED);
        Path configurationPath = Path.of("synthetic/fixtureguard.yml");

        for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format :
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()) {
            int[] reportCalls = {0};
            int[] rendererCalls = {0, 0, 0};
            byte[] expected = render(format, report);

            ConfigurationResolvedCheckOutcome outcome =
                    ConfigurationResolvedCheckOutcomePlanner.planForTest(
                            configurationPath,
                            FIXED_CLOCK,
                            format,
                            (path, date) -> {
                                reportCalls[0]++;
                                CliTestSupport.assertSame(
                                        configurationPath,
                                        path,
                                        "configuration Path identity changed");
                                return report;
                            },
                            recordingRenderer(report, expected, rendererCalls, 0),
                            recordingRenderer(report, expected, rendererCalls, 1),
                            recordingRenderer(report, expected, rendererCalls, 2));

            CliTestSupport.assertEquals(
                    1, reportCalls[0], "report creation count changed");
            for (int index = 0; index < rendererCalls.length; index++) {
                int expectedCalls = index == format.ordinal() ? 1 : 0;
                CliTestSupport.assertEquals(
                        expectedCalls,
                        rendererCalls[index],
                        "selected renderer call boundary changed");
            }
            assertSuccessfulBytes(outcome, 1, expected);
        }
    }

    public void testAllDetectorReportPreservesExactDirectRendererBytes()
            throws Exception {
        CanonicalReportV1 report = allDetectorReport();
        CliTestSupport.assertEquals(
                List.of(
                        "email",
                        "payment_card",
                        "iban",
                        "public_ipv4",
                        "fr_phone"),
                report.findings().stream()
                        .map(EvaluatedFinding::detectorId)
                        .toList(),
                "all-detector inventory changed");
        CliTestSupport.assertEquals(
                List.of(
                        "Potential email candidate",
                        "Potential payment-card candidate",
                        "Potential IBAN candidate",
                        "Potential public-IPv4 candidate",
                        "Potential French-phone candidate"),
                report.findings().stream()
                        .map(EvaluatedFinding::message)
                        .toList(),
                "all-detector message inventory changed");

        for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format :
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()) {
            assertSuccessfulBytes(
                    planWithDirectRenderers(report, format),
                    1,
                    render(format, report));
        }
    }

    public void testRepeatedEqualFindingsPreserveExactMultiplicityInEveryFormat()
            throws Exception {
        CanonicalReportV1 report =
                reportWithStates(
                        EvaluatedFinding.WaiverState.UNWAIVED,
                        EvaluatedFinding.WaiverState.UNWAIVED);
        CliTestSupport.assertEquals(
                2,
                report.findings().size(),
                "repeated-equal finding multiplicity changed");
        CliTestSupport.assertEquals(
                report.findings().get(0),
                report.findings().get(1),
                "repeated findings are no longer equal");

        for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format :
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()) {
            assertSuccessfulBytes(
                    planWithDirectRenderers(report, format),
                    1,
                    render(format, report));
        }
    }

    public void testUtcMidnightBoundaryAndAmbientDefaultsDoNotChangePlanning() {
        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        String propertyName = "fixtureguard.check.synthetic";
        String originalProperty = System.getProperty(propertyName);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            System.setProperty(propertyName, "synthetic-ambient-value");

            assertObservedDate(
                    Instant.parse("2026-04-30T23:59:59.999999999Z"),
                    ZoneId.of("Pacific/Kiritimati"),
                    LocalDate.parse("2026-04-30"));
            assertObservedDate(
                    Instant.parse("2026-05-01T00:00:00Z"),
                    ZoneId.of("Etc/GMT+12"),
                    LocalDate.parse("2026-05-01"));
        } finally {
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalTimeZone);
            if (originalProperty == null) {
                System.clearProperty(propertyName);
            } else {
                System.setProperty(propertyName, originalProperty);
            }
        }
    }

    public void testEmptyActiveUnwaivedExpiredAndMixedReportsUseSemanticCleanState()
            throws Exception {
        CanonicalReportV1 empty = CanonicalReportV1.create(List.of());
        CanonicalReportV1 active =
                reportWithStates(EvaluatedFinding.WaiverState.ACTIVE);
        CanonicalReportV1 unwaived =
                reportWithStates(EvaluatedFinding.WaiverState.UNWAIVED);
        CanonicalReportV1 expired =
                reportWithStates(EvaluatedFinding.WaiverState.EXPIRED);
        CanonicalReportV1 mixed =
                reportWithStates(
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.UNWAIVED,
                        EvaluatedFinding.WaiverState.EXPIRED);

        assertReportOutcome(empty, 0);
        assertReportOutcome(active, 0);
        assertReportOutcome(unwaived, 1);
        assertReportOutcome(expired, 1);
        assertReportOutcome(mixed, 1);

        for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format :
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()) {
            CliTestSupport.assertArrayEquals(
                    render(format, mixed),
                    planWithDirectRenderers(mixed, format).stdout(),
                    "mixed order, multiplicity, Unicode, or escaping changed");
        }
    }

    public void testExitClassificationDoesNotParseRendererBytes() throws Exception {
        CanonicalReportV1 clean = CanonicalReportV1.create(List.of());
        CanonicalReportV1 failing =
                reportWithStates(EvaluatedFinding.WaiverState.UNWAIVED);
        byte[] oppositeFailingHeader =
                text("fixtureguard.text.v1 outcome=failing\n");
        byte[] oppositeCleanHeader =
                text("fixtureguard.text.v1 outcome=clean\n");

        for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format :
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()) {
            ConfigurationResolvedCheckOutcome cleanOutcome =
                    planWithReport(
                            clean, format, ignored -> oppositeFailingHeader);
            ConfigurationResolvedCheckOutcome failingOutcome =
                    planWithReport(
                            failing, format, ignored -> oppositeCleanHeader);

            assertSuccessfulBytes(cleanOutcome, 0, oppositeFailingHeader);
            assertSuccessfulBytes(failingOutcome, 1, oppositeCleanHeader);
        }
    }

    public void testEveryConfigurationFailureUsesExistingMapperAndPreventsRendering()
            throws Exception {
        CliTestSupport.assertEquals(
                23,
                FixtureSelectionError.values().length,
                "fixture error cardinality changed");
        for (FixtureSelectionError error : FixtureSelectionError.values()) {
            FixtureSelectionException failure =
                    fixtureFailure(error, "fixtures/synthetic.json");
            DiagnosticV1 diagnostic =
                    DiagnosticV1Mapper.mapConfigurationResolved(failure);

            for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format :
                    ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()) {
                ConfigurationResolvedCheckOutcomePlanner.ReportRenderer forbiddenRenderer =
                        report -> {
                            throw new AssertionError(
                                    "renderer ran after report failure");
                        };
                ConfigurationResolvedCheckOutcome outcome =
                        ConfigurationResolvedCheckOutcomePlanner.planForTest(
                                Path.of("synthetic/fixtureguard.yml"),
                                FIXED_CLOCK,
                                format,
                                (path, date) -> {
                                    throw failure;
                                },
                                forbiddenRenderer,
                                forbiddenRenderer,
                                forbiddenRenderer);

                assertFailureBytes(outcome, DiagnosticV1Renderer.render(diagnostic));
            }
        }
    }

    public void testNullFailingAndNullReturningClocksFailClosedBeforeReportCreation() {
        int[] reportCalls = {0};
        ConfigurationResolvedCheckOutcome nullClock =
                ConfigurationResolvedCheckOutcomePlanner.planForTest(
                        Path.of("synthetic/fixtureguard.yml"),
                        null,
                        (path, date) -> {
                            reportCalls[0]++;
                            return CanonicalReportV1.create(List.of());
                        },
                        CanonicalReportV1TextRenderer::render);

        FailingClock failingClock = new FailingClock(false);
        ConfigurationResolvedCheckOutcome thrownClock =
                ConfigurationResolvedCheckOutcomePlanner.planForTest(
                        Path.of("synthetic/fixtureguard.yml"),
                        failingClock,
                        (path, date) -> {
                            reportCalls[0]++;
                            return CanonicalReportV1.create(List.of());
                        },
                        CanonicalReportV1TextRenderer::render);

        FailingClock nullReturningClock = new FailingClock(true);
        ConfigurationResolvedCheckOutcome missingInstant =
                ConfigurationResolvedCheckOutcomePlanner.planForTest(
                        Path.of("synthetic/fixtureguard.yml"),
                        nullReturningClock,
                        (path, date) -> {
                            reportCalls[0]++;
                            return CanonicalReportV1.create(List.of());
                        },
                        CanonicalReportV1TextRenderer::render);

        CountingClock unobservedClock = new CountingClock(RUN_START, ZoneOffset.UTC);
        ConfigurationResolvedCheckOutcome missingFormat =
                ConfigurationResolvedCheckOutcomePlanner.planForTest(
                        Path.of("synthetic/fixtureguard.yml"),
                        unobservedClock,
                        null,
                        (path, date) -> {
                            reportCalls[0]++;
                            return CanonicalReportV1.create(List.of());
                        },
                        CanonicalReportV1TextRenderer::render,
                        CanonicalReportV1JsonRenderer::render,
                        CanonicalReportV1SarifRenderer::render);

        CliTestSupport.assertEquals(
                0, reportCalls[0], "report ran after clock failure");
        CliTestSupport.assertEquals(
                1, failingClock.instantReads(), "failing clock read count changed");
        CliTestSupport.assertEquals(
                1,
                nullReturningClock.instantReads(),
                "null-returning clock read count changed");
        CliTestSupport.assertEquals(
                0,
                unobservedClock.instantReads(),
                "invalid format acquired the clock");
        assertToolFailure(nullClock);
        assertToolFailure(thrownClock);
        assertToolFailure(missingInstant);
        assertToolFailure(missingFormat);
    }

    public void testEverySelectedRendererFailureIsAtomicAndUnselectedRenderersStayIdle() {
        CanonicalReportV1 report = CanonicalReportV1.create(List.of());
        for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format :
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()) {
            int[] rendererCalls = {0, 0, 0};
            ConfigurationResolvedCheckOutcome outcome =
                    ConfigurationResolvedCheckOutcomePlanner.planForTest(
                            Path.of("synthetic/fixtureguard.yml"),
                            FIXED_CLOCK,
                            format,
                            (path, date) -> report,
                            failingRenderer(rendererCalls, 0),
                            failingRenderer(rendererCalls, 1),
                            failingRenderer(rendererCalls, 2));

            for (int index = 0; index < rendererCalls.length; index++) {
                int expectedCalls = index == format.ordinal() ? 1 : 0;
                CliTestSupport.assertEquals(
                        expectedCalls,
                        rendererCalls[index],
                        "renderer failure crossed the selected boundary");
            }
            assertToolFailure(outcome);
        }
    }

    public void testUnexpectedReportRendererAndOutcomeConstructionFailuresFailClosed() {
        RuntimeException controlledFailure = new ExplosiveRuntimeException();
        int[] rendererCalls = {0};
        ConfigurationResolvedCheckOutcome reportFailure =
                ConfigurationResolvedCheckOutcomePlanner.planForTest(
                        Path.of("synthetic/fixtureguard.yml"),
                        FIXED_CLOCK,
                        (path, date) -> {
                            throw controlledFailure;
                        },
                        report -> {
                            rendererCalls[0]++;
                            return text("unreachable\n");
                        });
        CliTestSupport.assertEquals(
                0, rendererCalls[0], "renderer ran after unexpected report failure");

        CanonicalReportV1 report = CanonicalReportV1.create(List.of());
        ConfigurationResolvedCheckOutcome rendererFailure =
                planWithReport(
                        report,
                        ignored -> {
                            throw controlledFailure;
                        });
        ConfigurationResolvedCheckOutcome nullReport =
                ConfigurationResolvedCheckOutcomePlanner.planForTest(
                        Path.of("synthetic/fixtureguard.yml"),
                        FIXED_CLOCK,
                        (path, date) -> null,
                        CanonicalReportV1TextRenderer::render);
        ConfigurationResolvedCheckOutcome nullBytes =
                planWithReport(report, ignored -> null);
        ConfigurationResolvedCheckOutcome emptyBytes =
                planWithReport(report, ignored -> new byte[0]);

        assertToolFailure(reportFailure);
        assertToolFailure(rendererFailure);
        assertToolFailure(nullReport);
        assertToolFailure(nullBytes);
        assertToolFailure(emptyBytes);
    }

    public void testFatalErrorsAreNotCaughtOrConverted() {
        CliTestSupport.assertThrows(
                AssertionError.class,
                () -> ConfigurationResolvedCheckOutcomePlanner.planForTest(
                        Path.of("synthetic/fixtureguard.yml"),
                        new ErrorClock(),
                        (path, date) -> CanonicalReportV1.create(List.of()),
                        CanonicalReportV1TextRenderer::render),
                "fatal clock error was converted");

        CliTestSupport.assertThrows(
                AssertionError.class,
                () -> ConfigurationResolvedCheckOutcomePlanner.planForTest(
                        Path.of("synthetic/fixtureguard.yml"),
                        FIXED_CLOCK,
                        (path, date) -> {
                            throw new AssertionError("synthetic fatal error");
                        },
                        CanonicalReportV1TextRenderer::render),
                "fatal report error was converted");

        for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format :
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()) {
            ConfigurationResolvedCheckOutcomePlanner.ReportRenderer fatalRenderer =
                    report -> {
                        throw new AssertionError("synthetic fatal error");
                    };
            CliTestSupport.assertThrows(
                    AssertionError.class,
                    () -> ConfigurationResolvedCheckOutcomePlanner.planForTest(
                            Path.of("synthetic/fixtureguard.yml"),
                            FIXED_CLOCK,
                            format,
                            (path, date) -> CanonicalReportV1.create(List.of()),
                            fatalRenderer,
                            fatalRenderer,
                            fatalRenderer),
                    "fatal renderer error was converted");
        }
    }

    public void testProductionEntryUsesExistingCoreFailureMapping() {
        CountingClock clock = new CountingClock(RUN_START, ZoneOffset.UTC);

        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcomePlanner.plan(null, clock);

        CliTestSupport.assertEquals(1, clock.instantReads(), "production clock read changed");
        CliTestSupport.assertEquals(0, clock.zoneReads(), "production read source zone");
        ConfigurationResolvedCheckOutcome expected =
                ConfigurationResolvedCheckOutcome.failure(
                        DiagnosticV1Mapper.map(
                                FixtureSelectionError.INVALID_CONTROL_LOCATION,
                                java.util.Optional.empty()));
        assertFailureBytes(outcome, expected.stderr());
    }

    private static void assertObservedDate(
            Instant instant, ZoneId sourceZone, LocalDate expected) {
        CountingClock clock = new CountingClock(instant, sourceZone);
        LocalDate[] observed = {null};
        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcomePlanner.planForTest(
                        Path.of("synthetic/fixtureguard.yml"),
                        clock,
                        (path, date) -> {
                            observed[0] = date;
                            return CanonicalReportV1.create(List.of());
                        },
                        CanonicalReportV1TextRenderer::render);

        CliTestSupport.assertEquals(expected, observed[0], "UTC boundary date changed");
        CliTestSupport.assertEquals(1, clock.instantReads(), "clock read count changed");
        CliTestSupport.assertEquals(0, clock.zoneReads(), "source zone was consulted");
        CliTestSupport.assertEquals(0, outcome.exitCode(), "empty report exit changed");
    }

    private static void assertReportOutcome(
            CanonicalReportV1 report, int expectedExit) {
        for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format :
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()) {
            assertSuccessfulBytes(
                    planWithDirectRenderers(report, format),
                    expectedExit,
                    render(format, report));
        }
    }

    private static ConfigurationResolvedCheckOutcome planWithDirectRenderers(
            CanonicalReportV1 report,
            ConfigurationResolvedCheckOutcomePlanner.ReportFormat format) {
        return ConfigurationResolvedCheckOutcomePlanner.planForTest(
                Path.of("synthetic/fixtureguard.yml"),
                FIXED_CLOCK,
                format,
                (path, date) -> report,
                CanonicalReportV1TextRenderer::render,
                CanonicalReportV1JsonRenderer::render,
                CanonicalReportV1SarifRenderer::render);
    }

    private static ConfigurationResolvedCheckOutcome planWithReport(
            CanonicalReportV1 report,
            ConfigurationResolvedCheckOutcomePlanner.ReportRenderer renderer) {
        return ConfigurationResolvedCheckOutcomePlanner.planForTest(
                Path.of("synthetic/fixtureguard.yml"),
                FIXED_CLOCK,
                (path, date) -> report,
                renderer);
    }

    private static ConfigurationResolvedCheckOutcome planWithReport(
            CanonicalReportV1 report,
            ConfigurationResolvedCheckOutcomePlanner.ReportFormat format,
            ConfigurationResolvedCheckOutcomePlanner.ReportRenderer renderer) {
        return ConfigurationResolvedCheckOutcomePlanner.planForTest(
                Path.of("synthetic/fixtureguard.yml"),
                FIXED_CLOCK,
                format,
                (path, date) -> report,
                renderer,
                renderer,
                renderer);
    }

    private static ConfigurationResolvedCheckOutcomePlanner.ReportRenderer
            recordingRenderer(
                    CanonicalReportV1 expectedReport,
                    byte[] output,
                    int[] calls,
                    int index) {
        return actual -> {
            calls[index]++;
            CliTestSupport.assertSame(
                    expectedReport,
                    actual,
                    "selected renderer did not receive the exact report");
            return output;
        };
    }

    private static ConfigurationResolvedCheckOutcomePlanner.ReportRenderer
            failingRenderer(int[] calls, int index) {
        return report -> {
            calls[index]++;
            throw new ExplosiveRuntimeException();
        };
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

    private static void assertSuccessfulBytes(
            ConfigurationResolvedCheckOutcome outcome,
            int expectedExit,
            byte[] expectedStdout) {
        CliTestSupport.assertEquals(
                expectedExit, outcome.exitCode(), "successful exit changed");
        CliTestSupport.assertArrayEquals(
                expectedStdout, outcome.stdout(), "canonical stdout bytes changed");
        CliTestSupport.assertEquals(
                0, outcome.stderr().length, "successful stderr must be empty");
    }

    private static void assertToolFailure(
            ConfigurationResolvedCheckOutcome outcome) {
        assertFailureBytes(
                outcome,
                text("fixtureguard.diagnostic.v1 category=tool-failure\n"));
    }

    private static void assertFailureBytes(
            ConfigurationResolvedCheckOutcome outcome, byte[] expectedStderr) {
        CliTestSupport.assertEquals(2, outcome.exitCode(), "failure exit changed");
        CliTestSupport.assertEquals(
                0, outcome.stdout().length, "failure stdout must be empty");
        CliTestSupport.assertArrayEquals(
                expectedStderr, outcome.stderr(), "failure stderr bytes changed");
    }

    private static CanonicalReportV1 reportWithStates(
            EvaluatedFinding.WaiverState... states) throws Exception {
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
        SafeFinding safeFinding =
                findingConstructor.newInstance(
                        "email",
                        "error",
                        "fixtures/\u00e9\u202e-synthetic.txt",
                        1,
                        1,
                        "fgfp1:" + "0".repeat(64),
                        "Potential email candidate");

        Constructor<EvaluatedFinding> evaluatedConstructor =
                EvaluatedFinding.class.getDeclaredConstructor(
                        SafeFinding.class, EvaluatedFinding.WaiverState.class);
        evaluatedConstructor.setAccessible(true);
        List<EvaluatedFinding> findings = new ArrayList<>();
        for (EvaluatedFinding.WaiverState state : states) {
            findings.add(evaluatedConstructor.newInstance(safeFinding, state));
        }
        return CanonicalReportV1.create(findings);
    }

    private static CanonicalReportV1 allDetectorReport() throws Exception {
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
        Constructor<EvaluatedFinding> evaluatedConstructor =
                EvaluatedFinding.class.getDeclaredConstructor(
                        SafeFinding.class, EvaluatedFinding.WaiverState.class);
        evaluatedConstructor.setAccessible(true);

        String[][] inventory = {
            {"email", "Potential email candidate"},
            {"payment_card", "Potential payment-card candidate"},
            {"iban", "Potential IBAN candidate"},
            {"public_ipv4", "Potential public-IPv4 candidate"},
            {"fr_phone", "Potential French-phone candidate"}
        };
        List<EvaluatedFinding> findings = new ArrayList<>();
        for (int index = 0; index < inventory.length; index++) {
            SafeFinding safeFinding =
                    findingConstructor.newInstance(
                            inventory[index][0],
                            "error",
                            "fixtures/all-detectors/" + index + ".txt",
                            index + 1,
                            1,
                            "fgfp1:" + Integer.toHexString(index).repeat(64),
                            inventory[index][1]);
            findings.add(
                    evaluatedConstructor.newInstance(
                            safeFinding,
                            EvaluatedFinding.WaiverState.UNWAIVED));
        }
        return CanonicalReportV1.create(findings);
    }

    private static FixtureSelectionException fixtureFailure(
            FixtureSelectionError error, String relativePath) throws Exception {
        Constructor<FixtureSelectionException> constructor =
                FixtureSelectionException.class.getDeclaredConstructor(
                        FixtureSelectionError.class, String.class);
        constructor.setAccessible(true);
        return constructor.newInstance(error, relativePath);
    }

    private static byte[] text(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static final class CountingClock extends Clock {
        private final Instant instant;
        private final ZoneId zone;
        private int instantReads;
        private int zoneReads;
        private int withZoneCalls;

        private CountingClock(Instant instant, ZoneId zone) {
            this.instant = instant;
            this.zone = zone;
        }

        @Override
        public ZoneId getZone() {
            zoneReads++;
            return zone;
        }

        @Override
        public Clock withZone(ZoneId requestedZone) {
            withZoneCalls++;
            return new CountingClock(instant, requestedZone);
        }

        @Override
        public Instant instant() {
            instantReads++;
            return instant;
        }

        int instantReads() {
            return instantReads;
        }

        int zoneReads() {
            return zoneReads;
        }

        int withZoneCalls() {
            return withZoneCalls;
        }
    }

    private static final class FailingClock extends Clock {
        private final boolean returnNull;
        private int instantReads;

        private FailingClock(boolean returnNull) {
            this.returnNull = returnNull;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            instantReads++;
            if (returnNull) {
                return null;
            }
            throw new ExplosiveRuntimeException();
        }

        int instantReads() {
            return instantReads;
        }
    }

    private static final class ErrorClock extends Clock {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            throw new AssertionError("synthetic fatal error");
        }
    }

    private static final class ExplosiveRuntimeException
            extends RuntimeException {
        private ExplosiveRuntimeException() {
            super(null, null, true, false);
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
        public StackTraceElement[] getStackTrace() {
            throw new AssertionError("failure stack was inspected");
        }

        @Override
        public String toString() {
            throw new AssertionError("failure string was inspected");
        }

        @Override
        public void printStackTrace() {
            throw new AssertionError("failure stack was printed");
        }

        @Override
        public void printStackTrace(java.io.PrintStream stream) {
            throw new AssertionError("failure stack was printed");
        }

        @Override
        public void printStackTrace(java.io.PrintWriter writer) {
            throw new AssertionError("failure stack was printed");
        }
    }
}
