package dev.fixtureguard.cli;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.TimeZone;

public final class RuntimeOutputTransportPrivacyTest {
    public void testTransportAndCollaboratorRemainPackagePrivateFieldFreeAndStatic()
            throws Exception {
        Class<RuntimeOutputTransport> type = RuntimeOutputTransport.class;
        CliTestSupport.assertFalse(
                Modifier.isPublic(type.getModifiers()),
                "transport must remain package-private");
        CliTestSupport.assertTrue(
                Modifier.isFinal(type.getModifiers()),
                "transport must remain final");
        CliTestSupport.assertEquals(
                0, type.getDeclaredFields().length, "transport retained state");
        CliTestSupport.assertEquals(
                1,
                type.getDeclaredConstructors().length,
                "transport constructor inventory changed");
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            CliTestSupport.assertTrue(
                    Modifier.isPrivate(constructor.getModifiers()),
                    "transport constructor must remain private");
        }
        CliTestSupport.assertEquals(
                4,
                type.getDeclaredMethods().length,
                "transport method inventory changed");
        for (Method method : type.getDeclaredMethods()) {
            CliTestSupport.assertFalse(
                    Modifier.isPublic(method.getModifiers()),
                    "transport exposed a public runtime API");
            CliTestSupport.assertTrue(
                    Modifier.isStatic(method.getModifiers()),
                    "transport retained instance behavior");
        }

