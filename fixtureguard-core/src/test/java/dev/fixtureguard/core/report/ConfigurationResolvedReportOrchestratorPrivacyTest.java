package dev.fixtureguard.core.report;

import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONFIGURATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_WAIVER;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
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

class ConfigurationResolvedReportOrchestratorPrivacyTest {
    private static final String CREATE_REPORT_DESCRIPTOR =
            "(Ljava/nio/file/Path;Ljava/time/LocalDate;)"
                    + "Ldev/fixtureguard/core/report/CanonicalReportV1;";
    private static final String RESOLVE_DESCRIPTOR =
            "(Ljava/nio/file/Path;)"
                    + "Ldev/fixtureguard/core/selection/ResolvedFixtureSelection;";
    private static final String LIST_DESCRIPTOR = "()Ljava/util/List;";
    private static final String SET_DESCRIPTOR = "()Ljava/util/Set;";
    private static final String FINDINGS_DESCRIPTOR =
            "(Ljava/util/List;Ljava/util/Set;)Ljava/util/List;";
    private static final String EVALUATE_DESCRIPTOR =
            "(Ljava/util/List;Ljava/util/List;Ljava/time/LocalDate;)"
                    + "Ljava/util/List;";
    private static final String CREATE_DESCRIPTOR =
            "(Ljava/util/List;)Ldev/fixtureguard/core/report/CanonicalReportV1;";
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void typeHasExactPackageClassConstructorMethodAndStateShape() {
        Class<?> type = ConfigurationResolvedReportOrchestrator.class;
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

        Method[] methods = type.getDeclaredMethods();
        assertEquals(1, methods.length);
        Method createReport = methods[0];
        assertEquals("createReport", createReport.getName());
        assertTrue(Modifier.isPublic(createReport.getModifiers()));
        assertTrue(Modifier.isStatic(createReport.getModifiers()));
        assertEquals(CanonicalReportV1.class, createReport.getReturnType());
        assertEquals(
                List.of(Path.class, LocalDate.class),
                List.of(createReport.getParameterTypes()));
        assertEquals(
                List.of(FixtureSelectionException.class),
                List.of(createReport.getExceptionTypes()));
    }

    @Test
    void bytecodeUsesOneResolvedValueForExactFourStageChainAndDirectReturn()
            throws Exception {
        ClassFile classFile = readClassFile(classBytes());
        MethodCode code = classFile.method("createReport", CREATE_REPORT_DESCRIPTOR);
        byte[] instructions = code.instructions();

        assertEquals(34, instructions.length);
        assertEquals(0, code.exceptionTableLength());
        assertEquals(0x2a, unsigned(instructions[0]));
        assertEquals(0xb8, unsigned(instructions[1]));
        assertEquals(0x4d, unsigned(instructions[4]));
        assertEquals(0x2c, unsigned(instructions[5]));
        assertEquals(0xb6, unsigned(instructions[6]));
        assertEquals(0x2c, unsigned(instructions[9]));
        assertEquals(0xb6, unsigned(instructions[10]));
        assertEquals(0xb8, unsigned(instructions[13]));
        assertEquals(0x4e, unsigned(instructions[16]));
        assertEquals(0x2d, unsigned(instructions[17]));
        assertEquals(0x2c, unsigned(instructions[18]));
        assertEquals(0xb6, unsigned(instructions[19]));
        assertEquals(0x2b, unsigned(instructions[22]));
        assertEquals(0xb8, unsigned(instructions[23]));
        assertEquals(0x3a, unsigned(instructions[26]));
        assertEquals(4, unsigned(instructions[27]));
        assertEquals(0x19, unsigned(instructions[28]));
        assertEquals(4, unsigned(instructions[29]));
        assertEquals(0xb8, unsigned(instructions[30]));
        assertEquals(0xb0, unsigned(instructions[33]));

        assertEquals(
                new MethodReference(
                        "dev/fixtureguard/core/selection/ResolvedFixtureSelector",
                        "resolveAndLoad",
                        RESOLVE_DESCRIPTOR),
                classFile.methodReference(constantPoolIndex(instructions, 2)));
        assertEquals(
                new MethodReference(
                        "dev/fixtureguard/core/selection/ResolvedFixtureSelection",
                        "fixtures",
                        LIST_DESCRIPTOR),
                classFile.methodReference(constantPoolIndex(instructions, 7)));
        assertEquals(
                new MethodReference(
                        "dev/fixtureguard/core/selection/ResolvedFixtureSelection",
                        "detectorIds",
                        SET_DESCRIPTOR),
                classFile.methodReference(constantPoolIndex(instructions, 11)));
        assertEquals(
                new MethodReference(
                        "dev/fixtureguard/core/detector/ExplicitFixtureBatchOrchestrator",
                        "createFindings",
                        FINDINGS_DESCRIPTOR),
                classFile.methodReference(constantPoolIndex(instructions, 14)));
        assertEquals(
                new MethodReference(
                        "dev/fixtureguard/core/selection/ResolvedFixtureSelection",
                        "waivers",
                        LIST_DESCRIPTOR),
                classFile.methodReference(constantPoolIndex(instructions, 20)));
        assertEquals(
                new MethodReference(
                        "dev/fixtureguard/core/waiver/ExactFingerprintWaiverEvaluator",
                        "evaluate",
                        EVALUATE_DESCRIPTOR),
                classFile.methodReference(constantPoolIndex(instructions, 24)));
        assertEquals(
                new MethodReference(
                        "dev/fixtureguard/core/report/CanonicalReportV1",
                        "create",
                        CREATE_DESCRIPTOR),
                classFile.methodReference(constantPoolIndex(instructions, 31)));
    }

