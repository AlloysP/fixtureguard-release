package dev.fixtureguard.core.report;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.finding.SafeFindingFactory;
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiverEvaluator;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CanonicalReportV1PrivacyTest {
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void typeHasExactPackageClassConstructorMethodAndFieldShape() throws Exception {
        assertEquals("dev.fixtureguard.core.report", CanonicalReportV1.class.getPackageName());
        assertTrue(Modifier.isPublic(CanonicalReportV1.class.getModifiers()));
        assertTrue(Modifier.isFinal(CanonicalReportV1.class.getModifiers()));
        assertEquals(Object.class, CanonicalReportV1.class.getSuperclass());
        assertEquals(0, CanonicalReportV1.class.getInterfaces().length);
        assertEquals(0, CanonicalReportV1.class.getDeclaredClasses().length);

        Constructor<?>[] constructors = CanonicalReportV1.class.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertEquals(List.of(List.class), List.of(constructors[0].getParameterTypes()));
        assertEquals(
                "java.util.List<dev.fixtureguard.core.waiver.EvaluatedFinding>",
                constructors[0].getGenericParameterTypes()[0].getTypeName());
        assertEquals(0, constructors[0].getExceptionTypes().length);

        List<Method> publicMethods = Arrays.stream(CanonicalReportV1.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toList();
        assertEquals(4, publicMethods.size());
        assertEquals(
                Set.of("create", "schema", "findings", "isClean"),
                publicMethods.stream().map(Method::getName).collect(Collectors.toSet()));

        Method create = CanonicalReportV1.class.getDeclaredMethod("create", List.class);
        assertTrue(Modifier.isPublic(create.getModifiers()));
        assertTrue(Modifier.isStatic(create.getModifiers()));
        assertEquals(CanonicalReportV1.class, create.getReturnType());
        assertEquals(
                "java.util.List<dev.fixtureguard.core.waiver.EvaluatedFinding>",
                create.getGenericParameterTypes()[0].getTypeName());
        assertEquals(0, create.getExceptionTypes().length);
        Method schema = CanonicalReportV1.class.getDeclaredMethod("schema");
        assertTrue(Modifier.isPublic(schema.getModifiers()));
        assertFalse(Modifier.isStatic(schema.getModifiers()));
        assertEquals(String.class, schema.getReturnType());
        assertEquals(0, schema.getExceptionTypes().length);
        Method findings = CanonicalReportV1.class.getDeclaredMethod("findings");
        assertTrue(Modifier.isPublic(findings.getModifiers()));
        assertFalse(Modifier.isStatic(findings.getModifiers()));
        assertEquals(List.class, findings.getReturnType());
        assertEquals(
                "java.util.List<dev.fixtureguard.core.waiver.EvaluatedFinding>",
                findings.getGenericReturnType().getTypeName());
        assertEquals(0, findings.getExceptionTypes().length);
        Method isClean = CanonicalReportV1.class.getDeclaredMethod("isClean");
        assertTrue(Modifier.isPublic(isClean.getModifiers()));
        assertFalse(Modifier.isStatic(isClean.getModifiers()));
        assertEquals(boolean.class, isClean.getReturnType());
        assertEquals(0, isClean.getExceptionTypes().length);

        Field[] fields = CanonicalReportV1.class.getDeclaredFields();
        assertEquals(1, fields.length);
        assertEquals("findings", fields[0].getName());
        assertEquals(List.class, fields[0].getType());
        assertEquals(
                "java.util.List<dev.fixtureguard.core.waiver.EvaluatedFinding>",
                fields[0].getGenericType().getTypeName());
        assertTrue(Modifier.isPrivate(fields[0].getModifiers()));
        assertTrue(Modifier.isFinal(fields[0].getModifiers()));
        assertFalse(Modifier.isStatic(fields[0].getModifiers()));
    }

    @Test
    void retainsOnlyTheSameImmutableEvaluatedFindingList() throws Exception {
        EvaluatedFinding finding = finding(
                "fixtures/item.txt",
                "placeholder",
                "reviewed-placeholder",
                "2026-04-30");
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(finding));
        Field retainedField = CanonicalReportV1.class.getDeclaredField("findings");
        retainedField.setAccessible(true);

        assertSame(report.findings(), retainedField.get(report));
        assertSame(finding, report.findings().getFirst());
        assertThrows(
                UnsupportedOperationException.class,
                () -> report.findings().add(finding));
        CanonicalReportV1 empty = CanonicalReportV1.create(List.of());
        assertThrows(UnsupportedOperationException.class, () -> empty.findings().add(finding));
    }

    @Test
    void safeExposedSurfacesDoNotRevealControlledInputs() throws Exception {
        String controlledContent = "controlled-fixture-marker-linden";
        String controlledReason = "controlled-policy-marker-cypress";
        String expirySource = new String("2026-04-30");
        EvaluatedFinding finding = finding(
                "fixtures/item.txt",
                controlledContent,
                controlledReason,
                expirySource);
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(finding));

        List<String> surfaces = List.of(
                report.schema(),
                report.toString(),
                report.findings().toString(),
                finding.detectorId(),
                finding.severity(),
                finding.repositoryRelativePath(),
                Integer.toString(finding.line()),
                Integer.toString(finding.column()),
                finding.fingerprint(),
                finding.waiverState().name(),
                finding.message(),
                finding.toString());
        List<String> prohibited = List.of(
                controlledContent,
                controlledReason,
                expirySource,
                temporaryDirectory.toAbsolutePath().toString());
        for (String surface : surfaces) {
            for (String value : prohibited) {
                assertFalse(surface.contains(value));
            }
        }
    }

    @Test
    void failuresUseOnlyFixedInputIndependentDiagnostics() throws Exception {
        String firstControlledContent = "controlled-fixture-marker-cedar";
        String secondControlledContent = "controlled-fixture-marker-willow";
        EvaluatedFinding first = finding(
                "fixtures/a.txt",
                firstControlledContent,
                "reviewed-placeholder",
                "2026-04-30");
        EvaluatedFinding second = finding(
                "fixtures/b.txt",
                secondControlledContent,
                "reviewed-placeholder",
                "2026-04-30");
        List<EvaluatedFinding> containingNull = new ArrayList<>();
        containingNull.add(first);
        containingNull.add(null);

        List<RuntimeException> failures = List.of(
                assertThrows(
                        NullPointerException.class,
                        () -> CanonicalReportV1.create(null)),
                assertThrows(
                        NullPointerException.class,
                        () -> CanonicalReportV1.create(containingNull)),
                assertThrows(
                        IllegalArgumentException.class,
                        () -> CanonicalReportV1.create(List.of(second, first))));

        assertEquals(
                List.of(
                        "findings are required",
                        "finding is required",
                        "findings must be in canonical order"),
                failures.stream().map(Throwable::getMessage).toList());
        for (RuntimeException failure : failures) {
            assertEquals(null, failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
            assertFalse(failure.toString().contains(firstControlledContent));
            assertFalse(failure.toString().contains(secondControlledContent));
            assertFalse(failure.toString().contains(first.repositoryRelativePath()));
            assertFalse(failure.toString().contains(second.repositoryRelativePath()));
            assertFalse(failure.toString().contains(first.fingerprint()));
            assertFalse(failure.toString().contains(second.fingerprint()));
            assertFalse(
                    failure.toString().contains(temporaryDirectory.toAbsolutePath().toString()));
        }
    }

    @Test
    void constructionAndAccessProduceNoConsoleOutput() throws Exception {
        EvaluatedFinding finding = finding(
                "fixtures/item.txt",
                "placeholder",
                "reviewed-placeholder",
                "2026-04-30");
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            CanonicalReportV1 report = CanonicalReportV1.create(List.of(finding));
            report.schema();
            report.findings();
            report.isClean();
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void behaviorIsIndependentOfLocaleAndTimezoneDefaults() throws Exception {
        EvaluatedFinding finding = finding(
                "fixtures/item.txt",
                "placeholder",
                "reviewed-placeholder",
                "2026-04-30");
        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            CanonicalReportV1 first = CanonicalReportV1.create(List.of(finding));

            Locale.setDefault(Locale.JAPAN);
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            CanonicalReportV1 second = CanonicalReportV1.create(List.of(finding));

            assertEquals(first.schema(), second.schema());
            assertEquals(first.findings(), second.findings());
            assertEquals(first.isClean(), second.isClean());
        } finally {
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalTimeZone);
        }
    }

    @Test
    void bytecodeHasNoRendererParserOutputEnvironmentFilesystemOrNetworkSurface()
            throws Exception {
        try (InputStream input =
                CanonicalReportV1.class.getResourceAsStream("CanonicalReportV1.class")) {
            assertNotNull(input);
            String bytecode = new String(input.readAllBytes(), ISO_8859_1).toLowerCase(Locale.ROOT);
            for (String forbidden : List.of(
                    "java/io/",
                    "java/nio/",
                    "java/net/",
                    "java/time/",
                    "java/lang/system",
                    "java/util/locale",
                    "java/util/timezone",
                    "java/util/random",
                    "logger",
                    "serializ",
                    "json",
                    "sarif",
                    "render",
                    "parse",
                    "completion",
                    "adapter",
                    "release",
                    "readiness",
                    "exit",
                    "unwaived",
                    "expired",
                    "systemexit",
                    "fixtureguard/cli",
                    "fixtureguard/maven")) {
                assertFalse(bytecode.contains(forbidden));
            }
        }
    }

    private EvaluatedFinding finding(
            String relativePath, String content, String reason, String expirySource)
            throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        Path path = root.resolve(relativePath);
        Files.createDirectories(path.getParent());
        Files.writeString(path, content, UTF_8);
        LoadedFixture fixture =
                FixtureSelector.selectAndLoad(root, List.of(Path.of(relativePath))).getFirst();
        SafeFinding finding = SafeFindingFactory.create(fixture, "email", 0);
        ExactFingerprintWaiver waiver =
                ExactFingerprintWaiver.create(finding.fingerprint(), reason, expirySource);
        return ExactFingerprintWaiverEvaluator.evaluate(
                        List.of(finding), List.of(waiver), REFERENCE_DATE)
                .getFirst();
    }
}
