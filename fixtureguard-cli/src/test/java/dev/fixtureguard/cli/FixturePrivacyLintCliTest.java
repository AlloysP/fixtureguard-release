package dev.fixtureguard.cli;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;

public final class FixturePrivacyLintCliTest {
    public void testLaunchClassHasExactlyOnePublicMainMethod()
            throws Exception {
        Class<FixturePrivacyLintCli> type = FixturePrivacyLintCli.class;
        CliTestSupport.assertTrue(
                Modifier.isPublic(type.getModifiers()),
                "launch class must be public");
        CliTestSupport.assertTrue(
                Modifier.isFinal(type.getModifiers()),
                "launch class must be final");
        CliTestSupport.assertEquals(
                0, type.getDeclaredFields().length, "launch class retained state");
        CliTestSupport.assertEquals(
                0,
                type.getDeclaredClasses().length,
                "launch class exposed nested types");

        Constructor<?>[] constructors = type.getDeclaredConstructors();
        CliTestSupport.assertEquals(
                1, constructors.length, "launch constructor inventory changed");
        CliTestSupport.assertTrue(
                Modifier.isPrivate(constructors[0].getModifiers()),
                "launch constructor must be private");
        CliTestSupport.assertEquals(
                0,
                constructors[0].getParameterCount(),
                "launch constructor gained parameters");

        Method[] methods = type.getDeclaredMethods();
        CliTestSupport.assertEquals(
                1, methods.length, "launch method inventory changed");
        Method main = methods[0];
        CliTestSupport.assertEquals(
                "main", main.getName(), "launch method name changed");
        CliTestSupport.assertTrue(
                Modifier.isPublic(main.getModifiers()),
                "launch method must be public");
        CliTestSupport.assertTrue(
                Modifier.isStatic(main.getModifiers()),
                "launch method must be static");
        CliTestSupport.assertEquals(
                void.class, main.getReturnType(), "launch return type changed");
        CliTestSupport.assertEquals(
                1, main.getParameterCount(), "launch parameter count changed");
        CliTestSupport.assertEquals(
                String[].class,
                main.getParameterTypes()[0],
                "launch parameter type changed");
        CliTestSupport.assertEquals(
                0,
                main.getExceptionTypes().length,
                "launch method exposed checked failures");
    }

    public void testMainBindsDescriptorsCoordinatesAndExitsExactlyOnce()
            throws Exception {
        ParsedClass classFile = parseClass(classBytes(FixturePrivacyLintCli.class));
        MethodCode main =
                classFile.method("main", "([Ljava/lang/String;)V");
        byte[] instructions = main.instructions();

        CliTestSupport.assertEquals(
                48, instructions.length, "launch instruction count changed");
        assertOpcode(instructions, 0, 0xbb);
        assertOpcode(instructions, 3, 0x59);
        assertOpcode(instructions, 4, 0xbb);
        assertOpcode(instructions, 7, 0x59);
        assertOpcode(instructions, 8, 0xb2);
        assertOpcode(instructions, 11, 0xb7);
        assertOpcode(instructions, 14, 0xb7);
        assertOpcode(instructions, 17, 0x4c);
        assertOpcode(instructions, 18, 0xbb);
        assertOpcode(instructions, 21, 0x59);
        assertOpcode(instructions, 22, 0xbb);
        assertOpcode(instructions, 25, 0x59);
        assertOpcode(instructions, 26, 0xb2);
        assertOpcode(instructions, 29, 0xb7);
        assertOpcode(instructions, 32, 0xb7);
        assertOpcode(instructions, 35, 0x4d);
        assertOpcode(instructions, 36, 0x2a);
        assertOpcode(instructions, 37, 0x2b);
        assertOpcode(instructions, 38, 0x2c);
        assertOpcode(instructions, 39, 0xb8);
        assertOpcode(instructions, 42, 0x3e);
        assertOpcode(instructions, 43, 0x1d);
        assertOpcode(instructions, 44, 0xb8);
        assertOpcode(instructions, 47, 0xb1);
        CliTestSupport.assertEquals(
                0, main.exceptionTableLength(), "launch catches a failure");

        CliTestSupport.assertEquals(
                new MethodReference(
                        "dev/fixtureguard/cli/"
                                + "CallerSuppliedInvocationCoordinator",
                        "coordinate",
                        "([Ljava/lang/String;"
                                + "Ldev/fixtureguard/cli/"
                                + "RuntimeOutputTransport$ByteChannel;"
                                + "Ldev/fixtureguard/cli/"
                                + "RuntimeOutputTransport$ByteChannel;)I"),
                classFile.methodReference(
                        constantPoolIndex(instructions, 40)),
                "launch coordination call changed");
        CliTestSupport.assertEquals(
                new MethodReference(
                        "java/lang/System", "exit", "(I)V"),
                classFile.methodReference(
                        constantPoolIndex(instructions, 45)),
                "launch final exit application changed");
    }

