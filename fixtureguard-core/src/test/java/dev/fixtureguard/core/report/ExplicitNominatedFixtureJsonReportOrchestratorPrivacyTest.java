package dev.fixtureguard.core.report;

import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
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
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExplicitNominatedFixtureJsonReportOrchestratorPrivacyTest {
    private static final String RENDER_DESCRIPTOR =
            "(Ljava/nio/file/Path;Ljava/util/List;Ljava/util/Set;Ljava/util/List;"
                    + "Ljava/time/LocalDate;)[B";
    private static final String CREATE_REPORT_DESCRIPTOR =
            "(Ljava/nio/file/Path;Ljava/util/List;Ljava/util/Set;Ljava/util/List;"
                    + "Ljava/time/LocalDate;)"
                    + "Ldev/fixtureguard/core/report/CanonicalReportV1;";
    private static final String JSON_RENDER_DESCRIPTOR =
            "(Ldev/fixtureguard/core/report/CanonicalReportV1;)[B";
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void typeHasExactPackageClassConstructorMethodAndStateShape() throws Exception {
        Class<?> type = ExplicitNominatedFixtureJsonReportOrchestrator.class;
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
                List.of(Path.class, List.class, Set.class, List.class, LocalDate.class),
                List.of(render.getParameterTypes()));
        assertEquals(
                List.of(
                        "java.nio.file.Path",
                        "java.util.List<java.nio.file.Path>",
                        "java.util.Set<java.lang.String>",
                        "java.util.List<dev.fixtureguard.core.waiver.ExactFingerprintWaiver>",
                        "java.time.LocalDate"),
                Arrays.stream(render.getGenericParameterTypes())
                        .map(typeName -> typeName.getTypeName())
                        .toList());
        assertEquals(
                List.of(FixtureSelectionException.class),
                List.of(render.getExceptionTypes()));
    }

    @Test
    void bytecodeCallsReportThenRendererExactlyOnceAndDirectlyReturns() throws Exception {
        ClassFile classFile = readClassFile(classBytes());
        MethodCode code = classFile.method("render", RENDER_DESCRIPTOR);
        byte[] instructions = code.instructions();

        assertEquals(17, instructions.length);
        assertEquals(0x2a, unsigned(instructions[0]));
        assertEquals(0x2b, unsigned(instructions[1]));
        assertEquals(0x2c, unsigned(instructions[2]));
        assertEquals(0x2d, unsigned(instructions[3]));
        assertEquals(0x19, unsigned(instructions[4]));
        assertEquals(4, unsigned(instructions[5]));
        assertEquals(0xb8, unsigned(instructions[6]));
        assertEquals(0x3a, unsigned(instructions[9]));
        assertEquals(5, unsigned(instructions[10]));
        assertEquals(0x19, unsigned(instructions[11]));
        assertEquals(5, unsigned(instructions[12]));
        assertEquals(0xb8, unsigned(instructions[13]));
        assertEquals(0xb0, unsigned(instructions[16]));
        assertEquals(0, code.exceptionTableLength());

        MethodReference reportCreation =
                classFile.methodReference(constantPoolIndex(instructions, 7));
        MethodReference rendering =
                classFile.methodReference(constantPoolIndex(instructions, 14));
        assertEquals(
                new MethodReference(
                        "dev/fixtureguard/core/report/"
                                + "ExplicitNominatedFixtureReportOrchestrator",
                        "createReport",
                        CREATE_REPORT_DESCRIPTOR),
                reportCreation);
        assertEquals(
                new MethodReference(
                        "dev/fixtureguard/core/report/CanonicalReportV1JsonRenderer",
                        "render",
                        JSON_RENDER_DESCRIPTOR),
                rendering);
    }

    @Test
    void successfulBytesExposeOnlySafeModelDataPreserveFingerprintAndRemainSilent()
            throws Exception {
        String controlledContent = "controlled-fixture-marker-linden-743";
        String normalizedFragment = "alpha@fixture.dev";
        String controlledReason = "controlled-policy-marker-cypress-859";
        String expirySource = new String("2035-07-08");
        String referenceSource = new String("2030-02-03");
        Path root = repository();
        write(
                root,
                "fixtures/safe-item.txt",
                controlledContent + "\n" + normalizedFragment);
        List<Path> nominations = List.of(Path.of("fixtures/safe-item.txt"));
        CanonicalReportV1 source =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root,
                        nominations,
                        Set.of("email"),
                        List.of(),
                        LocalDate.parse(referenceSource));
        String fingerprint = source.findings().getFirst().fingerprint();
        ExactFingerprintWaiver waiver =
                ExactFingerprintWaiver.create(fingerprint, controlledReason, expirySource);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        byte[] output;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            output =
                    ExplicitNominatedFixtureJsonReportOrchestrator.render(
                            root,
                            nominations,
                            Set.of("email"),
                            List.of(waiver),
                            LocalDate.parse(referenceSource));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        String rendered = new String(output, UTF_8);
        assertTrue(rendered.contains("\"fingerprint\":\"" + fingerprint + "\""));
        assertEquals(1, occurrences(rendered, fingerprint));
        assertTrue(rendered.contains("\"waiverState\":\"active\""));
        assertTrue(rendered.endsWith("}\n"));
        for (String prohibited :
                List.of(
                        controlledContent,
                        normalizedFragment,
                        controlledReason,
                        expirySource,
                        referenceSource,
                        root.toAbsolutePath().toString(),
                        "\"reason\"",
                        "\"expiry\"",
                        "\"referenceDate\"",
                        "\"content\"",
                        "\"snippet\"",
                        "\"offset\"",
                        "\"length\"",
                        "\"secret\"",
                        "\"privateIdentifier\"",
                        "\"outcome\"",
                        "\"exit\"")) {
            assertFalse(rendered.contains(prohibited));
        }
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void delegatedAndRendererFailuresRemainExactInputIndependentAndSilent()
            throws Exception {
        String controlledContent = "controlled-failure-marker-cedar-421";
        String normalizedFragment = "alpha@fixture.dev";
        String controlledReason = "controlled-policy-marker-birch-615";
        String controlledPath = "controlled-path-marker-maple";
        String expirySource = new String("2035-09-10");
        String referenceSource = new String("2030-04-05");
        Path root = repository();
        Path invalid = root.resolve("fixtures/invalid.txt");
        Files.createDirectories(invalid.getParent());
        byte[] prefix = controlledContent.getBytes(UTF_8);
        byte[] invalidBytes = Arrays.copyOf(prefix, prefix.length + 2);
        invalidBytes[invalidBytes.length - 2] = (byte) 0xc3;
        invalidBytes[invalidBytes.length - 1] = (byte) 0x28;
        Files.write(invalid, invalidBytes);
        write(
                root,
                "fixtures/valid.txt",
                controlledContent + "\n" + normalizedFragment);
        List<Path> valid = List.of(Path.of("fixtures/valid.txt"));
        CanonicalReportV1 source =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, valid, Set.of("email"), List.of(), REFERENCE_DATE);
        String fingerprint = source.findings().getFirst().fingerprint();
        ExactFingerprintWaiver waiver =
                ExactFingerprintWaiver.create(fingerprint, controlledReason, expirySource);
        List<ExactFingerprintWaiver> containingNull = Arrays.asList(waiver, null);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        Throwable selectionFailure;
        Throwable detectorFailure;
        Throwable duplicateFailure;
        Throwable missingWaiversFailure;
        Throwable missingMemberFailure;
        Throwable missingReferenceFailure;
        Throwable unicodeFailure;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            selectionFailure =
                    assertThrows(
                            FixtureSelectionException.class,
                            () ->
                                    ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                            root,
                                            List.of(Path.of("fixtures/invalid.txt")),
                                            Set.of("email"),
                                            List.of(),
                                            LocalDate.parse(referenceSource)));
            detectorFailure =
                    assertThrows(
                            IllegalArgumentException.class,
                            () ->
                                    ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                            root, valid, Set.of("unsupported"), null, null));
            duplicateFailure =
                    assertThrows(
                            IllegalArgumentException.class,
                            () ->
                                    ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                            root,
                                            valid,
                                            Set.of("email"),
                                            List.of(waiver, waiver),
                                            REFERENCE_DATE));
            missingWaiversFailure =
                    assertThrows(
                            NullPointerException.class,
                            () ->
                                    ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                            root,
                                            valid,
                                            Set.of("email"),
                                            null,
                                            REFERENCE_DATE));
            missingMemberFailure =
                    assertThrows(
                            NullPointerException.class,
                            () ->
                                    ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                            root,
                                            valid,
                                            Set.of("email"),
                                            containingNull,
                                            REFERENCE_DATE));
            missingReferenceFailure =
                    assertThrows(
                            NullPointerException.class,
                            () ->
                                    ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                            root,
                                            valid,
                                            Set.of("email"),
                                            List.of(waiver),
                                            null));
            unicodeFailure =
                    assertThrows(
                            IllegalArgumentException.class,
                            () ->
                                    ExplicitNominatedFixtureJsonReportOrchestratorTest
                                            .renderDisplayPath(
                                                    temporaryDirectory,
                                                    controlledPath + "-\uD800.txt"));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertEquals(
                INVALID_UTF8,
                ((FixtureSelectionException) selectionFailure).error());
        assertEquals("unsupported detector ID", detectorFailure.getMessage());
        assertEquals("duplicate waiver fingerprint", duplicateFailure.getMessage());
        assertEquals("waivers are required", missingWaiversFailure.getMessage());
        assertEquals("waiver is required", missingMemberFailure.getMessage());
        assertEquals("reference date is required", missingReferenceFailure.getMessage());
        assertEquals("report contains invalid Unicode", unicodeFailure.getMessage());
        for (Throwable failure :
                List.of(
                        selectionFailure,
                        detectorFailure,
                        duplicateFailure,
                        missingWaiversFailure,
                        missingMemberFailure,
                        missingReferenceFailure,
                        unicodeFailure)) {
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
            for (String prohibited :
                    List.of(
                            controlledContent,
                            normalizedFragment,
                            controlledReason,
                            controlledPath,
                            expirySource,
                            referenceSource,
                            fingerprint,
                            root.toAbsolutePath().toString(),
                            temporaryDirectory.toAbsolutePath().toString())) {
                assertFalse(failure.toString().contains(prohibited));
            }
        }
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void ambientDefaultsDoNotChangeBytesAndBytecodeHasNoForbiddenDependencies()
            throws Exception {
        Path root = repository();
        write(root, "fixtures/item.txt", "alpha@fixture.dev");
        List<Path> nominations = List.of(Path.of("fixtures/item.txt"));
        byte[] baseline =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);
        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        String originalLineSeparator = System.getProperty("line.separator");
        String originalFileEncoding = System.getProperty("file.encoding");
        String propertyName = "fixtureguard.json-facade.synthetic";
        String originalSyntheticProperty = System.getProperty(propertyName);
        byte[] changedDefaults;
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            System.setProperty("line.separator", "\r\n");
            System.setProperty("file.encoding", "UTF-16");
            System.setProperty(propertyName, "controlled-property-marker");
            changedDefaults =
                    ExplicitNominatedFixtureJsonReportOrchestrator.render(
                            root,
                            nominations,
                            Set.of("email"),
                            List.of(),
                            REFERENCE_DATE);
        } finally {
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalTimeZone);
            restoreProperty("line.separator", originalLineSeparator);
            restoreProperty("file.encoding", originalFileEncoding);
            restoreProperty(propertyName, originalSyntheticProperty);
        }

        assertArrayEquals(baseline, changedDefaults);
        assertNotSame(baseline, changedDefaults);

        String bytecode = new String(classBytes(), ISO_8859_1).toLowerCase(Locale.ROOT);
        for (String forbidden :
                List.of(
                        "explicitnominatedfixturewaiverorchestrator",
                        "explicitnominatedfixtureorchestrator",
                        "explicitfixturebatchorchestrator",
                        "explicitdetectororchestrator",
                        "fixtureselector",
                        "safefindingfactory",
                        "exactfingerprintwaiverevaluator",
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
                        "dedup")) {
            assertFalse(bytecode.contains(forbidden.toLowerCase(Locale.ROOT)));
        }
    }

    private Path repository() throws IOException {
        return Files.createTempDirectory(temporaryDirectory, "repository-");
    }

    private static Path write(Path root, String relativePath, String content)
            throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, UTF_8);
    }

    private static byte[] classBytes() throws IOException {
        try (InputStream input =
                ExplicitNominatedFixtureJsonReportOrchestrator.class.getResourceAsStream(
                        "ExplicitNominatedFixtureJsonReportOrchestrator.class")) {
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

    private record MethodCode(byte[] instructions, int exceptionTableLength) {}

    private record ParsedMethod(String name, String descriptor, MethodCode code) {}

    private record MethodReference(String owner, String name, String descriptor) {}

    private record ClassInfo(int nameIndex) {}

    private record NameAndTypeInfo(int nameIndex, int descriptorIndex) {}

    private record MethodReferenceInfo(int classIndex, int nameAndTypeIndex) {}

    private record ClassFile(ConstantPool pool, List<ParsedMethod> methods) {
        MethodCode method(String name, String descriptor) {
            return methods.stream()
                    .filter(
                            method ->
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
                    case 7 -> entries[index] = new ClassInfo(input.readUnsignedShort());
                    case 8, 16, 19, 20 -> input.skipNBytes(2);
                    case 9, 11, 17, 18 -> input.skipNBytes(4);
                    case 10 ->
                            entries[index] =
                                    new MethodReferenceInfo(
                                            input.readUnsignedShort(),
                                            input.readUnsignedShort());
                    case 12 ->
                            entries[index] =
                                    new NameAndTypeInfo(
                                            input.readUnsignedShort(),
                                            input.readUnsignedShort());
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