        Class<RuntimeOutputTransport.ByteChannel> channelType =
                RuntimeOutputTransport.ByteChannel.class;
        CliTestSupport.assertFalse(
                Modifier.isPublic(channelType.getModifiers()),
                "channel collaborator must remain package-private");
        CliTestSupport.assertEquals(
                0,
                channelType.getDeclaredFields().length,
                "channel contract retained state");
        CliTestSupport.assertEquals(
                2,
                channelType.getDeclaredMethods().length,
                "channel contract surface changed");
        CliTestSupport.assertFalse(
                AutoCloseable.class.isAssignableFrom(channelType),
                "channel contract acquired close ownership");
        Method write = channelType.getDeclaredMethod("write", byte[].class);
        Method flush = channelType.getDeclaredMethod("flush");
        CliTestSupport.assertEquals(
                void.class, write.getReturnType(), "channel write result changed");
        CliTestSupport.assertEquals(
                void.class, flush.getReturnType(), "channel flush result changed");
        CliTestSupport.assertEquals(
                1,
                write.getExceptionTypes().length,
                "channel write failure surface changed");
        CliTestSupport.assertEquals(
                IOException.class,
                write.getExceptionTypes()[0],
                "channel write failure type changed");
        CliTestSupport.assertEquals(
                1,
                flush.getExceptionTypes().length,
                "channel flush failure surface changed");
        CliTestSupport.assertEquals(
                IOException.class,
                flush.getExceptionTypes()[0],
                "channel flush failure type changed");
    }

    public void testOrdinaryFailuresAreNeverInspectedOrRetained() {
        byte[] payload = text("fixtureguard.version.v1 artifactVersion=1.0.0\n");
        ExplosiveChannel stdout = ExplosiveChannel.failWrite();
        ExplosiveChannel stderr = ExplosiveChannel.failWrite();

        int exit =
                RuntimeOutputTransport.transportVersion(
                        payload, stdout, stderr);

        CliTestSupport.assertEquals(
                2, exit, "ordinary transport failure changed final exit");
        CliTestSupport.assertEquals(
                1, stdout.writeCalls(), "stdout failure was retried");
        CliTestSupport.assertEquals(
                1, stderr.writeCalls(), "stderr failure was retried");
    }

    public void testFatalErrorsAreNotCaughtOrConverted() {
        byte[] payload = text("fixtureguard.version.v1 artifactVersion=1.0.0\n");
        CliTestSupport.assertThrows(
                AssertionError.class,
                () -> RuntimeOutputTransport.transportVersion(
                        payload,
                        ExplosiveChannel.failFatally(),
                        ExplosiveChannel.success()),
                "fatal stdout error was converted");

        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcome.failure(
                        DiagnosticV1.unexpectedToolFailure());
        CliTestSupport.assertThrows(
                AssertionError.class,
                () -> RuntimeOutputTransport.transportCheck(
                        outcome,
                        ExplosiveChannel.success(),
                        ExplosiveChannel.failFatally()),
                "fatal diagnostic error was converted");
    }

    public void testUncheckedWriteAndFlushFailuresUseTheSameFinalExitBoundary() {
        byte[] payload = text("fixtureguard.version.v1 artifactVersion=1.0.1\n");

        assertUncheckedStdoutFailure(payload, FailureMode.UNCHECKED_WRITE, 1, 0);
        assertUncheckedStdoutFailure(payload, FailureMode.UNCHECKED_FLUSH, 1, 1);

        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcome.failure(
                        DiagnosticV1.malformedUsage());
        ExplosiveChannel stdout = ExplosiveChannel.success();
        ExplosiveChannel stderrWrite =
                new ExplosiveChannel(FailureMode.UNCHECKED_WRITE);
        int writeExit =
                RuntimeOutputTransport.transportCheck(
                        outcome, stdout, stderrWrite);
        CliTestSupport.assertEquals(
                2, writeExit, "unchecked diagnostic write changed final exit");
        CliTestSupport.assertEquals(
                0, stdout.writeCalls(), "planned failure touched stdout");
        CliTestSupport.assertEquals(
                1, stderrWrite.writeCalls(), "diagnostic write was retried");
        CliTestSupport.assertEquals(
                0, stderrWrite.flushCalls(), "diagnostic flushed after write failure");

        ExplosiveChannel stderrFlush =
                new ExplosiveChannel(FailureMode.UNCHECKED_FLUSH);
        int flushExit =
                RuntimeOutputTransport.transportCheck(
                        outcome, ExplosiveChannel.success(), stderrFlush);
        CliTestSupport.assertEquals(
                2, flushExit, "unchecked diagnostic flush changed final exit");
        CliTestSupport.assertEquals(
                1, stderrFlush.writeCalls(), "diagnostic write count changed");
        CliTestSupport.assertEquals(
                1, stderrFlush.flushCalls(), "diagnostic flush was retried");
    }

    public void testDistinctCallsCannotRetainOrCrossPayloadsAndChannels() {
        byte[] first = text("fixtureguard.version.v1 artifactVersion=6.0.0\n");
        byte[] second = text("fixtureguard.version.v1 artifactVersion=7.0.0\n");
        RecordingChannel firstStdout = new RecordingChannel();
        RecordingChannel firstStderr = new RecordingChannel();
        RecordingChannel secondStdout = new RecordingChannel();
        RecordingChannel secondStderr = new RecordingChannel();

        int firstExit =
                RuntimeOutputTransport.transportVersion(
                        first, firstStdout, firstStderr);
        int secondExit =
                RuntimeOutputTransport.transportVersion(
                        second, secondStdout, secondStderr);

        CliTestSupport.assertEquals(0, firstExit, "first call changed exit");
        CliTestSupport.assertEquals(0, secondExit, "second call changed exit");
        CliTestSupport.assertArrayEquals(
                first, firstStdout.bytes(), "first payload crossed calls");
        CliTestSupport.assertArrayEquals(
                second, secondStdout.bytes(), "second payload crossed calls");
        CliTestSupport.assertEquals(
                0, firstStderr.bytes().length, "first stderr crossed calls");
        CliTestSupport.assertEquals(
                0, secondStderr.bytes().length, "second stderr crossed calls");
    }

    public void testTransportUsesOnlySuppliedChannelsAndIgnoresAmbientState()
            throws Exception {
        byte[] payload = text("fixtureguard.version.v1 artifactVersion=5.6.7\n");
        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        ByteArrayOutputStream ambientOut = new ByteArrayOutputStream();
        ByteArrayOutputStream ambientErr = new ByteArrayOutputStream();
        RecordingChannel stdout = new RecordingChannel();
        RecordingChannel stderr = new RecordingChannel();
        int exit;
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            System.setOut(
                    new PrintStream(
                            ambientOut, true, StandardCharsets.UTF_8));
            System.setErr(
                    new PrintStream(
                            ambientErr, true, StandardCharsets.UTF_8));
            exit =
                    RuntimeOutputTransport.transportVersion(
                            payload, stdout, stderr);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalTimeZone);
        }

        CliTestSupport.assertEquals(0, exit, "ambient state changed final exit");
        CliTestSupport.assertArrayEquals(
                payload, stdout.bytes(), "ambient state changed output bytes");
        CliTestSupport.assertEquals(
                0, stderr.bytes().length, "successful stderr was not silent");
        CliTestSupport.assertEquals(
                0, ambientOut.size(), "transport used ambient stdout");
        CliTestSupport.assertEquals(
                0, ambientErr.size(), "transport used ambient stderr");
    }

    public void testProductionBytecodeContainsOnlyTheBoundedTransportSurface()
            throws Exception {
        String transportBytes = classBytes(RuntimeOutputTransport.class);

        requireBytecodeToken(
                transportBytes,
                "dev/fixtureguard/cli/ConfigurationResolvedCheckOutcome",
                "transport lost the planned check outcome");
        requireBytecodeToken(
                transportBytes,
                "dev/fixtureguard/cli/DiagnosticV1",
                "transport lost the fixed diagnostic factory");
        requireBytecodeToken(
                transportBytes,
                "dev/fixtureguard/cli/DiagnosticV1Renderer",
                "transport lost the fixed diagnostic renderer");
        requireBytecodeToken(
                transportBytes,
                "write",
                "transport lost the channel write");
        requireBytecodeToken(
                transportBytes,
                "flush",
                "transport lost the channel flush");

        String[] forbidden = {
            "java/lang/System",
            "java/io/File",
            "java/net/",
            "java/nio/",
            "java/time/",
            "java/util/",
            "OutputStream",
            "PrintStream",
            "Writer",
            "Logger",
            "VersionOutputV1Renderer",
            "CanonicalReportV1",
            "CanonicalReportV1TextRenderer",
            "ConfigurationResolvedReportOrchestrator",
            "ConfigurationResolvedCheckOutcomePlanner",
            "DiagnosticV1Mapper",
            "diagnosticTransportFailure",
            "unexpectedToolFailure",
            "missingOrInvalidArtifactVersion",
            "java/lang/String",
            "java/lang/Thread",
            "java/nio/file/",
            "Charset",
            "UTF_8",
            "getBytes",
            "CommandLine",
            "picocli",
            "org/apache/maven",
            "Destination",
            "OutputFormat",
            "SARIF",
            "sarif",
            " main",
            "getMessage",
            "getLocalizedMessage",
            "getCause",
            "getSuppressed",
            "getStackTrace",
            "printStackTrace",
            "toString",
            "clone",
            "arraycopy",
            "copyOf",
            "close"
        };
        for (String token : forbidden) {
            CliTestSupport.assertFalse(
                    transportBytes.contains(token),
                    "transport bytecode contains a forbidden surface");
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

    private static void requireBytecodeToken(
            String bytecode, String token, String message) {
        CliTestSupport.assertTrue(bytecode.contains(token), message);
    }

    private static byte[] text(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static void assertUncheckedStdoutFailure(
            byte[] payload,
            FailureMode mode,
            int expectedWriteCalls,
            int expectedFlushCalls) {
        ExplosiveChannel stdout = new ExplosiveChannel(mode);
        RecordingChannel stderr = new RecordingChannel();

        int exit =
                RuntimeOutputTransport.transportVersion(
                        payload, stdout, stderr);

        CliTestSupport.assertEquals(
                2, exit, "unchecked stdout failure changed final exit");
        CliTestSupport.assertEquals(
                expectedWriteCalls,
                stdout.writeCalls(),
                "unchecked stdout write count changed");
        CliTestSupport.assertEquals(
                expectedFlushCalls,
                stdout.flushCalls(),
                "unchecked stdout flush count changed");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=tool-failure\n",
                stderr.bytes(),
                "unchecked stdout failure changed diagnostic bytes");
    }

    private static final class RecordingChannel
            implements RuntimeOutputTransport.ByteChannel {
        private final ByteArrayOutputStream output = new ByteArrayOutputStream();

        @Override
        public void write(byte[] bytes) {
            output.write(bytes, 0, bytes.length);
        }

        @Override
        public void flush() {}

        byte[] bytes() {
            return output.toByteArray();
        }
    }

    private static final class ExplosiveChannel
            implements RuntimeOutputTransport.ByteChannel {
        private final FailureMode failureMode;
        private int writeCalls;
        private int flushCalls;

        private ExplosiveChannel(FailureMode failureMode) {
            this.failureMode = failureMode;
        }

        static ExplosiveChannel success() {
            return new ExplosiveChannel(FailureMode.NONE);
        }

        static ExplosiveChannel failWrite() {
            return new ExplosiveChannel(FailureMode.CHECKED_WRITE);
        }

        static ExplosiveChannel failFatally() {
            return new ExplosiveChannel(FailureMode.FATAL);
        }

        @Override
        public void write(byte[] bytes) throws IOException {
            writeCalls++;
            if (failureMode == FailureMode.CHECKED_WRITE) {
                throw new ExplosiveException();
            }
            if (failureMode == FailureMode.UNCHECKED_WRITE) {
                throw new SyntheticUncheckedException();
            }
            if (failureMode == FailureMode.FATAL) {
                throw new AssertionError("synthetic fatal error");
            }
        }

        @Override
        public void flush() throws IOException {
            flushCalls++;
            if (failureMode == FailureMode.CHECKED_FLUSH) {
                throw new ExplosiveException();
            }
            if (failureMode == FailureMode.UNCHECKED_FLUSH) {
                throw new SyntheticUncheckedException();
            }
        }

        int writeCalls() {
            return writeCalls;
        }

        int flushCalls() {
            return flushCalls;
        }
    }

    private enum FailureMode {
        NONE,
        CHECKED_WRITE,
        CHECKED_FLUSH,
        UNCHECKED_WRITE,
        UNCHECKED_FLUSH,
        FATAL
    }

    private static final class ExplosiveException extends IOException {
        private ExplosiveException() {
            super((String) null);
        }

        @Override
        public synchronized Throwable fillInStackTrace() {
            return this;
        }

        @Override
        public String getMessage() {
            throw new AssertionError("failure message was inspected");
        }

        @Override
        public String getLocalizedMessage() {
            throw new AssertionError("localized failure message was inspected");
        }

        @Override
        public synchronized Throwable getCause() {
            throw new AssertionError("failure cause was inspected");
        }

        @Override
        public StackTraceElement[] getStackTrace() {
            throw new AssertionError("failure stack was inspected");
        }

        @Override
        public String toString() {
            throw new AssertionError("failure string was inspected");
        }

        @Override
        public void printStackTrace() {
            throw new AssertionError("failure stack was printed");
        }

        @Override
        public void printStackTrace(PrintStream stream) {
            throw new AssertionError("failure stack was printed");
        }

        @Override
        public void printStackTrace(java.io.PrintWriter writer) {
            throw new AssertionError("failure stack was printed");
        }
    }

    private static final class SyntheticUncheckedException
            extends RuntimeException {
        private SyntheticUncheckedException() {
            super(null, null, false, false);
        }
    }
}
