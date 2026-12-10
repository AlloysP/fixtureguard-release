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
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CanonicalReportV1JsonRendererPrivacyTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void typeHasExactPackageClassConstructorMethodAndStateShape() throws Exception {
        Class<?> renderer = CanonicalReportV1JsonRenderer.class;

        assertEquals("dev.fixtureguard.core.report", renderer.getPackageName());
        assertTrue(Modifier.isPublic(renderer.getModifiers()));
        assertTrue(Modifier.isFinal(renderer.getModifiers()));
        assertEquals(Object.class, renderer.getSuperclass());
        assertEquals(0, renderer.getInterfaces().length);
        assertEquals(0, renderer.getDeclaredClasses().length);
        assertEquals(0, renderer.getDeclaredFields().length);

        Constructor<?>[] constructors = renderer.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertEquals(0, constructors[0].getParameterCount());
        assertEquals(0, constructors[0].getExceptionTypes().length);

        List<Method> publicMethods = Arrays.stream(renderer.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toList();
        assertEquals(1, publicMethods.size());
        assertEquals(Set.of("render"), publicMethods.stream()
                .map(Method::getName)
                .collect(Collectors.toSet()));

        Method render = renderer.getDeclaredMethod("render", CanonicalReportV1.class);
        assertTrue(Modifier.isPublic(render.getModifiers()));
        assertTrue(Modifier.isStatic(render.getModifiers()));
        assertEquals(byte[].class, render.getReturnType());
        assertEquals(List.of(CanonicalReportV1.class), List.of(render.getParameterTypes()));
        assertEquals(0, render.getExceptionTypes().length);
    }

    @Test
    void emitsOnlySafeModelFieldsAndPreservesFingerprintBytes() throws Exception {
        String controlledContent = "controlled-fixture-marker-linden";
        String controlledReason = "controlled-policy-marker-cypress";
        String expirySource = new String("2035-07-08");
        String referenceSource = new String("2030-02-03");
        EvaluatedFinding finding = finding(
                "fixtures/safe-item.txt",
                controlledContent,
                controlledReason,
                expirySource,
                referenceSource);
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(finding));
        List<EvaluatedFinding> retained = report.findings();

        byte[] output = CanonicalReportV1JsonRenderer.render(report);
        String rendered = new String(output, UTF_8);

        assertTrue(rendered.contains(
                "\"fingerprint\":\"" + finding.fingerprint() + "\""));
        assertEquals(1, occurrences(rendered, finding.fingerprint()));
        assertSame(retained, report.findings());
        assertSame(finding, report.findings().getFirst());
        for (String prohibited : List.of(
                controlledContent,
                controlledReason,
                expirySource,
                referenceSource,
                temporaryDirectory.toAbsolutePath().toString(),
                "\"reason\"",
                "\"expiry\"",
                "\"referenceDate\"",
                "\"content\"",
                "\"offset\"",
                "\"length\"",
                "\"count\"",
                "\"outcome\"",
                "\"metadata\"",
                "\"version\"",
                "\"invocation\"")) {
            assertFalse(rendered.contains(prohibited));
        }
    }

    @Test
    void failuresAreFixedInputIndependentAndRenderingIsSilent() throws Exception {
        String controlledContent = "controlled-fixture-marker-maple";
        String controlledReason = "controlled-policy-marker-elm";
        String expirySource = new String("2035-09-10");
        String referenceSource = new String("2030-04-05");
        EvaluatedFinding safeFinding = finding(
                "a-safe-output.txt",
                controlledContent,
                controlledReason,
                expirySource,
                referenceSource);
        CanonicalReportV1 safeReport = CanonicalReportV1.create(List.of(safeFinding));
        String controlledPathMarker = "controlled-path-marker-cedar";
        EvaluatedFinding malformed =
                CanonicalReportV1JsonRendererTest.createDisplayPathFinding(
                        temporaryDirectory,
                        controlledPathMarker + "-\uD800.txt",
                        EvaluatedFinding.WaiverState.UNWAIVED);
        CanonicalReportV1 report =
                CanonicalReportV1.create(List.of(safeFinding, malformed));
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        NullPointerException nullFailure;
        IllegalArgumentException unicodeFailure;
        byte[] rendered;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            rendered = CanonicalReportV1JsonRenderer.render(safeReport);
            nullFailure = assertThrows(
                    NullPointerException.class,
                    () -> CanonicalReportV1JsonRenderer.render(null));
            unicodeFailure = assertThrows(
                    IllegalArgumentException.class,
                    () -> CanonicalReportV1JsonRenderer.render(report));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertFailure(nullFailure, "report is required");
        assertFailure(unicodeFailure, "report contains invalid Unicode");
        List<String> surfaces = List.of(
                new String(rendered, UTF_8),
                nullFailure.toString(),
                unicodeFailure.toString(),
                stdout.toString(UTF_8),
                stderr.toString(UTF_8));
        for (String surface : surfaces) {
            for (String prohibited : List.of(
                    controlledContent,
                    controlledReason,
                    expirySource,
                    referenceSource,
                    controlledPathMarker,
                    malformed.fingerprint(),
                    malformed.waiverState().name(),
                    temporaryDirectory.toAbsolutePath().toString())) {
                assertFalse(surface.contains(prohibited));
            }
        }
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void bytecodeHasNoPrivateInputRecomputeOutputOrAmbientDependencySurface()
            throws Exception {
        try (InputStream input = CanonicalReportV1JsonRenderer.class.getResourceAsStream(
                "CanonicalReportV1JsonRenderer.class")) {
            assertNotNull(input);
            String bytecode =
                    new String(input.readAllBytes(), ISO_8859_1).toLowerCase(Locale.ROOT);
            for (String forbidden : List.of(
                    "java/io/",
                    "java/nio/file/",
                    "java/net/",
                    "java/time/",
                    "java/text/",
                    "java/lang/reflect",
                    "java/lang/system",
                    "java/util/locale",
                    "java/util/timezone",
                    "java/util/random",
                    "getenv",
                    "getproperty",
                    "currenttimemillis",
                    "nanotime",
                    "line.separator",
                    "file.encoding",
                    "writer",
                    "outputstream",
                    "filesystem",
                    "socket",
                    "logger",
                    "objectmapper",
                    "jackson",
                    "gson",
                    "jsonb",
                    "jsonobject",
                    "serializer",
                    "fingerprintv1",
                    "safefindingfactory",
                    "fixtureselector",
                    "exactfingerprintwaiverevaluator",
                    "sort",
                    "distinct",
                    "dedup",
                    "tolowercase",
                    "ordinal")) {
                assertFalse(bytecode.contains(forbidden));
            }
        }
    }

    private EvaluatedFinding finding(
            String relativePath,
            String content,
            String reason,
            String expirySource,
            String referenceSource)
            throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        Path path = root.resolve(relativePath);
        Files.createDirectories(path.getParent());
        Files.writeString(path, content, UTF_8);
        LoadedFixture fixture =
                FixtureSelector.selectAndLoad(root, List.of(Path.of(relativePath))).getFirst();
        SafeFinding safeFinding = SafeFindingFactory.create(fixture, "email", 0);
        ExactFingerprintWaiver waiver =
                ExactFingerprintWaiver.create(safeFinding.fingerprint(), reason, expirySource);
        return ExactFingerprintWaiverEvaluator.evaluate(
                        List.of(safeFinding),
                        List.of(waiver),
                        LocalDate.parse(referenceSource))
                .getFirst();
    }

    private static int occurrences(String value, String target) {
        int count = 0;
        int index = 0;
        while ((index = value.indexOf(target, index)) >= 0) {
            count++;
            index += target.length();
        }
        return count;
    }

    private static void assertFailure(RuntimeException failure, String message) {
        assertEquals(message, failure.getMessage());
        assertEquals(null, failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }
}