    public void testLaunchUsesFileDescriptorsWithoutPrintStreamsOrSemantics()
            throws Exception {
        String bytecode =
                new String(
                        classBytes(FixturePrivacyLintCli.class),
                        StandardCharsets.ISO_8859_1);

        for (String required : new String[] {
            "java/io/FileDescriptor",
            "out",
            "err",
            "java/io/FileOutputStream",
            "dev/fixtureguard/cli/OutputStreamByteChannel",
            "CallerSuppliedInvocationCoordinator",
            "java/lang/System",
            "exit"
        }) {
            CliTestSupport.assertTrue(
                    bytecode.contains(required),
                    "launch lost required process binding");
        }
        for (String forbidden : new String[] {
            "java/io/PrintStream",
            "java/lang/System.out",
            "java/lang/System.err",
            "Runtime.halt",
            "VersionOutputV1Renderer",
            "ConfigurationResolvedCheckOutcomePlanner",
            "ConfigurationResolvedReportOrchestrator",
            "CanonicalReportV1",
            "DiagnosticV1",
            "Path.of",
            "Clock.systemUTC",
            "getMessage",
            "getCause",
            "getSuppressed",
            "getStackTrace",
            "printStackTrace",
            "Logger",
            "shutdown",
            "close"
        }) {
            CliTestSupport.assertFalse(
                    bytecode.contains(forbidden),
                    "launch contains forbidden semantic or failure behavior");
        }
    }

    public void testNoOtherProductionClassDeclaresMain() {
        Class<?>[] productionTypes = {
            ArtifactVersionResourceLoader.class,
            CallerSuppliedInvocationCoordinator.class,
            ConfigurationResolvedCheckOutcome.class,
            ConfigurationResolvedCheckOutcomePlanner.class,
            DiagnosticCategoryV1.class,
            DiagnosticMappingV1.class,
            DiagnosticPathDisposition.class,
            DiagnosticPathV1.class,
            DiagnosticV1.class,
            DiagnosticV1Mapper.class,
            DiagnosticV1Renderer.class,
            InvalidArtifactVersionException.class,
            OutputStreamByteChannel.class,
            RuntimeOutputTransport.class,
            VersionOutputV1Renderer.class
        };

        for (Class<?> type : productionTypes) {
            CliTestSupport.assertThrows(
                    NoSuchMethodException.class,
                    () -> type.getDeclaredMethod("main", String[].class),
                    "another production class declared main");
        }
    }

    private static void assertOpcode(
            byte[] instructions, int offset, int expected) {
        CliTestSupport.assertEquals(
                expected,
                Byte.toUnsignedInt(instructions[offset]),
                "launch opcode changed");
    }

    private static int constantPoolIndex(byte[] instructions, int offset) {
        return (Byte.toUnsignedInt(instructions[offset]) << 8)
                | Byte.toUnsignedInt(instructions[offset + 1]);
    }

    private static byte[] classBytes(Class<?> type) throws Exception {
        try (InputStream input =
                type.getResourceAsStream(type.getSimpleName() + ".class")) {
            CliTestSupport.assertTrue(
                    input != null, "production class resource is unavailable");
            return input.readAllBytes();
        }
    }

