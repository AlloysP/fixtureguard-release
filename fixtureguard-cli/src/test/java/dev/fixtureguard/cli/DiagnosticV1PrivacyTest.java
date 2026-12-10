package dev.fixtureguard.cli;

import dev.fixtureguard.core.selection.FixtureSelectionError;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.TimeZone;

public final class DiagnosticV1PrivacyTest {
    public void testUnsafeAndOmittedPathDataNeverReachDomainOrBytes() {
        String[] prohibitedCoordinates = {
            "/synthetic-base/input.json",
            "../synthetic/input.json",
            "synthetic/../input.json",
            "synthetic//input.json",
            "synthetic/\ud800/input.json"
        };
        for (String prohibited : prohibitedCoordinates) {
            DiagnosticV1 diagnostic = DiagnosticV1Mapper.map(
                    FixtureSelectionError.MISSING_CONTROL_INPUT,
                    Optional.of(prohibited));
            CliTestSupport.assertTrue(
                    diagnostic.path().isEmpty(), "unsafe path must not be retained");
            String output = new String(
                    DiagnosticV1Renderer.render(diagnostic), StandardCharsets.UTF_8);
            CliTestSupport.assertFalse(
                    output.contains(prohibited), "unsafe path must not be serialized");
        }

        String validButIneligible = "synthetic/base/input.json";
        DiagnosticV1 omitted = DiagnosticV1Mapper.map(
                FixtureSelectionError.INVALID_CONTROL_LOCATION,
                Optional.of(validButIneligible));
        CliTestSupport.assertTrue(omitted.path().isEmpty(), "ineligible path must not be retained");
        String output = new String(
                DiagnosticV1Renderer.render(omitted), StandardCharsets.UTF_8);
        CliTestSupport.assertFalse(
                output.contains(validButIneligible), "ineligible path must not be serialized");
    }

    public void testUnexpectedFailureFactoryAcceptsAndRetainsNoFailureObject() throws Exception {
        Method factory = DiagnosticV1.class.getMethod("unexpectedToolFailure");
        CliTestSupport.assertEquals(
                0, factory.getParameterCount(), "unexpected failure factory must take no input");

        DiagnosticV1 diagnostic = DiagnosticV1.unexpectedToolFailure();
        assertCategoryOnlyToolFailure(diagnostic);
        for (Field field : DiagnosticV1.class.getDeclaredFields()) {
            CliTestSupport.assertFalse(
                    Throwable.class.isAssignableFrom(field.getType()),
                    "diagnostic domain must not retain a failure object");
        }
    }

    public void testAllToolFailureFactoriesAreIndistinguishableCategoryOnlyValues() {
        DiagnosticV1[] diagnostics = {
            DiagnosticV1.missingOrInvalidArtifactVersion(),
            DiagnosticV1.stdoutTransportFailure(),
            DiagnosticV1.diagnosticTransportFailure(),
            DiagnosticV1.unexpectedToolFailure()
        };
        byte[] expected = DiagnosticV1Renderer.render(diagnostics[0]);
        for (DiagnosticV1 diagnostic : diagnostics) {
            assertCategoryOnlyToolFailure(diagnostic);
            CliTestSupport.assertArrayEquals(
                    expected,
                    DiagnosticV1Renderer.render(diagnostic),
                    "tool-failure factories must not reveal their internal origin");
        }
    }

    public void testEveryPublicFactoryAcceptsNoThrowableOrRawInput() throws Exception {
        String[] factoryNames = {
            "malformedUsage",
            "missingOrInvalidArtifactVersion",
            "stdoutTransportFailure",
            "diagnosticTransportFailure",
            "unexpectedToolFailure"
        };
        for (String factoryName : factoryNames) {
            Method factory = DiagnosticV1.class.getMethod(factoryName);
            CliTestSupport.assertEquals(
                    0, factory.getParameterCount(), "factory must take no input");
            CliTestSupport.assertSame(
                    DiagnosticV1.class,
                    factory.getReturnType(),
                    "factory must return the closed diagnostic domain");
            for (Method candidate : DiagnosticV1.class.getDeclaredMethods()) {
                if (candidate.getName().equals(factoryName)) {
                    CliTestSupport.assertEquals(
                            0,
                            candidate.getParameterCount(),
                            "factory overload must not accept failure or raw input");
                }
            }
        }
    }

