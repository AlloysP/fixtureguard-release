package dev.fixtureguard.core.report;

import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONFIGURATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_WAIVER;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationResolvedTextReportOrchestratorPrivacyTest {
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void typeHasExactPackageClassConstructorMethodAndStateShape() throws Exception {
        Class<?> type = ConfigurationResolvedTextReportOrchestrator.class;
        assertEquals("dev.fixtureguard.core.report", type.getPackageName());
        assertEquals(Object.class, type.getSuperclass());
        assertEquals(0, type.getInterfaces().length);
        assertTrue(Modifier.isPublic(type.getModifiers()));
        assertTrue(Modifier.isFinal(type.getModifiers()));
        assertEquals(0, type.getDeclaredFields().length);
        assertEquals(0, type.getDeclaredClasses().length);

        Constructor<?>[] constructors = type.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertEquals(0, constructors[0].getParameterCount());
        assertEquals(0, constructors[0].getExceptionTypes().length);

        Method[] methods = type.getDeclaredMethods();
        assertEquals(1, methods.length);
        Method render = methods[0];
        assertEquals("render", render.getName());
        assertTrue(Modifier.isPublic(render.getModifiers()));
        assertTrue(Modifier.isStatic(render.getModifiers()));
        assertEquals(byte[].class, render.getReturnType());
        assertEquals(
                List.of(Path.class, LocalDate.class),
                List.of(render.getParameterTypes()));
        assertEquals(
                List.of(FixtureSelectionException.class),
                List.of(render.getExceptionTypes()));
    }

    @Test
    void successfulBytesExposeOnlySafeModelDataPreserveFingerprintAndRemainSilent()
            throws Exception {
        String configurationMarker = "controlled-configuration-marker-cedar-481";
        String contentMarker = "controlled-content-marker-maple-743";
        String normalizedMarker = "alpha@fixture.dev";
        String reasonMarker = "controlled-reason-marker-willow-859";
        String expirySource = new String("2026-05-01");
        String referenceSource = new String("2026-04-30");
        Path root = repository();
        write(
                root,
                "fixtures/item.txt",
                contentMarker + "\n" + normalizedMarker);
        Path configuration = writeConfiguration(
                root, configurationMarker, false);
        CanonicalReportV1 source =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        assertEquals(1, source.findings().size());
        String fingerprint = source.findings().getFirst().fingerprint();
        write(
                root,
                "policy/waivers.yml",
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "%s"
                    expiry: "%s"
                """
                        .formatted(fingerprint, reasonMarker, expirySource));
        Path finalConfiguration =
                writeConfiguration(root, configurationMarker, true);

        CapturedSuccess captured = captureSuccess(
                () -> ConfigurationResolvedTextReportOrchestrator.render(
                        finalConfiguration, LocalDate.parse(referenceSource)));
        byte[] output = captured.bytes();
        byte[] expected =
                CanonicalReportV1TextRenderer.render(
                        ConfigurationResolvedReportOrchestrator.createReport(
                                finalConfiguration,
                                LocalDate.parse(referenceSource)));
        String rendered = new String(output, UTF_8);

        assertArrayEquals(expected, output);
        assertTrue(rendered.startsWith("fixtureguard.text.v1 outcome=clean\n"));
        assertTrue(rendered.contains("fingerprint=\"" + fingerprint + "\""));
        assertEquals(1, occurrences(rendered, fingerprint));
        assertTrue(rendered.contains("waiverState=\"active\""));
        assertTrue(rendered.endsWith("candidate\"\n"));
        for (String prohibited :
                List.of(
                        configurationMarker,
                        contentMarker,
                        normalizedMarker,
                        reasonMarker,
                        expirySource,
                        referenceSource,
                        root.toAbsolutePath().toString(),
                        "fixtureguard.yml",
                        "waivers.yml",
                        "\"reason\"",
                        "\"expiry\"",
                        "\"referenceDate\"",
                        "\"content\"",
                        "\"snippet\"",
                        "\"offset\"",
                        "\"length\"",
                        "\"secret\"",
                        "\"privateIdentifier\"",
                        "exit=")) {
            assertFalse(rendered.contains(prohibited));
        }
        assertTrue(captured.stdout().isEmpty());
        assertTrue(captured.stderr().isEmpty());
    }

    @Test
    void delegatedFailuresRetainFixedSafeShapeAndExecutionIsSilent()
            throws Exception {
        String configurationMarker =
                "controlled-failure-control-marker-birch-615";
        String contentMarker = "controlled-failure-content-marker-cedar-421";
        String reasonMarker = "controlled-failure-reason-marker-saffron-296";
        String referenceSource = new String("2026-04-30");

        Path invalidControlRoot = repository();
        Path invalidControl = write(
                invalidControlRoot,
                "fixtureguard.yml",
                """
                schema: fixtureguard.config.v1
                paths: ["fixtures/item.txt"]
                unknown: "%s"
                """
                        .formatted(configurationMarker));
        CapturedFailure invalidControlFailure = captureFailure(
                FixtureSelectionException.class,
                () -> ConfigurationResolvedTextReportOrchestrator.render(
                        invalidControl, LocalDate.parse(referenceSource)));
        assertEquals(
                INVALID_CONFIGURATION,
                ((FixtureSelectionException) invalidControlFailure.failure()).error());

        Path invalidFixtureRoot = repository();
        Path invalidFixtureConfiguration =
                writeConfiguration(invalidFixtureRoot, configurationMarker, false);
        Path invalidFixture = invalidFixtureRoot.resolve("fixtures/item.txt");
        Files.createDirectories(invalidFixture.getParent());
        byte[] prefix = contentMarker.getBytes(UTF_8);
        byte[] invalidBytes = Arrays.copyOf(prefix, prefix.length + 2);
        invalidBytes[invalidBytes.length - 2] = (byte) 0xc3;
        invalidBytes[invalidBytes.length - 1] = (byte) 0x28;
        Files.write(invalidFixture, invalidBytes);
        CapturedFailure invalidFixtureFailure = captureFailure(
                FixtureSelectionException.class,
                () -> ConfigurationResolvedTextReportOrchestrator.render(
                        invalidFixtureConfiguration, LocalDate.parse(referenceSource)));
        assertEquals(
                INVALID_UTF8,
                ((FixtureSelectionException) invalidFixtureFailure.failure()).error());

        Path invalidWaiverRoot = repository();
        write(invalidWaiverRoot, "fixtures/item.txt", "placeholder only");
        Path invalidWaiverConfiguration =
                writeConfiguration(invalidWaiverRoot, configurationMarker, true);
        String duplicateFingerprint = "fgfp1:" + "4".repeat(64);
        write(
                invalidWaiverRoot,
                "policy/waivers.yml",
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "%s"
                    expiry: "2026-05-01"
                  - fingerprint: "%s"
                    reason: "%s"
                    expiry: "2027-05-01"
                """
                        .formatted(
                                duplicateFingerprint,
                                reasonMarker,
                                duplicateFingerprint,
                                reasonMarker));
        CapturedFailure invalidWaiverFailure = captureFailure(
                FixtureSelectionException.class,
                () -> ConfigurationResolvedTextReportOrchestrator.render(
                        invalidWaiverConfiguration, LocalDate.parse(referenceSource)));
        assertEquals(
                INVALID_WAIVER,
                ((FixtureSelectionException) invalidWaiverFailure.failure()).error());

        Path missingReferenceRoot = repository();
        write(missingReferenceRoot, "fixtures/item.txt", "placeholder only");
        Path missingReferenceConfiguration =
                writeConfiguration(missingReferenceRoot, configurationMarker, false);
        CapturedFailure missingReferenceFailure = captureFailure(
                NullPointerException.class,
                () -> ConfigurationResolvedTextReportOrchestrator.render(
                        missingReferenceConfiguration, null));
        assertEquals(
                "reference date is required",
                missingReferenceFailure.failure().getMessage());

        String absoluteTemporaryDirectory =
                temporaryDirectory.toAbsolutePath().toString();
        for (CapturedFailure captured :
                List.of(
                        invalidControlFailure,
                        invalidFixtureFailure,
                        invalidWaiverFailure,
                        missingReferenceFailure)) {
            Throwable failure = captured.failure();
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
            for (String surface :
                    List.of(
                            failure.getMessage(),
                            failure.toString(),
                            captured.stdout(),
                            captured.stderr())) {
                assertFalse(surface.contains(configurationMarker));
                assertFalse(surface.contains(contentMarker));
                assertFalse(surface.contains(reasonMarker));
                assertFalse(surface.contains(referenceSource));
                assertFalse(surface.contains(duplicateFingerprint));
                assertFalse(surface.contains(absoluteTemporaryDirectory));
            }
            assertTrue(captured.stdout().isEmpty());
            assertTrue(captured.stderr().isEmpty());
        }
    }

    @Test
    void ambientDefaultsDoNotChangeBytesAndBytecodeHasNoForbiddenDependencies()
            throws Exception {
        Path root = repository();
        write(root, "fixtures/item.txt", "safe@fixture.dev");
        Path configuration =
                writeConfiguration(root, "controlled-ambient-marker-elm-208", false);
        byte[] baseline =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);
        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        String originalLineSeparator = System.getProperty("line.separator");
        String originalFileEncoding = System.getProperty("file.encoding");
        String propertyName = "fixtureguard.configuration-text-facade.synthetic";
        String originalSyntheticProperty = System.getProperty(propertyName);
        byte[] changedDefaults;
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            System.setProperty("line.separator", "\r\n");
            System.setProperty("file.encoding", "UTF-16");
            System.setProperty(propertyName, "controlled-property-marker");
            changedDefaults =
                    ConfigurationResolvedTextReportOrchestrator.render(
                            configuration, REFERENCE_DATE);
        } finally {
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalTimeZone);
            restoreProperty("line.separator", originalLineSeparator);
            restoreProperty("file.encoding", originalFileEncoding);
            restoreProperty(propertyName, originalSyntheticProperty);
        }

        assertArrayEquals(baseline, changedDefaults);
        assertNotSame(baseline, changedDefaults);

        String bytecode =
                new String(classBytes(), ISO_8859_1).toLowerCase(Locale.ROOT);
        for (String forbidden :
                List.of(
                        "resolvedfixtureselector",
                        "explicitfixturebatchorchestrator",
                        "exactfingerprintwaiverevaluator",
                        "explicitnominatedfixture",
                        "controldocumentparser",
                        "safefindingfactory",
                        "fingerprintv1",
                        "messagedigest",
                        "java/nio/file/files",
                        "java/nio/charset",
                        "standardcharsets",
                        "getbytes",
                        "stringbuilder",
                        "java/io/",
                        "java/net/",
                        "java/time/clock",
                        "java/time/instant",
                        "java/time/zoneid",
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
                        "arraycopy",
                        "copyof",
                        "clone",
                        "bytebuffer",
                        "bytearray",
                        "base64",
                        "writer",
                        "outputstream",
                        "filesystem",
                        "socket",
                        "logger",
                        "objectmapper",
                        "jackson",
                        "gson",
                        "jsonb",
                        "serializer",
                        "sort",
                        "distinct",
                        "dedup",
                        "destination",
                        "completion",
                        "exitmapping",
                        "adapter",
                        "picocli",
                        "maven",
                        "release",
                        "publication",
                        "readiness")) {
            assertFalse(bytecode.contains(forbidden));
        }
    }

    private Path repository() throws IOException {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        assumeSecureCapabilities(root);
        return root;
    }

    private static Path writeConfiguration(
            Path root, String marker, boolean withWaiver)
            throws IOException {
        String waiver =
                withWaiver ? "waiverFile: \"policy/waivers.yml\"\n" : "";
        return write(
                root,
                "fixtureguard.yml",
                """
                # %s
                schema: fixtureguard.config.v1
                paths: ["fixtures/item.txt"]
                detectors: ["email"]
                %s"""
                        .formatted(marker, waiver));
    }

    private static Path write(Path root, String relativePath, String content)
            throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, UTF_8);
    }

    private static void assumeSecureCapabilities(Path root) throws IOException {
        BasicFileAttributes attributes = Files.readAttributes(
                root, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        assumeTrue(attributes.fileKey() != null);
        try (DirectoryStream<Path> directory = Files.newDirectoryStream(root)) {
            assumeTrue(directory instanceof SecureDirectoryStream<?>);
        }
    }

    private static CapturedSuccess captureSuccess(ThrowingBytes operation)
            throws Exception {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        byte[] bytes;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            bytes = operation.run();
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        return new CapturedSuccess(
                bytes, stdout.toString(UTF_8), stderr.toString(UTF_8));
    }

    private static CapturedFailure captureFailure(
            Class<? extends Throwable> expectedType, ThrowingBytes operation)
            throws Exception {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        Throwable failure;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            failure = assertThrows(expectedType, operation::run);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        return new CapturedFailure(
                failure, stdout.toString(UTF_8), stderr.toString(UTF_8));
    }

    private static byte[] classBytes() throws IOException {
        try (InputStream input =
                ConfigurationResolvedTextReportOrchestrator.class.getResourceAsStream(
                        "ConfigurationResolvedTextReportOrchestrator.class")) {
            assertTrue(input != null);
            return input.readAllBytes();
        }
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

    private static void restoreProperty(String name, String value) {
        if (value == null) {
            System.clearProperty(name);
        } else {
            System.setProperty(name, value);
        }
    }

    @FunctionalInterface
    private interface ThrowingBytes {
        byte[] run() throws Exception;
    }

    private record CapturedSuccess(byte[] bytes, String stdout, String stderr) {}

    private record CapturedFailure(
            Throwable failure, String stdout, String stderr) {}

}
