package dev.fixtureguard.cli;

import dev.fixtureguard.core.report.CanonicalReportV1;
import dev.fixtureguard.core.report.CanonicalReportV1JsonRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1SarifRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1TextRenderer;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public final class ConfigurationResolvedCheckOutcomePrivacyTest {
    public void testPlannerAndTestSeamRemainPackagePrivateFieldFreeAndStateless()
            throws Exception {
        Class<ConfigurationResolvedCheckOutcomePlanner> type =
                ConfigurationResolvedCheckOutcomePlanner.class;
        CliTestSupport.assertFalse(
                Modifier.isPublic(type.getModifiers()),
                "planner must remain package-private");
        CliTestSupport.assertTrue(
                Modifier.isFinal(type.getModifiers()), "planner must remain final");
        CliTestSupport.assertEquals(
                0, type.getDeclaredFields().length, "planner retained state");
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            CliTestSupport.assertTrue(
                    Modifier.isPrivate(constructor.getModifiers()),
                    "planner constructor must remain private");
        }
        for (Method method : type.getDeclaredMethods()) {
            CliTestSupport.assertFalse(
                    Modifier.isPublic(method.getModifiers()),
                    "planner exposed a public adapter API");
            CliTestSupport.assertTrue(
                    Modifier.isStatic(method.getModifiers()),
                    "planner method retained instance behavior");
        }
        for (Class<?> nested : type.getDeclaredClasses()) {
            CliTestSupport.assertFalse(
                    Modifier.isPublic(nested.getModifiers()),
                    "test seam type became public");
            if (!nested.isEnum()) {
                CliTestSupport.assertEquals(
                        0,
                        nested.getDeclaredFields().length,
                        "test seam retained state");
            }
        }

        Class<ConfigurationResolvedCheckOutcomePlanner.ReportFormat> formatType =
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.class;
        CliTestSupport.assertTrue(formatType.isEnum(), "format domain is not closed");
        CliTestSupport.assertFalse(
                Modifier.isPrivate(formatType.getModifiers()),
                "format domain is not package-visible");
        CliTestSupport.assertFalse(
                Modifier.isProtected(formatType.getModifiers()),
                "format domain is not package-visible");
        CliTestSupport.assertEquals(
                List.of(
                        ConfigurationResolvedCheckOutcomePlanner.ReportFormat.TEXT,
                        ConfigurationResolvedCheckOutcomePlanner.ReportFormat.JSON,
                        ConfigurationResolvedCheckOutcomePlanner.ReportFormat.SARIF),
                List.of(ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values()),
                "format inventory changed");

        Method plan = type.getDeclaredMethod("plan", Path.class, Clock.class);
        CliTestSupport.assertTrue(
                Modifier.isStatic(plan.getModifiers()), "production plan is not static");
        CliTestSupport.assertSame(
                ConfigurationResolvedCheckOutcome.class,
                plan.getReturnType(),
                "production plan return type changed");
        Method formattedPlan =
                type.getDeclaredMethod(
                        "plan",
                        Path.class,
                        Clock.class,
                        ConfigurationResolvedCheckOutcomePlanner.ReportFormat.class);
        CliTestSupport.assertTrue(
                Modifier.isStatic(formattedPlan.getModifiers()),
                "formatted production plan is not static");
        CliTestSupport.assertSame(
                ConfigurationResolvedCheckOutcome.class,
                formattedPlan.getReturnType(),
                "formatted production plan return type changed");
    }

    public void testOutcomeApiCannotRetainRawInputFailureOrCollaboratorTypes() {
        for (Field field :
                ConfigurationResolvedCheckOutcome.class.getDeclaredFields()) {
            Class<?> fieldType = field.getType();
            CliTestSupport.assertFalse(
                    Path.class.isAssignableFrom(fieldType),
                    "outcome retained a Path");
            CliTestSupport.assertFalse(
                    Clock.class.isAssignableFrom(fieldType),
                    "outcome retained a Clock");
            CliTestSupport.assertFalse(
                    Throwable.class.isAssignableFrom(fieldType),
                    "outcome retained a failure");
            CliTestSupport.assertFalse(
                    CanonicalReportV1.class.isAssignableFrom(fieldType),
                    "outcome retained a report");
            CliTestSupport.assertFalse(
                    DiagnosticV1.class.isAssignableFrom(fieldType),
                    "outcome retained a diagnostic");
        }
        for (Method method :
                ConfigurationResolvedCheckOutcome.class.getDeclaredMethods()) {
            CliTestSupport.assertFalse(
                    Modifier.isPublic(method.getModifiers()),
                    "outcome exposed a public payload API");
            for (Class<?> parameter : method.getParameterTypes()) {
                CliTestSupport.assertFalse(
                        Throwable.class.isAssignableFrom(parameter),
                        "outcome accepts an exception");
                CliTestSupport.assertFalse(
                        Path.class.isAssignableFrom(parameter),
                        "outcome accepts a raw path");
                CliTestSupport.assertFalse(
                        parameter == String.class,
                        "outcome accepts arbitrary prose");
            }
        }
    }

    public void testProductionBytecodeHasNoForbiddenSurface()
            throws Exception {
        String plannerBytes =
                classBytes(ConfigurationResolvedCheckOutcomePlanner.class);
        String outcomeBytes =
                classBytes(ConfigurationResolvedCheckOutcome.class);

        String[] forbidden = {
            "ConfigurationResolvedTextReportOrchestrator",
            "ConfigurationResolvedJsonReportOrchestrator",
            "ConfigurationResolvedSarifReportOrchestrator",
            "java/lang/System",
            "java/io/",
            "java/nio/file/Files",
            "java/util/Locale",
            "java/util/TimeZone",
            "getDefault",
            "getProperty",
            "getenv",
            "currentTimeMillis",
            "nanoTime",
            "System.exit",
            "getMessage",
            "getLocalizedMessage",
            "getCause",
            "getSuppressed",
            "getStackTrace",
            "printStackTrace",
            "toString",
            "VersionOutputV1Renderer",
            "PrintStream",
            "OutputStream",
            "Writer",
            "Logger"
        };
        for (String token : forbidden) {
            CliTestSupport.assertFalse(
                    plannerBytes.contains(token),
                    "planner bytecode contains a forbidden surface");
            CliTestSupport.assertFalse(
                    outcomeBytes.contains(token),
                    "outcome bytecode contains a forbidden surface");
        }
    }

    public void testPlanningIsSilentAndIndependentFromAmbientLocaleZoneAndProperties()
            throws Exception {
        CanonicalReportV1 report = CanonicalReportV1.create(List.of());
        Clock clock =
                Clock.fixed(
                        Instant.parse("2026-04-30T23:59:59Z"),
                        ZoneOffset.UTC);
        byte[][] baseline =
                plannedOutputs(report, clock);

        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        String propertyName = "fixtureguard.check.privacy.synthetic";
        String originalProperty = System.getProperty(propertyName);
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        ByteArrayOutputStream observedOut = new ByteArrayOutputStream();
        ByteArrayOutputStream observedErr = new ByteArrayOutputStream();
        byte[][] changed;
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            System.setProperty(propertyName, "synthetic-ambient-value");
            System.setOut(
                    new PrintStream(
                            observedOut, true, StandardCharsets.UTF_8));
            System.setErr(
                    new PrintStream(
                            observedErr, true, StandardCharsets.UTF_8));
            changed = plannedOutputs(report, clock);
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

        for (int index = 0; index < baseline.length; index++) {
            CliTestSupport.assertArrayEquals(
                    baseline[index],
                    changed[index],
                    "ambient state changed planned bytes");
        }
        CliTestSupport.assertEquals(
                0, observedOut.size(), "planner wrote actual stdout");
        CliTestSupport.assertEquals(
                0, observedErr.size(), "planner wrote actual stderr");
    }

    private static byte[][] plannedOutputs(CanonicalReportV1 report, Clock clock) {
        ConfigurationResolvedCheckOutcomePlanner.ReportFormat[] formats =
                ConfigurationResolvedCheckOutcomePlanner.ReportFormat.values();
        byte[][] outputs = new byte[formats.length][];
        for (ConfigurationResolvedCheckOutcomePlanner.ReportFormat format : formats) {
            outputs[format.ordinal()] =
                    ConfigurationResolvedCheckOutcomePlanner.planForTest(
                                    Path.of("synthetic/fixtureguard.yml"),
                                    clock,
                                    format,
                                    (path, date) -> report,
                                    CanonicalReportV1TextRenderer::render,
                                    CanonicalReportV1JsonRenderer::render,
                                    CanonicalReportV1SarifRenderer::render)
                            .stdout();
        }
        return outputs;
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
}