    private static ParsedClass parseClass(byte[] encoded)
            throws IOException {
        try (DataInputStream input =
                new DataInputStream(new ByteArrayInputStream(encoded))) {
            CliTestSupport.assertEquals(
                    0xcafebabe,
                    input.readInt(),
                    "launch class-file magic changed");
            input.readUnsignedShort();
            input.readUnsignedShort();
            ConstantPool pool = ConstantPool.read(input);
            input.readUnsignedShort();
            input.readUnsignedShort();
            input.readUnsignedShort();
            int interfaceCount = input.readUnsignedShort();
            for (int index = 0; index < interfaceCount; index++) {
                input.readUnsignedShort();
            }
            skipMembers(input, pool);

            int methodCount = input.readUnsignedShort();
            ParsedMethod[] methods = new ParsedMethod[methodCount];
            for (int index = 0; index < methodCount; index++) {
                input.readUnsignedShort();
                String name = pool.utf8(input.readUnsignedShort());
                String descriptor = pool.utf8(input.readUnsignedShort());
                MethodCode code = null;
                int attributeCount = input.readUnsignedShort();
                for (int attribute = 0;
                        attribute < attributeCount;
                        attribute++) {
                    String attributeName =
                            pool.utf8(input.readUnsignedShort());
                    int attributeLength = input.readInt();
                    if ("Code".equals(attributeName)) {
                        input.readUnsignedShort();
                        input.readUnsignedShort();
                        byte[] instructions =
                                input.readNBytes(input.readInt());
                        int exceptionTableLength =
                                input.readUnsignedShort();
                        input.skipNBytes(
                                (long) exceptionTableLength * 8L);
                        int nestedAttributeCount =
                                input.readUnsignedShort();
                        for (int nested = 0;
                                nested < nestedAttributeCount;
                                nested++) {
                            input.readUnsignedShort();
                            input.skipNBytes(
                                    Integer.toUnsignedLong(input.readInt()));
                        }
                        code =
                                new MethodCode(
                                        instructions,
                                        exceptionTableLength);
                    } else {
                        input.skipNBytes(
                                Integer.toUnsignedLong(attributeLength));
                    }
                }
                methods[index] =
                        new ParsedMethod(name, descriptor, code);
            }
            return new ParsedClass(pool, methods);
        }
    }

    private static void skipMembers(
            DataInputStream input, ConstantPool pool) throws IOException {
        int memberCount = input.readUnsignedShort();
        for (int member = 0; member < memberCount; member++) {
            input.readUnsignedShort();
            input.readUnsignedShort();
            input.readUnsignedShort();
            int attributeCount = input.readUnsignedShort();
            for (int attribute = 0; attribute < attributeCount; attribute++) {
                pool.utf8(input.readUnsignedShort());
                input.skipNBytes(
                        Integer.toUnsignedLong(input.readInt()));
            }
        }
    }

    private record ParsedClass(
            ConstantPool pool, ParsedMethod[] methods) {
        MethodCode method(String name, String descriptor) {
            for (ParsedMethod method : methods) {
                if (name.equals(method.name())
                        && descriptor.equals(method.descriptor())) {
                    return method.code();
                }
            }
            throw new AssertionError("launch method code is unavailable");
        }

        MethodReference methodReference(int index) {
            return pool.methodReference(index);
        }
    }

    private record ParsedMethod(
            String name, String descriptor, MethodCode code) {}

    private record MethodCode(
            byte[] instructions, int exceptionTableLength) {}

    private record MethodReference(
            String owner, String name, String descriptor) {}

    private record ClassEntry(int nameIndex) {}

    private record NameAndTypeEntry(
            int nameIndex, int descriptorIndex) {}

    private record ReferenceEntry(
            int classIndex, int nameAndTypeIndex) {}

    private record ConstantPool(Object[] entries) {
        static ConstantPool read(DataInputStream input)
                throws IOException {
            Object[] entries = new Object[input.readUnsignedShort()];
            for (int index = 1; index < entries.length; index++) {
                int tag = input.readUnsignedByte();
                switch (tag) {
                    case 1 -> entries[index] = input.readUTF();
                    case 3, 4 -> input.readInt();
                    case 5, 6 -> {
                        input.readLong();
                        index++;
                    }
                    case 7 ->
                            entries[index] =
                                    new ClassEntry(
                                            input.readUnsignedShort());
                    case 8, 16, 19, 20 ->
                            input.readUnsignedShort();
                    case 9, 10, 11, 17, 18 ->
                            entries[index] =
                                    new ReferenceEntry(
                                            input.readUnsignedShort(),
                                            input.readUnsignedShort());
                    case 12 ->
                            entries[index] =
                                    new NameAndTypeEntry(
                                            input.readUnsignedShort(),
                                            input.readUnsignedShort());
                    case 15 -> {
                        input.readUnsignedByte();
                        input.readUnsignedShort();
                    }
                    default ->
                            throw new IOException(
                                    "unsupported class-file entry");
                }
            }
            return new ConstantPool(entries);
        }

        String utf8(int index) {
            return (String) entries[index];
        }

        MethodReference methodReference(int index) {
            ReferenceEntry reference =
                    (ReferenceEntry) entries[index];
            ClassEntry owner =
                    (ClassEntry) entries[reference.classIndex()];
            NameAndTypeEntry nameAndType =
                    (NameAndTypeEntry)
                            entries[reference.nameAndTypeIndex()];
            return new MethodReference(
                    utf8(owner.nameIndex()),
                    utf8(nameAndType.nameIndex()),
                    utf8(nameAndType.descriptorIndex()));
        }
    }
}
