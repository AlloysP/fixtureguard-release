package dev.fixtureguard.cli;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.TimeZone;

public final class VersionOutputV1RendererTest {
    public void testRendersExactCanonicalCoreVersionBytes() throws Exception {
        assertVersion("0.0.0");
        assertVersion("1.2.3");
        assertVersion("10.20.300");
        assertVersion("999999999999999999999.0.1");
    }

    public void testAcceptsEveryPrereleaseIdentifierClass() throws Exception {
        assertVersion("1.2.3-0");
        assertVersion("1.2.3-1");
        assertVersion("1.2.3-alpha");
        assertVersion("1.2.3-ALPHA");
        assertVersion("1.2.3--");
        assertVersion("1.2.3--alpha");
        assertVersion("1.2.3-alpha-");
        assertVersion("1.2.3-a-b");
        assertVersion("1.2.3-a1");
        assertVersion("1.2.3-01a");
        assertVersion("1.2.3-0a");
        assertVersion("1.2.3-alpha.1");
        assertVersion("1.2.3-1.alpha-2.Z");
        assertVersion("1.2.3-999999999999999999999");
    }

    public void testRejectsMissingEmptyPrefixedAndBuildMetadataVersions() {
        assertInvalid(null);
        assertInvalid("");
        assertInvalid("v1.2.3");
        assertInvalid("1.2.3+build");
        assertInvalid("1.2.3-alpha+build");
    }

    public void testRejectsLeadingZerosInCoreAndNumericPrereleaseIdentifiers() {
        assertInvalid("00.0.0");
        assertInvalid("01.2.3");
        assertInvalid("1.02.3");
        assertInvalid("1.2.03");
        assertInvalid("1.2.3-00");
        assertInvalid("1.2.3-01");
        assertInvalid("1.2.3-alpha.01");
    }

    public void testRejectsMalformedSeparatorsAndIdentifiers() {
        assertInvalid("1");
        assertInvalid("1.2");
        assertInvalid("1.2.3.");
        assertInvalid(".1.2.3");
        assertInvalid("1..2.3");
        assertInvalid("1.2..3");
        assertInvalid("1.2.3-");
        assertInvalid("1.2.3-.alpha");
        assertInvalid("1.2.3-alpha.");
        assertInvalid("1.2.3-alpha..1");
        assertInvalid("1.2.3-alpha_beta");
        assertInvalid("1.2.3-alpha/beta");
    }

    public void testRejectsWhitespaceEscapesAndNonAscii() {
        assertInvalid(" 1.2.3");
        assertInvalid("1.2.3 ");
        assertInvalid("1. 2.3");
        assertInvalid("1.2.3-alpha beta");
        assertInvalid("1.2.3\\n");
        assertInvalid("1.2.3-\n");
        assertInvalid("1.2.3-é");
        assertInvalid("１.2.3");
    }

    public void testReturnsFreshIndependentByteArrays() throws Exception {
        byte[] first = VersionOutputV1Renderer.render("1.2.3-alpha.1");
        byte[] second = VersionOutputV1Renderer.render("1.2.3-alpha.1");

        CliTestSupport.assertNotSame(first, second, "version render must return a fresh array");
        CliTestSupport.assertArrayEquals(first, second, "fresh version bytes must be identical");
        first[0] = 0;
        assertVersion("1.2.3-alpha.1");
    }