    @Test
    void successfulReportContainsOnlySafeModelDataAndExecutionIsSilent()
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
        configuration = writeConfiguration(root, configurationMarker, true);
        Path finalConfiguration = configuration;

        CapturedSuccess captured = captureSuccess(
                () -> ConfigurationResolvedReportOrchestrator.createReport(
                        finalConfiguration, LocalDate.parse(referenceSource)));
        CanonicalReportV1 report = captured.report();

        assertEquals("fixtureguard.report.v1", report.schema());
        assertTrue(report.isClean());
        assertEquals(1, report.findings().size());
        assertSame(report.findings(), report.findings());
        EvaluatedFinding finding = report.findings().getFirst();
        assertEquals(fingerprint, finding.fingerprint());
        assertEquals(EvaluatedFinding.WaiverState.ACTIVE, finding.waiverState());
        assertThrows(
                UnsupportedOperationException.class,
                () -> report.findings().add(finding));
        String absoluteRoot = root.toAbsolutePath().toString();
        for (String surface : List.of(
                report.toString(),
                report.findings().toString(),
                finding.toString(),
                finding.detectorId(),
                finding.severity(),
                finding.repositoryRelativePath(),
                finding.fingerprint(),
                finding.waiverState().name(),
                finding.message(),
                captured.stdout(),
                captured.stderr())) {
            assertFalse(surface.contains(configurationMarker));
            assertFalse(surface.contains(contentMarker));
            assertFalse(surface.contains(normalizedMarker));
            assertFalse(surface.contains(reasonMarker));
            assertFalse(surface.contains(expirySource));
            assertFalse(surface.contains(referenceSource));
            assertFalse(surface.contains(absoluteRoot));
            assertFalse(surface.contains("fixtureguard.yml"));
            assertFalse(surface.contains("waivers.yml"));
        }
        assertTrue(captured.stdout().isEmpty());
        assertTrue(captured.stderr().isEmpty());
    }

    @Test
    void delegatedFailuresRetainFixedSafeShapeAndExecutionIsSilent()
            throws Exception {
        String configurationMarker = "controlled-failure-control-marker-birch-615";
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
                () -> ConfigurationResolvedReportOrchestrator.createReport(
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
                () -> ConfigurationResolvedReportOrchestrator.createReport(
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
                () -> ConfigurationResolvedReportOrchestrator.createReport(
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
                () -> ConfigurationResolvedReportOrchestrator.createReport(
                        missingReferenceConfiguration, null));
        assertEquals(
                "reference date is required",
                missingReferenceFailure.failure().getMessage());

        String absoluteTemporaryDirectory =
                temporaryDirectory.toAbsolutePath().toString();
        for (CapturedFailure captured : List.of(
                invalidControlFailure,
                invalidFixtureFailure,
                invalidWaiverFailure,
                missingReferenceFailure)) {
            Throwable failure = captured.failure();
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
            for (String surface : List.of(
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
    void ambientDefaultsDoNotChangeSemanticsAndBytecodeHasNoForbiddenSurface()
            throws Exception {
        Path root = repository();
        write(root, "fixtures/item.txt", "safe@fixture.dev");
        Path configuration =
                writeConfiguration(root, "controlled-ambient-marker-elm-208", false);
        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        CanonicalReportV1 first;
        CanonicalReportV1 second;
        try {
            Locale.setDefault(Locale.JAPAN);
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Auckland"));
            first = ConfigurationResolvedReportOrchestrator.createReport(
                    configuration, REFERENCE_DATE);
            Locale.setDefault(Locale.FRANCE);
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
            second = ConfigurationResolvedReportOrchestrator.createReport(
                    configuration, REFERENCE_DATE);
        } finally {
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalTimeZone);
        }

        assertReportsEqual(first, second);
        assertEquals("fixtures/item.txt", first.findings().getFirst().repositoryRelativePath());

        String bytecode = new String(classBytes(), ISO_8859_1);
        for (String forbidden : List.of(
                "dev/fixtureguard/core/selection/FixtureSelector",
                "ExplicitNominatedFixture",
                "ControlDocumentParser",
                "CanonicalReportV1JsonRenderer",
                "FingerprintV1",
                "SafeFindingFactory",
                "MessageDigest",
                "java/nio/file/Files",
                "java/nio/charset/",
                "java/io/File",
                "java/lang/System",
                "java/time/Clock",
                "java/time/Instant",
                "java/time/ZoneId",
                "java/util/Locale",
                "java/util/Random",
                "java/net/",
                "java/io/Print",
                "getenv",
                "getProperty",
                "currentTimeMillis",
                "nanoTime",
                "renderer",
                "destination",
                "completion",
                "exitMapping",
                "adapter",
                "retry",
                "fallback")) {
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

    private static CapturedSuccess captureSuccess(ThrowingReport operation)
            throws Exception {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        CanonicalReportV1 report;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            report = operation.run();
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        return new CapturedSuccess(
                report, stdout.toString(UTF_8), stderr.toString(UTF_8));
    }

    private static CapturedFailure captureFailure(
            Class<? extends Throwable> expectedType, ThrowingReport operation)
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

    private static void assertReportsEqual(
            CanonicalReportV1 expected, CanonicalReportV1 actual) {
        assertEquals(expected.schema(), actual.schema());
        assertEquals(expected.findings(), actual.findings());
        assertEquals(expected.isClean(), actual.isClean());
    }

    private static byte[] classBytes() throws IOException {
        try (InputStream input =
                ConfigurationResolvedReportOrchestrator.class.getResourceAsStream(
                        "ConfigurationResolvedReportOrchestrator.class")) {
            assertTrue(input != null);
            return input.readAllBytes();
        }
    }

    private static int unsigned(byte value) {
        return value & 0xff;
    }

    private static int constantPoolIndex(byte[] instructions, int offset) {
        return unsigned(instructions[offset]) << 8 | unsigned(instructions[offset + 1]);
    }

    private static ClassFile readClassFile(byte[] bytes) throws IOException {
        try (DataInputStream input =
                new DataInputStream(new ByteArrayInputStream(bytes))) {
            assertEquals(0xcafebabe, input.readInt());
            input.readUnsignedShort();
            input.readUnsignedShort();
            ConstantPool pool = ConstantPool.read(input);
            input.readUnsignedShort();
            input.readUnsignedShort();
            input.readUnsignedShort();
            skipInterfaces(input);
            skipMembers(input, pool);
            int methodCount = input.readUnsignedShort();
            List<ParsedMethod> methods = new java.util.ArrayList<>();
            for (int index = 0; index < methodCount; index++) {
                input.readUnsignedShort();
                String name = pool.utf8(input.readUnsignedShort());
                String descriptor = pool.utf8(input.readUnsignedShort());
                int attributeCount = input.readUnsignedShort();
                MethodCode code = null;
                for (int attribute = 0; attribute < attributeCount; attribute++) {
                    String attributeName = pool.utf8(input.readUnsignedShort());
                    byte[] data = input.readNBytes(input.readInt());
                    if ("Code".equals(attributeName)) {
                        code = readCode(data);
                    }
                }
                methods.add(new ParsedMethod(name, descriptor, code));
            }
            return new ClassFile(pool, List.copyOf(methods));
        }
    }

    private static MethodCode readCode(byte[] bytes) throws IOException {
        try (DataInputStream input =
                new DataInputStream(new ByteArrayInputStream(bytes))) {
            input.readUnsignedShort();
            input.readUnsignedShort();
            byte[] instructions = input.readNBytes(input.readInt());
            int exceptionTableLength = input.readUnsignedShort();
            input.skipNBytes((long) exceptionTableLength * 8L);
            int attributeCount = input.readUnsignedShort();
            for (int index = 0; index < attributeCount; index++) {
                input.readUnsignedShort();
                input.skipNBytes(Integer.toUnsignedLong(input.readInt()));
            }
            return new MethodCode(instructions, exceptionTableLength);
        }
    }

    private static void skipInterfaces(DataInputStream input) throws IOException {
        int interfaceCount = input.readUnsignedShort();
        input.skipNBytes((long) interfaceCount * 2L);
    }

    private static void skipMembers(DataInputStream input, ConstantPool pool)
            throws IOException {
        int memberCount = input.readUnsignedShort();
        for (int member = 0; member < memberCount; member++) {
            input.readUnsignedShort();
            pool.utf8(input.readUnsignedShort());
            pool.utf8(input.readUnsignedShort());
            int attributeCount = input.readUnsignedShort();
            for (int attribute = 0; attribute < attributeCount; attribute++) {
                pool.utf8(input.readUnsignedShort());
                input.skipNBytes(Integer.toUnsignedLong(input.readInt()));
            }
        }
    }

    @FunctionalInterface
    private interface ThrowingReport {
        CanonicalReportV1 run() throws Exception;
    }

    private record CapturedSuccess(
            CanonicalReportV1 report, String stdout, String stderr) {}

    private record CapturedFailure(
            Throwable failure, String stdout, String stderr) {}

    private record MethodCode(byte[] instructions, int exceptionTableLength) {}

    private record ParsedMethod(String name, String descriptor, MethodCode code) {}

    private record MethodReference(String owner, String name, String descriptor) {}

    private record ClassInfo(int nameIndex) {}

    private record NameAndTypeInfo(int nameIndex, int descriptorIndex) {}

    private record MethodReferenceInfo(int classIndex, int nameAndTypeIndex) {}

    private record ClassFile(ConstantPool pool, List<ParsedMethod> methods) {
        MethodCode method(String name, String descriptor) {
            return methods.stream()
                    .filter(method ->
                            method.name().equals(name)
                                    && method.descriptor().equals(descriptor))
                    .map(ParsedMethod::code)
                    .findFirst()
                    .orElseThrow();
        }

        MethodReference methodReference(int index) {
            return pool.methodReference(index);
        }
    }

    private record ConstantPool(Object[] entries) {
        static ConstantPool read(DataInputStream input) throws IOException {
            Object[] entries = new Object[input.readUnsignedShort()];
            for (int index = 1; index < entries.length; index++) {
                int tag = input.readUnsignedByte();
                switch (tag) {
                    case 1 -> entries[index] = input.readUTF();
                    case 3, 4 -> input.skipNBytes(4);
                    case 5, 6 -> {
                        input.skipNBytes(8);
                        index++;
                    }
                    case 7 -> entries[index] =
                            new ClassInfo(input.readUnsignedShort());
                    case 8, 16, 19, 20 -> input.skipNBytes(2);
                    case 9, 11, 17, 18 -> input.skipNBytes(4);
                    case 10 -> entries[index] = new MethodReferenceInfo(
                            input.readUnsignedShort(), input.readUnsignedShort());
                    case 12 -> entries[index] = new NameAndTypeInfo(
                            input.readUnsignedShort(), input.readUnsignedShort());
                    case 15 -> input.skipNBytes(3);
                    default -> throw new IOException("unsupported classfile constant");
                }
            }
            return new ConstantPool(entries);
        }

        String utf8(int index) {
            return (String) entries[index];
        }

        MethodReference methodReference(int index) {
            MethodReferenceInfo reference = (MethodReferenceInfo) entries[index];
            ClassInfo owner = (ClassInfo) entries[reference.classIndex()];
            NameAndTypeInfo nameAndType =
                    (NameAndTypeInfo) entries[reference.nameAndTypeIndex()];
            return new MethodReference(
                    utf8(owner.nameIndex()),
                    utf8(nameAndType.nameIndex()),
                    utf8(nameAndType.descriptorIndex()));
        }
    }
}
