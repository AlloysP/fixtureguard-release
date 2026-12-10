package dev.fixtureguard.core.report;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CanonicalReportV1TextRendererPrivacyTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void typeHasExactPackageClassConstructorMethodAndStateShape() throws Exception {
        Class<?> renderer = CanonicalReportV1TextRenderer.class;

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
        assertEquals(
                Set.of("render"),
                publicMethods.stream().map(Method::getName).collect(Collectors.toSet()));

        Method render = renderer.getDeclaredMethod("render", CanonicalReportV1.class);
        assertTrue(Modifier.isPublic(render.getModifiers()));
        assertTrue(Modifier.isStatic(render.getModifiers()));
        assertEquals(byte[].class, render.getReturnType());
        assertEquals(List.of(CanonicalReportV1.class), List.of(render.getParameterTypes()));
        assertEquals(0, render.getExceptionTypes().length);
    }

    @Test
    void successfulOutputContainsOnlyCanonicalSafeFieldsAndPreservesJsonAndFingerprint()
            throws Exception {
        String controlledContent = "controlled-fixture-marker-linden-741";
        String controlledReason = "controlled-policy-marker-cypress-853";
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
        byte[] jsonBefore = CanonicalReportV1JsonRenderer.render(report);

        byte[] output = CanonicalReportV1TextRenderer.render(report);
        byte[] jsonAfter = CanonicalReportV1JsonRenderer.render(report);
        String rendered = new String(output, UTF_8);
        String expected = "fixtureguard.text.v1 outcome=clean\n"
                + "finding detectorId=\""
                + finding.detectorId()
                + "\" severity=\""
                + finding.severity()
                + "\" path=\""
                + finding.repositoryRelativePath()
                + "\" line="
                + finding.line()
                + " column="
                + finding.column()
                + " fingerprint=\""
                + finding.fingerprint()
                + "\" waiverState=\"active\" message=\""
                + finding.message()
                + "\"\n";

        assertArrayEquals(expected.getBytes(UTF_8), output);
        assertArrayEquals(jsonBefore, jsonAfter);
        assertEquals(1, occurrences(rendered, "fixtureguard.text.v1"));
        assertEquals(1, occurrences(rendered, finding.fingerprint()));
        assertEquals(
                1,
                occurrences(new String(jsonAfter, UTF_8), finding.fingerprint()));
        assertSame(retained, report.findings());
        assertSame(finding, report.findings().getFirst());
        for (String surface : List.of(rendered, new String(jsonAfter, UTF_8))) {
            for (String prohibited : List.of(
                    controlledContent,
                    controlledReason,
                    expirySource,
                    referenceSource,
                    temporaryDirectory.toAbsolutePath().toString())) {
                assertFalse(surface.contains(prohibited));
            }
        }
    }

    @Test
    void failuresAreFixedInputIndependentAtomicAndSilent() throws Exception {
        String controlledContent = "controlled-fixture-marker-maple-419";
        String controlledReason = "controlled-policy-marker-elm-617";
        String expirySource = new String("2035-09-10");
        String referenceSource = new String("2030-04-05");
        EvaluatedFinding safeFinding = finding(
                "a-safe-output.txt",
                controlledContent,
                controlledReason,
                expirySource,
                referenceSource);
        CanonicalReportV1 safeReport = CanonicalReportV1.create(List.of(safeFinding));
        String controlledPathMarker = "controlled-path-marker-cedar-293";
        List<String> malformedFragments = List.of(
                String.valueOf((char) 0xd800),
                String.valueOf((char) 0xdc00),
                new String(new char[] {(char) 0xd800, 'x', (char) 0xdc00}));
        List<CanonicalReportV1> malformedReports = new ArrayList<>();
        List<String> malformedFingerprints = new ArrayList<>();
        for (int index = 0; index < malformedFragments.size(); index++) {
            EvaluatedFinding malformed =
                    CanonicalReportV1JsonRendererTest.createDisplayPathFinding(
                            temporaryDirectory,
                            controlledPathMarker
                                    + "-"
                                    + index
                                    + "-"
                                    + malformedFragments.get(index)
                                    + ".txt",
                            EvaluatedFinding.WaiverState.UNWAIVED);
            malformedReports.add(CanonicalReportV1.create(List.of(safeFinding, malformed)));
            malformedFingerprints.add(malformed.fingerprint());
        }
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        NullPointerException nullFailure;
        List<IllegalArgumentException> unicodeFailures = new ArrayList<>();
        byte[] successfulOutput;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            successfulOutput = CanonicalReportV1TextRenderer.render(safeReport);
            nullFailure = assertThrows(
                    NullPointerException.class,
                    () -> CanonicalReportV1TextRenderer.render(null));
            for (CanonicalReportV1 malformedReport : malformedReports) {
                unicodeFailures.add(assertThrows(
                        IllegalArgumentException.class,
                        () -> CanonicalReportV1TextRenderer.render(malformedReport)));
            }
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertFailure(nullFailure, "report is required");
        for (IllegalArgumentException failure : unicodeFailures) {
            assertFailure(failure, "report contains invalid Unicode");
        }
        List<String> surfaces = new ArrayList<>();
        surfaces.add(new String(successfulOutput, UTF_8));
        surfaces.add(nullFailure.toString());
        surfaces.addAll(
                unicodeFailures.stream().map(Throwable::toString).toList());
        surfaces.add(stdout.toString(UTF_8));
        surfaces.add(stderr.toString(UTF_8));
        List<String> prohibited = new ArrayList<>(List.of(
                controlledContent,
                controlledReason,
                expirySource,
                referenceSource,
                controlledPathMarker,
                temporaryDirectory.toAbsolutePath().toString()));
        prohibited.addAll(malformedFingerprints);
        for (String surface : surfaces) {
            for (String value : prohibited) {
                assertFalse(surface.contains(value));
            }
        }
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void renderingIsFreshDeterministicSilentAndRetainsNoState() throws Exception {
        EvaluatedFinding finding = finding(
                "fixtures/repeatable.txt",
                "controlled-fixture-marker-birch-503",
                "controlled-policy-marker-ash-197",
                "2035-11-12",
                "2030-06-07");
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(finding));
        List<EvaluatedFinding> retained = report.findings();
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        byte[] first;
        byte[] second;
        byte[] afterMutation;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            first = CanonicalReportV1TextRenderer.render(report);
            second = CanonicalReportV1TextRenderer.render(report);
            first[0] = '!';
            afterMutation = CanonicalReportV1TextRenderer.render(report);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertArrayEquals(second, afterMutation);
        assertNotSame(first, second);
        assertNotSame(first, afterMutation);
        assertNotSame(second, afterMutation);
        assertSame(retained, report.findings());
        assertSame(finding, report.findings().getFirst());
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
        assertEquals(0, CanonicalReportV1TextRenderer.class.getDeclaredFields().length);
    }

    @Test
    void bytecodeHasNoPrivateInputRecomputeOutputAmbientOrAdapterSurface()
            throws Exception {
        try (InputStream input = CanonicalReportV1TextRenderer.class.getResourceAsStream(
                "CanonicalReportV1TextRenderer.class")) {
            assertNotNull(input);
            String bytecode =
                    new String(input.readAllBytes(), ISO_8859_1).toLowerCase(Locale.ROOT);
            for (String forbidden : List.of(
                    "java/io/",
                    "java/nio/file/",
                    "java/net/",
                    "java/time/",
                    "java/text/",
                    "java/security/",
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
                    "filesystem",
                    "socket",
                    "writer",
                    "outputstream",
                    "printstream",
                    "console",
                    "logger",
                    "logging",
                    "slf4j",
                    "log4j",
                    "sort",
                    "distinct",
                    "dedup",
                    "filter",
                    "comparator",
                    "create",
                    "clone",
                    "copyof",
                    "arraycopy",
                    "canonicalreportv1jsonrenderer",
                    "fingerprintv1",
                    "messagedigest",
                    "digest",
                    "safefindingfactory",
                    "fixtureselector",
                    "exactfingerprintwaiverevaluator",
                    "configurationresolved",
                    "explicitnominated",
                    "orchestrator",
                    "destination",
                    "completion",
                    "exitmapping",
                    "adapter",
                    "picocli",
                    "fixtureguard/cli",
                    "fixtureguard/maven",
                    "org/apache/maven",
                    "sarif",
                    "ordinal",
                    "tolowercase",
                    "normaliz")) {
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
