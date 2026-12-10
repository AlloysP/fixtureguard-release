package dev.fixtureguard.core.config;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ControlDocumentParserPrivacyTest {
    private static final String SAFE_FINGERPRINT = "fgfp1:" + "3".repeat(64);

    @Test
    void outwardApiContainsNoYamlLibraryType() {
        assertTrue(Modifier.isPublic(ControlDocumentParser.class.getModifiers()));
        assertTrue(Modifier.isFinal(ControlDocumentParser.class.getModifiers()));
        Constructor<?>[] constructors =
                ControlDocumentParser.class.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));

        List<Method> publicMethods = Arrays.stream(
                        ControlDocumentParser.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toList();
        assertEquals(2, publicMethods.size());
        assertEquals(
                Set.of("parseConfigurationV1", "parseWaiverFileV1"),
                publicMethods.stream().map(Method::getName).collect(Collectors.toSet()));
        for (Method method : publicMethods) {
            assertTrue(Modifier.isStatic(method.getModifiers()));
            assertEquals(List.of(byte[].class), List.of(method.getParameterTypes()));
            assertEquals(
                    List.of(ControlDocumentException.class),
                    List.of(method.getExceptionTypes()));
            assertFalse(method.toGenericString().contains("snakeyaml"));
        }

        Method configuration = method("parseConfigurationV1");
        assertEquals(ConfigurationV1.class, configuration.getReturnType());
        Method waiver = method("parseWaiverFileV1");
        assertEquals(List.class, waiver.getReturnType());
        assertEquals(
                ExactFingerprintWaiver.class,
                ((ParameterizedType) waiver.getGenericReturnType())
                        .getActualTypeArguments()[0]);
    }

    @Test
    void configurationHasOnlyImmutableSafeSemanticState() {
        assertTrue(Modifier.isPublic(ConfigurationV1.class.getModifiers()));
        assertTrue(Modifier.isFinal(ConfigurationV1.class.getModifiers()));
        assertEquals(0, ConfigurationV1.class.getDeclaredClasses().length);

        Map<String, Class<?>> fields = Arrays.stream(
                        ConfigurationV1.class.getDeclaredFields())
                .collect(Collectors.toMap(Field::getName, Field::getType));
        assertEquals(
                Map.of(
                        "paths", List.class,
                        "detectorIds", Set.class,
                        "waiverFile", String.class),
                fields);
        for (Field field : ConfigurationV1.class.getDeclaredFields()) {
            assertTrue(Modifier.isPrivate(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
            assertFalse(field.getType().getName().contains("snakeyaml"));
            assertFalse(field.getType().equals(byte[].class));
        }

        Set<String> publicMethods = Arrays.stream(
                        ConfigurationV1.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .map(Method::getName)
                .collect(Collectors.toSet());
        assertEquals(
                Set.of("paths", "detectorIds", "waiverFile", "equals", "hashCode"),
                publicMethods);
        assertEquals(List.class, declaredMethod("paths").getReturnType());
        assertEquals(Set.class, declaredMethod("detectorIds").getReturnType());
        assertEquals(Optional.class, declaredMethod("waiverFile").getReturnType());
        assertFalse(publicMethods.contains("toString"));
    }

    @Test
    void failureApiIsExactCategoryOnlyAndCauseFree() {
        assertEquals(
                List.of(
                        "UNSUPPORTED_OVERSIZED_CONTROL_INPUT",
                        "INVALID_CONTROL_ENCODING",
                        "INVALID_CONTROL_YAML",
                        "INVALID_CONFIGURATION",
                        "INVALID_WAIVER"),
                Arrays.stream(ControlDocumentError.values()).map(Enum::name).toList());

        Map<String, Class<?>> fields = Arrays.stream(
                        ControlDocumentException.class.getDeclaredFields())
                .collect(Collectors.toMap(Field::getName, Field::getType));
        assertEquals(Map.of("error", ControlDocumentError.class), fields);
        assertFalse(Modifier.isPublic(
                ControlDocumentException.class.getDeclaredConstructors()[0].getModifiers()));

        for (ControlDocumentError error : ControlDocumentError.values()) {
            ControlDocumentException exception = new ControlDocumentException(error);
            assertEquals(error, exception.error());
            assertEquals(error.name(), exception.getMessage());
            assertNull(exception.getCause());
            assertEquals(0, exception.getSuppressed().length);
            assertEquals(0, exception.getStackTrace().length);
            assertFalse(exception.toString().contains("snakeyaml"));
        }
    }

    @Test
    void failuresExposeNoInputOrParserCanary() {
        List<String> canaries = List.of(
                "controlled-unknown-marker-cedar",
                "controlled-value-marker-maple",
                "controlled-reason-marker-spruce",
                "2037-09-31",
                SAFE_FINGERPRINT);
        String invalidConfiguration = """
                schema: fixtureguard.config.v1
                paths: [fixtures]
                controlled-unknown-marker-cedar: controlled-value-marker-maple
                """;
        String invalidWaiver = """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "controlled-reason-marker-spruce"
                    expiry: "2037-09-31"
                """.formatted(SAFE_FINGERPRINT);

        List<ControlDocumentException> failures = List.of(
                captureConfigurationFailure(invalidConfiguration.getBytes(UTF_8)),
                captureConfigurationFailure("schema: [".getBytes(UTF_8)),
                captureConfigurationFailure(new byte[] {(byte) 0xc3, (byte) 0x28}),
                captureConfigurationFailure(
                        new byte[D017Yaml.MAX_ENCODED_BYTES + 1]),
                captureWaiverFailure(invalidWaiver.getBytes(UTF_8)));

        for (ControlDocumentException failure : failures) {
            List<String> surfaces = List.of(
                    failure.getMessage(),
                    failure.toString(),
                    Arrays.toString(failure.getStackTrace()));
            for (String surface : surfaces) {
                for (String canary : canaries) {
                    assertFalse(surface.contains(canary));
                }
                assertFalse(surface.contains("snakeyaml"));
                assertFalse(surface.contains("line"));
                assertFalse(surface.contains("column"));
            }
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
        }
    }

    @Test
    void successRetainsNoEncodedSourceParserNodeReasonOrExpirySource() throws Exception {
        String path = new String("fixtures/controlled-path-placeholder");
        String waiverLink = new String("policy/controlled-waivers.yml");
        byte[] configurationBytes = """
                schema: fixtureguard.config.v1
                paths: ["%s"]
                waiverFile: "%s"
                """.formatted(path, waiverLink).getBytes(UTF_8);
        ConfigurationV1 configuration =
                ControlDocumentParser.parseConfigurationV1(configurationBytes);

        for (Field field : ConfigurationV1.class.getDeclaredFields()) {
            field.setAccessible(true);
            Object retained = field.get(configuration);
            assertFalse(retained == configurationBytes);
            assertFalse(field.getType().equals(byte[].class));
            assertFalse(field.getType().getName().contains("snakeyaml"));
        }
        Arrays.fill(configurationBytes, (byte) 'x');
        assertEquals(List.of(path), configuration.paths());
        assertEquals(waiverLink, configuration.waiverFile().orElseThrow());

        String reason = new String("controlled-policy-marker-willow");
        String expirySource = new String("2030-04-30");
        byte[] waiverBytes = """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "%s"
                    expiry: "%s"
                """.formatted(SAFE_FINGERPRINT, reason, expirySource).getBytes(UTF_8);
        ExactFingerprintWaiver waiver =
                ControlDocumentParser.parseWaiverFileV1(waiverBytes).getFirst();
        for (Field field : ExactFingerprintWaiver.class.getDeclaredFields()) {
            field.setAccessible(true);
            Object retained = field.get(waiver);
            assertFalse(retained == waiverBytes);
            assertFalse(retained == reason);
            assertFalse(retained == expirySource);
            assertFalse(field.getName().toLowerCase().contains("reason"));
            assertFalse(field.getName().toLowerCase().contains("source"));
            assertFalse(field.getType().getName().contains("snakeyaml"));
        }
        Arrays.fill(waiverBytes, (byte) 'x');
        assertFalse(waiver.toString().contains(reason));
        assertFalse(waiver.toString().contains(expirySource));
    }

    @Test
    void parsingEmitsNoStdoutOrStderr() throws Exception {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            ControlDocumentParser.parseConfigurationV1(
                    "schema: fixtureguard.config.v1\npaths: [fixtures]\n"
                            .getBytes(UTF_8));
            ControlDocumentParser.parseWaiverFileV1(
                    "schema: fixtureguard.waivers.v1\nwaivers: []\n"
                            .getBytes(UTF_8));
            captureConfigurationFailure("schema: [".getBytes(UTF_8));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        assertEquals("", stdout.toString(UTF_8));
        assertEquals("", stderr.toString(UTF_8));
    }

    private static Method method(String name) {
        try {
            return ControlDocumentParser.class.getDeclaredMethod(name, byte[].class);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static Method declaredMethod(String name) {
        try {
            return ConfigurationV1.class.getDeclaredMethod(name);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static ControlDocumentException captureConfigurationFailure(byte[] encoded) {
        return assertThrows(
                ControlDocumentException.class,
                () -> ControlDocumentParser.parseConfigurationV1(encoded));
    }

    private static ControlDocumentException captureWaiverFailure(byte[] encoded) {
        return assertThrows(
                ControlDocumentException.class,
                () -> ControlDocumentParser.parseWaiverFileV1(encoded));
    }
}
