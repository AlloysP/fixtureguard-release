package dev.fixtureguard.cli;

import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;

public final class OutputStreamByteChannelPrivacyTest {
    public void testChannelHasOneFinalStreamReferenceAndNoOwnership()
            throws Exception {
        Class<OutputStreamByteChannel> type = OutputStreamByteChannel.class;
        CliTestSupport.assertFalse(
                Modifier.isPublic(type.getModifiers()),
                "stream channel became public");
        CliTestSupport.assertTrue(
                Modifier.isFinal(type.getModifiers()),
                "stream channel stopped being final");
        CliTestSupport.assertFalse(
                AutoCloseable.class.isAssignableFrom(type),
                "stream channel acquired close ownership");

        Field[] fields = type.getDeclaredFields();
        CliTestSupport.assertEquals(
                1, fields.length, "stream channel field inventory changed");
        CliTestSupport.assertEquals(
                OutputStream.class,
                fields[0].getType(),
                "stream channel retained unexpected state");
        CliTestSupport.assertTrue(
                Modifier.isPrivate(fields[0].getModifiers()),
                "stream reference became externally visible");
        CliTestSupport.assertTrue(
                Modifier.isFinal(fields[0].getModifiers()),
                "stream reference stopped being invocation-bounded");
        CliTestSupport.assertFalse(
                Modifier.isStatic(fields[0].getModifiers()),
                "stream reference became static");

        Constructor<?>[] constructors = type.getDeclaredConstructors();
        CliTestSupport.assertEquals(
                1, constructors.length, "stream channel constructor count changed");
        CliTestSupport.assertFalse(
                Modifier.isPublic(constructors[0].getModifiers()),
                "stream channel constructor became public");

        Method[] methods = type.getDeclaredMethods();
        CliTestSupport.assertEquals(
                2, methods.length, "stream channel method inventory changed");
        Method write = type.getDeclaredMethod("write", byte[].class);
        Method flush = type.getDeclaredMethod("flush");
        CliTestSupport.assertEquals(
                void.class, write.getReturnType(), "stream write result changed");
        CliTestSupport.assertEquals(
                void.class, flush.getReturnType(), "stream flush result changed");
    }

    public void testChannelBytecodeHasNoCopyRetryCloseOrAmbientSurface()
            throws Exception {
        String bytecode = classBytes(OutputStreamByteChannel.class);

        for (String required : new String[] {
            "java/io/OutputStream",
            "write",
            "([B)V",
            "flush",
            "java/util/Objects",
            "requireNonNull"
        }) {
            CliTestSupport.assertTrue(
                    bytecode.contains(required),
                    "stream channel lost required delegation");
        }
        for (String forbidden : new String[] {
            "java/lang/System",
            "PrintStream",
            "ByteArrayOutputStream",
            "BufferedOutputStream",
            "close",
            "arraycopy",
            "copyOf",
            "clone",
            "getMessage",
            "getCause",
            "getSuppressed",
            "getStackTrace",
            "printStackTrace",
            "Logger",
            "Thread",
            "synchronized"
        }) {
            CliTestSupport.assertFalse(
                    bytecode.contains(forbidden),
                    "stream channel contains forbidden behavior");
        }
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