    public void testIgnoresAmbientLocaleZoneAndMetadata() throws Exception {
        Locale originalLocale = Locale.getDefault();
        TimeZone originalZone = TimeZone.getDefault();
        String propertyName = "fixtureguard.test.artifactVersion";
        String originalProperty = System.getProperty(propertyName);
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Chatham"));
            System.setProperty(propertyName, "v9.9.9+ambient");
            assertVersion("1.2.3-alpha");
        } finally {
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalZone);
            if (originalProperty == null) {
                System.clearProperty(propertyName);
            } else {
                System.setProperty(propertyName, originalProperty);
            }
        }
    }

    public void testRendererIsStatelessSilentAndHasNoAmbientOrIoSurface() throws Exception {
        CliTestSupport.assertTrue(
                Modifier.isFinal(VersionOutputV1Renderer.class.getModifiers()),
                "version renderer must be final");
        CliTestSupport.assertEquals(
                0,
                VersionOutputV1Renderer.class.getDeclaredFields().length,
                "version renderer must retain no state");
        Constructor<?>[] constructors =
                VersionOutputV1Renderer.class.getDeclaredConstructors();
        CliTestSupport.assertEquals(1, constructors.length, "renderer constructor shape changed");
        CliTestSupport.assertTrue(
                Modifier.isPrivate(constructors[0].getModifiers()),
                "renderer constructor must be private");

        Method render =
                VersionOutputV1Renderer.class.getMethod("render", String.class);
        CliTestSupport.assertTrue(
                Modifier.isStatic(render.getModifiers()), "render must be static");
        CliTestSupport.assertSame(
                byte[].class,
                render.getReturnType(),
                "render return type changed");

        ByteArrayOutputStream observedOut = new ByteArrayOutputStream();
        ByteArrayOutputStream observedErr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        try {
            System.setOut(new PrintStream(observedOut, true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(observedErr, true, StandardCharsets.UTF_8));
            assertVersion("1.2.3-01a");
            assertInvalid("v1.2.3+synthetic");
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        CliTestSupport.assertEquals(0, observedOut.size(), "renderer must not write stdout");
        CliTestSupport.assertEquals(0, observedErr.size(), "renderer must not write stderr");

        byte[] classBytes;
        try (InputStream input = VersionOutputV1Renderer.class.getResourceAsStream(
                "VersionOutputV1Renderer.class")) {
            CliTestSupport.assertTrue(input != null, "renderer class resource is unavailable");
            classBytes = input.readAllBytes();
        }
        String constantPool =
                new String(classBytes, StandardCharsets.ISO_8859_1);
        for (String prohibited : new String[] {
            "java/io/",
            "java/nio/file/",
            "java/lang/System",
            "getenv",
            "getProperty",
            "java/util/Locale",
            "java/util/TimeZone",
            "java/time/",
            "line.separator",
            "file.encoding"
        }) {
            CliTestSupport.assertFalse(
                    constantPool.contains(prohibited),
                    "renderer bytecode must not reference ambient or output APIs");
        }
    }

    public void testInvalidVersionFailureIsFixedSafeAndRetainsNoInput() {
        String firstRejectedValue = "v7.8.9+synthetic-one";
        String secondRejectedValue = "v6.5.4+synthetic-two";

        InvalidArtifactVersionException first = captureInvalid(firstRejectedValue);
        InvalidArtifactVersionException second = captureInvalid(secondRejectedValue);

        CliTestSupport.assertEquals(
                first.getMessage(), second.getMessage(), "invalid-version message must be fixed");
        assertDoesNotContain(first.toString(), firstRejectedValue, "failure string");
        assertDoesNotContain(first.getMessage(), firstRejectedValue, "failure message");
        assertDoesNotContain(second.toString(), secondRejectedValue, "failure string");
        assertDoesNotContain(second.getMessage(), secondRejectedValue, "failure message");
        CliTestSupport.assertEquals(null, first.getCause(), "failure must have no cause");
        CliTestSupport.assertEquals(
                0, first.getSuppressed().length, "failure must have no suppressed exceptions");
        for (StackTraceElement element : first.getStackTrace()) {
            assertDoesNotContain(element.toString(), firstRejectedValue, "failure stack");
        }
        for (Field field : InvalidArtifactVersionException.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) {
                throw new AssertionError("invalid-version failure must retain no instance fields");
            }
        }

        DiagnosticV1 diagnostic = first.diagnostic();
        CliTestSupport.assertSame(
                DiagnosticCategoryV1.TOOL_FAILURE,
                diagnostic.category(),
                "invalid version must map to tool-failure");
        CliTestSupport.assertTrue(
                diagnostic.path().isEmpty(), "invalid version diagnostic must be category-only");
    }

    private static void assertVersion(String token) throws Exception {
        CliTestSupport.assertBytes(
                "fixtureguard.version.v1 artifactVersion=" + token + "\n",
                VersionOutputV1Renderer.render(token),
                "version output bytes differ");
    }

    private static void assertInvalid(String token) {
        CliTestSupport.assertThrows(
                InvalidArtifactVersionException.class,
                () -> VersionOutputV1Renderer.render(token),
                "invalid artifact version must fail safely");
    }

    private static InvalidArtifactVersionException captureInvalid(String token) {
        return CliTestSupport.assertThrows(
                InvalidArtifactVersionException.class,
                () -> VersionOutputV1Renderer.render(token),
                "invalid artifact version must fail safely");
    }

    private static void assertDoesNotContain(String text, String prohibited, String surface) {
        CliTestSupport.assertFalse(
                text != null && text.contains(prohibited),
                surface + " must not expose rejected artifact-version data");
    }
}