    public void testRenderingIsDeterministicAmbientIndependentAndSilent() throws Exception {
        DiagnosticV1 diagnostic = DiagnosticV1Mapper.map(
                FixtureSelectionError.INVALID_UTF8,
                Optional.of("synthetic/café/😀.json"));
        byte[] baseline = DiagnosticV1Renderer.render(diagnostic);

        Locale originalLocale = Locale.getDefault();
        TimeZone originalZone = TimeZone.getDefault();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        String propertyName = "fixtureguard.test.diagnostic";
        String originalProperty = System.getProperty(propertyName);
        ByteArrayOutputStream observedOut = new ByteArrayOutputStream();
        ByteArrayOutputStream observedErr = new ByteArrayOutputStream();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Chatham"));
            System.setProperty(propertyName, "synthetic-ambient-value");
            System.setOut(new PrintStream(observedOut, true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(observedErr, true, StandardCharsets.UTF_8));
            CliTestSupport.assertArrayEquals(
                    baseline,
                    DiagnosticV1Renderer.render(diagnostic),
                    "ambient state must not affect diagnostic bytes");
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalZone);
            if (originalProperty == null) {
                System.clearProperty(propertyName);
            } else {
                System.setProperty(propertyName, originalProperty);
            }
        }
        CliTestSupport.assertEquals(
                0, observedOut.size(), "renderer must not write stdout");
        CliTestSupport.assertEquals(
                0, observedErr.size(), "renderer must not write stderr");
    }

    public void testMapperBytecodeDoesNotInspectNamesFailuresOrAmbientState() throws Exception {
        byte[] classBytes = classBytes(DiagnosticV1Mapper.class);
        String constantPool = new String(classBytes, StandardCharsets.ISO_8859_1);
        String[] prohibitedReferences = {
            "getMessage",
            "getCause",
            "getSuppressed",
            "toString",
            "java/nio/file",
            "java/io/File",
            "java/lang/System",
            "getenv",
            "getProperty",
            "java/util/Locale",
            "java/util/TimeZone",
            "java/time/Zone"
        };
        for (String prohibited : prohibitedReferences) {
            CliTestSupport.assertFalse(
                    constantPool.contains(prohibited),
                    "mapper bytecode must not reference prohibited inspection or ambient APIs");
        }
    }

    public void testDomainPathAndRendererHaveNoFilesystemAmbientOrTransportSurface()
            throws Exception {
        Class<?>[] boundedTypes = {
            DiagnosticCategoryV1.class,
            DiagnosticPathV1.class,
            DiagnosticV1.class,
            DiagnosticV1Renderer.class
        };
        String[] prohibitedReferences = {
            "java/io/",
            "java/nio/file/",
            "java/net/",
            "java/lang/System",
            "getenv",
            "getProperty",
            "java/util/Locale",
            "java/util/TimeZone",
            "java/time/",
            "file.separator",
            "line.separator",
            "console",
            "terminal",
            "writer",
            "outputstream",
            "printstream",
            "logger",
            "logging"
        };

        for (Class<?> boundedType : boundedTypes) {
            String constantPool =
                    new String(classBytes(boundedType), StandardCharsets.ISO_8859_1)
                            .toLowerCase(Locale.ROOT);
            for (String prohibited : prohibitedReferences) {
                CliTestSupport.assertFalse(
                        constantPool.contains(prohibited.toLowerCase(Locale.ROOT)),
                        boundedType.getSimpleName()
                                + " must not reference filesystem, ambient, or transport APIs");
            }
        }
    }

    public void testInvalidArtifactVersionFailureHasFixedFieldlessSafeShape() {
        InvalidArtifactVersionException failure = CliTestSupport.assertThrows(
                InvalidArtifactVersionException.class,
                () -> VersionOutputV1Renderer.render("v1.2.3+synthetic"),
                "invalid artifact version must fail");
        CliTestSupport.assertTrue(
                Modifier.isFinal(InvalidArtifactVersionException.class.getModifiers()),
                "invalid-version failure must be final");
        CliTestSupport.assertEquals(
                "fixtureguard-cli artifact version is missing or invalid",
                failure.getMessage(),
                "invalid-version message changed");
        CliTestSupport.assertEquals(null, failure.getCause(), "failure must have no cause");
        CliTestSupport.assertEquals(
                0, failure.getStackTrace().length, "failure must retain no stack trace");
        failure.addSuppressed(new Exception("synthetic suppressed failure"));
        CliTestSupport.assertEquals(
                0, failure.getSuppressed().length, "failure must retain no suppressed exception");
        for (Field field : InvalidArtifactVersionException.class.getDeclaredFields()) {
            CliTestSupport.assertTrue(
                    Modifier.isStatic(field.getModifiers()),
                    "invalid-version failure must retain no instance field");
        }
        assertCategoryOnlyToolFailure(failure.diagnostic());
    }

    public void testDiagnosticDomainAndSafePathAreImmutable() {
        CliTestSupport.assertTrue(
                Modifier.isFinal(DiagnosticV1.class.getModifiers()),
                "diagnostic domain must be final");
        CliTestSupport.assertTrue(
                Modifier.isFinal(DiagnosticPathV1.class.getModifiers()),
                "diagnostic path must be final");
        assertAllInstanceFieldsFinal(DiagnosticV1.class);
        assertAllInstanceFieldsFinal(DiagnosticPathV1.class);
        for (Field field : DiagnosticV1.class.getDeclaredFields()) {
            CliTestSupport.assertFalse(
                    Throwable.class.isAssignableFrom(field.getType()),
                    "diagnostic must retain no exception or cause");
        }
        CliTestSupport.assertEquals(
                0,
                DiagnosticV1Mapper.class.getDeclaredFields().length,
                "stateless mapper must retain no input or ambient state");
    }

    public void testRawPathConstructionSeamsAreNotPublicAdapterApis() {
        CliTestSupport.assertFalse(
                Modifier.isPublic(DiagnosticV1Mapper.class.getModifiers()),
                "trusted mapping seam must not be public");
        CliTestSupport.assertFalse(
                Modifier.isPublic(DiagnosticPathV1.class.getModifiers()),
                "trusted path value must not be public");
        CliTestSupport.assertEquals(
                0, DiagnosticV1.class.getConstructors().length,
                "diagnostic must have no public arbitrary-field constructor");
    }

    public void testRendererHasNoArbitraryProseOrGenericFieldRoute() {
        Method render = null;
        int publicMethodCount = 0;
        for (Method method : DiagnosticV1Renderer.class.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                publicMethodCount++;
                render = method;
            }
        }
        CliTestSupport.assertEquals(1, publicMethodCount, "renderer API surface changed");
        CliTestSupport.assertTrue(render != null, "renderer method is missing");
        CliTestSupport.assertEquals("render", render.getName(), "renderer method changed");
        CliTestSupport.assertEquals(1, render.getParameterCount(), "renderer arity changed");
        CliTestSupport.assertSame(
                DiagnosticV1.class,
                render.getParameterTypes()[0],
                "renderer must accept only the closed diagnostic domain");
    }

    private static void assertCategoryOnlyToolFailure(DiagnosticV1 diagnostic) {
        CliTestSupport.assertSame(
                DiagnosticCategoryV1.TOOL_FAILURE,
                diagnostic.category(),
                "factory must produce tool-failure");
        CliTestSupport.assertTrue(
                diagnostic.path().isEmpty(), "tool-failure factory must omit path");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=tool-failure\n",
                DiagnosticV1Renderer.render(diagnostic),
                "tool-failure bytes differ");
    }

    private static void assertAllInstanceFieldsFinal(Class<?> type) {
        for (Field field : type.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) {
                CliTestSupport.assertTrue(
                        Modifier.isFinal(field.getModifiers()),
                        type.getSimpleName() + " instance fields must be final");
            }
        }
    }

    private static byte[] classBytes(Class<?> type) throws Exception {
        String resourceName = type.getSimpleName() + ".class";
        try (InputStream input = type.getResourceAsStream(resourceName)) {
            CliTestSupport.assertTrue(
                    input != null,
                    type.getSimpleName() + " class is unavailable");
            return input.readAllBytes();
        }
    }
}
