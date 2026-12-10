package dev.fixtureguard.cli;

import dev.fixtureguard.core.config.ControlDocumentError;
import dev.fixtureguard.core.config.ControlDocumentException;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;

public final class ConfigurationResolvedCheckOutcomeTest {
    public void testCompleteAndFailureFactoriesProduceOnlyValidChannelShapes() {
        ConfigurationResolvedCheckOutcome clean =
                ConfigurationResolvedCheckOutcome.complete(
                        true, text("fixtureguard.text.v1 outcome=clean\n"));
        ConfigurationResolvedCheckOutcome failing =
                ConfigurationResolvedCheckOutcome.complete(
                        false, text("fixtureguard.text.v1 outcome=failing\n"));
        ConfigurationResolvedCheckOutcome failure =
                ConfigurationResolvedCheckOutcome.failure(
                        DiagnosticV1.unexpectedToolFailure());

        assertShape(clean, 0, true, false);
        assertShape(failing, 1, true, false);
        assertShape(failure, 2, false, true);
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=tool-failure\n",
                failure.stderr(),
                "tool-failure stderr bytes changed");
    }

    public void testPrivateConstructorRejectsEveryInvalidShape() throws Exception {
        Constructor<ConfigurationResolvedCheckOutcome> constructor =
                ConfigurationResolvedCheckOutcome.class.getDeclaredConstructor(
                        int.class, byte[].class, byte[].class);
        constructor.setAccessible(true);
        byte[] payload = text("synthetic\n");
        byte[] empty = new byte[0];

        assertInvalidShape(constructor, -1, payload, empty);
        assertInvalidShape(constructor, 3, payload, empty);
        assertInvalidShape(constructor, 0, empty, empty);
        assertInvalidShape(constructor, 1, empty, empty);
        assertInvalidShape(constructor, 0, payload, payload);
        assertInvalidShape(constructor, 1, payload, payload);
        assertInvalidShape(constructor, 2, payload, payload);
        assertInvalidShape(constructor, 2, empty, empty);
        assertNullPayload(constructor, 0, null, empty);
        assertNullPayload(constructor, 2, empty, null);
    }

    public void testPayloadInputsAndAccessorsAreDefensivelyIndependent() {
        byte[] source = text("fixtureguard.text.v1 outcome=clean\n");
        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcome.complete(true, source);
        byte[] firstStdout = outcome.stdout();
        byte[] secondStdout = outcome.stdout();
        byte[] firstStderr = outcome.stderr();
        byte[] secondStderr = outcome.stderr();

        CliTestSupport.assertNotSame(source, firstStdout, "source array was retained");
        CliTestSupport.assertNotSame(
                firstStdout, secondStdout, "stdout accessors shared an array");
        CliTestSupport.assertNotSame(
                firstStderr, secondStderr, "stderr accessors shared an array");
        source[0] = '!';
        firstStdout[0] = '?';
        CliTestSupport.assertBytes(
                "fixtureguard.text.v1 outcome=clean\n",
                outcome.stdout(),
                "source or returned-array mutation changed retained stdout");
        CliTestSupport.assertEquals(
                0, outcome.stderr().length, "success stderr must remain empty");
    }

    public void testEveryFixtureMappingPassesThroughCommonOutcomeBoundary()
            throws Exception {
        CliTestSupport.assertEquals(
                23,
                FixtureSelectionError.values().length,
                "fixture error cardinality changed");
        for (FixtureSelectionError error : FixtureSelectionError.values()) {
            FixtureSelectionException failure =
                    fixtureFailure(error, "fixtures/synthetic.json");
            DiagnosticV1 diagnostic =
                    DiagnosticV1Mapper.mapConfigurationResolved(failure);
            ConfigurationResolvedCheckOutcome outcome =
                    ConfigurationResolvedCheckOutcome.failure(diagnostic);

            assertShape(outcome, 2, false, true);
            CliTestSupport.assertArrayEquals(
                    DiagnosticV1Renderer.render(diagnostic),
                    outcome.stderr(),
                    "fixture diagnostic changed at the common outcome boundary");
        }
    }

    public void testEveryDirectControlMappingPassesThroughCommonOutcomeBoundary()
            throws Exception {
        CliTestSupport.assertEquals(
                5,
                ControlDocumentError.values().length,
                "control error cardinality changed");
        for (ControlDocumentError error : ControlDocumentError.values()) {
            ControlDocumentException failure = controlFailure(error);
            DiagnosticV1 diagnostic =
                    DiagnosticV1Mapper.mapDirectControlDocument(failure);
            ConfigurationResolvedCheckOutcome outcome =
                    ConfigurationResolvedCheckOutcome.failure(diagnostic);

            assertShape(outcome, 2, false, true);
            CliTestSupport.assertArrayEquals(
                    DiagnosticV1Renderer.render(diagnostic),
                    outcome.stderr(),
                    "control diagnostic changed at the common outcome boundary");
        }
    }

    public void testOutcomeRetainsOnlyExitAndDefensiveByteArrayState() {
        Class<ConfigurationResolvedCheckOutcome> type =
                ConfigurationResolvedCheckOutcome.class;
        CliTestSupport.assertFalse(
                Modifier.isPublic(type.getModifiers()),
                "outcome must remain package-private");
        CliTestSupport.assertTrue(
                Modifier.isFinal(type.getModifiers()), "outcome must remain final");

        Field[] fields = type.getDeclaredFields();
        CliTestSupport.assertEquals(3, fields.length, "outcome state surface changed");
        int intFields = 0;
        int byteArrayFields = 0;
        for (Field field : fields) {
            CliTestSupport.assertFalse(
                    Modifier.isStatic(field.getModifiers()),
                    "outcome must not retain static state");
            CliTestSupport.assertTrue(
                    Modifier.isFinal(field.getModifiers()),
                    "outcome instance state must be final");
            if (field.getType() == int.class) {
                intFields++;
            } else if (field.getType() == byte[].class) {
                byteArrayFields++;
            } else {
                throw new AssertionError("outcome retained a forbidden state type");
            }
        }
        CliTestSupport.assertEquals(1, intFields, "exit-code state changed");
        CliTestSupport.assertEquals(2, byteArrayFields, "channel-payload state changed");
    }

    private static void assertShape(
            ConfigurationResolvedCheckOutcome outcome,
            int expectedExit,
            boolean expectStdout,
            boolean expectStderr) {
        CliTestSupport.assertEquals(
                expectedExit, outcome.exitCode(), "outcome exit code changed");
        CliTestSupport.assertEquals(
                expectStdout,
                outcome.stdout().length > 0,
                "outcome stdout presence changed");
        CliTestSupport.assertEquals(
                expectStderr,
                outcome.stderr().length > 0,
                "outcome stderr presence changed");
    }

    private static void assertInvalidShape(
            Constructor<ConfigurationResolvedCheckOutcome> constructor,
            int exitCode,
            byte[] stdout,
            byte[] stderr) {
        InvocationTargetException wrapper = CliTestSupport.assertThrows(
                InvocationTargetException.class,
                () -> constructor.newInstance(exitCode, stdout, stderr),
                "invalid outcome shape was accepted");
        CliTestSupport.assertTrue(
                wrapper.getCause() instanceof IllegalArgumentException,
                "invalid shape failure category changed");
        CliTestSupport.assertEquals(
                "invalid check outcome",
                wrapper.getCause().getMessage(),
                "invalid shape diagnostic changed");
    }

    private static void assertNullPayload(
            Constructor<ConfigurationResolvedCheckOutcome> constructor,
            int exitCode,
            byte[] stdout,
            byte[] stderr) {
        InvocationTargetException wrapper = CliTestSupport.assertThrows(
                InvocationTargetException.class,
                () -> constructor.newInstance(exitCode, stdout, stderr),
                "null channel payload was accepted");
        CliTestSupport.assertTrue(
                wrapper.getCause() instanceof NullPointerException,
                "null-payload failure category changed");
        CliTestSupport.assertEquals(
                "channel payloads are required",
                wrapper.getCause().getMessage(),
                "null-payload diagnostic changed");
    }

    private static FixtureSelectionException fixtureFailure(
            FixtureSelectionError error, String relativePath) throws Exception {
        Constructor<FixtureSelectionException> constructor =
                FixtureSelectionException.class.getDeclaredConstructor(
                        FixtureSelectionError.class, String.class);
        constructor.setAccessible(true);
        return constructor.newInstance(error, relativePath);
    }

    private static ControlDocumentException controlFailure(
            ControlDocumentError error) throws Exception {
        Constructor<ControlDocumentException> constructor =
                ControlDocumentException.class.getDeclaredConstructor(
                        ControlDocumentError.class);
        constructor.setAccessible(true);
        return constructor.newInstance(error);
    }

    private static byte[] text(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
