package dev.fixtureguard.core.report;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class CanonicalTextV1StringEncoderPrivacyTest {
    @Test
    void typeHasExactPackageClassConstructorMethodAndStateShape() throws Exception {
        Class<?> encoder = CanonicalTextV1StringEncoder.class;

        assertEquals("dev.fixtureguard.core.report", encoder.getPackageName());
        assertTrue(Modifier.isPublic(encoder.getModifiers()));
        assertTrue(Modifier.isFinal(encoder.getModifiers()));
        assertEquals(Object.class, encoder.getSuperclass());
        assertEquals(0, encoder.getInterfaces().length);
        assertEquals(0, encoder.getDeclaredClasses().length);
        assertEquals(0, encoder.getDeclaredFields().length);

        Constructor<?>[] constructors = encoder.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertEquals(0, constructors[0].getParameterCount());
        assertEquals(0, constructors[0].getExceptionTypes().length);

        List<Method> publicMethods = Arrays.stream(encoder.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toList();
        assertEquals(1, publicMethods.size());
        assertEquals(
                Set.of("encodeQuoted"),
                publicMethods.stream().map(Method::getName).collect(Collectors.toSet()));

        Method encodeQuoted = encoder.getDeclaredMethod("encodeQuoted", String.class);
        assertTrue(Modifier.isPublic(encodeQuoted.getModifiers()));
        assertTrue(Modifier.isStatic(encodeQuoted.getModifiers()));
        assertEquals(String.class, encodeQuoted.getReturnType());
        assertEquals(List.of(String.class), List.of(encodeQuoted.getParameterTypes()));
        assertEquals(0, encodeQuoted.getExceptionTypes().length);
    }

    @Test
    void failuresAreFixedInputIndependentAndSilent() {
        String marker = "controlled-malformed-marker";
        String malformed = marker + (char) 0xd800;
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        NullPointerException nullFailure;
        IllegalArgumentException unicodeFailure;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            nullFailure = assertThrows(
                    NullPointerException.class,
                    () -> CanonicalTextV1StringEncoder.encodeQuoted(null));
            unicodeFailure = assertThrows(
                    IllegalArgumentException.class,
                    () -> CanonicalTextV1StringEncoder.encodeQuoted(malformed));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertFailure(nullFailure, "value is required");
        assertFailure(unicodeFailure, "value contains invalid Unicode");
        assertFalse(nullFailure.toString().contains(marker));
        assertFalse(unicodeFailure.toString().contains(marker));
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void encodingIsDeterministicSilentAmbientIndependentAndRetainsNoState() {
        String value = "fixtures/é-item";
        StringBuilder withListedControl = new StringBuilder(value);
        withListedControl.appendCodePoint(0x2068);
        withListedControl.append(".txt");
        String baseline =
                CanonicalTextV1StringEncoder.encodeQuoted(withListedControl.toString());

        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        String originalLineSeparator = System.getProperty("line.separator");
        String originalFileEncoding = System.getProperty("file.encoding");
        String propertyName = "fixtureguard.text.encoder.synthetic";
        String originalSyntheticProperty = System.getProperty(propertyName);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        String changedDefaults;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            System.setProperty("line.separator", "\r\n");
            System.setProperty("file.encoding", "UTF-16");
            System.setProperty(propertyName, "controlled-property-marker");
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            changedDefaults =
                    CanonicalTextV1StringEncoder.encodeQuoted(withListedControl.toString());
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalTimeZone);
            restoreProperty("line.separator", originalLineSeparator);
            restoreProperty("file.encoding", originalFileEncoding);
            restoreProperty(propertyName, originalSyntheticProperty);
        }

        assertEquals(baseline, changedDefaults);
        assertEquals(
                baseline,
                CanonicalTextV1StringEncoder.encodeQuoted(withListedControl.toString()));
        assertEquals(0, CanonicalTextV1StringEncoder.class.getDeclaredFields().length);
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void bytecodeHasNoPrivateInputOutputAmbientOrAdapterSurface() throws Exception {
        try (InputStream input = CanonicalTextV1StringEncoder.class.getResourceAsStream(
                "CanonicalTextV1StringEncoder.class")) {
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
                    "normalize",
                    "picocli",
                    "fixtureguard/cli",
                    "fixtureguard/maven",
                    "org/apache/maven",
                    "sarif",
                    "destination",
                    "completion",
                    "exitmapping",
                    "adapter")) {
                assertFalse(bytecode.contains(forbidden));
            }
        }
    }

    private static void restoreProperty(String name, String value) {
        if (value == null) {
            System.clearProperty(name);
        } else {
            System.setProperty(name, value);
        }
    }

    private static void assertFailure(RuntimeException failure, String message) {
        assertEquals(message, failure.getMessage());
        assertEquals(null, failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }
}
