package dev.fixtureguard.cli;

import dev.fixtureguard.core.report.CanonicalReportV1;
import dev.fixtureguard.core.report.CanonicalReportV1JsonRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1SarifRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1TextRenderer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class RuntimeOutputTransportTest {
    private static final byte[] TOOL_FAILURE_BYTES =
            text("fixtureguard.diagnostic.v1 category=tool-failure\n");

    public void testVersionSuccessWritesAndFlushesExactBytesOnce() throws Exception {
        byte[] versionBytes = VersionOutputV1Renderer.render("1.2.3-rc.1");
        byte[] unchanged = versionBytes.clone();
        RecordingChannel stdout = RecordingChannel.success();
        RecordingChannel stderr = RecordingChannel.success();

        int exit =
                RuntimeOutputTransport.transportVersion(
                        versionBytes, stdout, stderr);

        CliTestSupport.assertEquals(0, exit, "version success exit changed");
        CliTestSupport.assertSame(
                versionBytes,
                stdout.observedArray(),
                "version array identity changed before writing");
        CliTestSupport.assertArrayEquals(
                unchanged, versionBytes, "version input bytes were mutated");
        assertSuccessfulChannel(stdout, versionBytes);
        assertUntouchedChannel(stderr);
        assertNotClosed(stdout, stderr);
    }

    public void testCheckSuccessPreservesPlannedExitAndEverySelectedPayload() {
        byte[][] payloads = selectedPayloads();
        CliTestSupport.assertEquals(
                3, payloads.length, "selected payload inventory changed");
        for (byte[] payload : payloads) {
            assertSuccessfulCheck(
                    ConfigurationResolvedCheckOutcome.complete(true, payload),
                    0,
                    payload);
            assertSuccessfulCheck(
                    ConfigurationResolvedCheckOutcome.complete(false, payload),
                    1,
                    payload);
        }
    }

    public void testPlannedExitTwoLeavesStdoutUntouchedAndTransportsExactDiagnostic() {
        DiagnosticV1 diagnostic = plannedDiagnostic();
        byte[] expected = DiagnosticV1Renderer.render(diagnostic);
        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcome.failure(diagnostic);
        RecordingChannel stdout = RecordingChannel.success();
        RecordingChannel stderr = RecordingChannel.success();

        int exit =
                RuntimeOutputTransport.transportCheck(outcome, stdout, stderr);

        CliTestSupport.assertEquals(2, exit, "planned failure exit changed");
        assertUntouchedChannel(stdout);
        assertSuccessfulChannel(stderr, expected);
        assertNotClosed(stdout, stderr);
    }

    public void testVersionWriteFailuresCoverEveryObservablePrefix() throws Exception {
        byte[] payload = VersionOutputV1Renderer.render("2.0.0");
        assertWriteFailureMatrix(
                payload,
                (stdout, stderr) ->
                        RuntimeOutputTransport.transportVersion(
                                payload, stdout, stderr));
    }

    public void testCheckWriteFailuresCoverEverySelectedPrefixAndExit() {
        for (byte[] payload : selectedPayloads()) {
            ConfigurationResolvedCheckOutcome clean =
                    ConfigurationResolvedCheckOutcome.complete(true, payload);
            ConfigurationResolvedCheckOutcome failing =
                    ConfigurationResolvedCheckOutcome.complete(false, payload);

            assertWriteFailureMatrix(
                    payload,
                    (stdout, stderr) ->
                            RuntimeOutputTransport.transportCheck(
                                    clean, stdout, stderr));
            assertWriteFailureMatrix(
                    payload,
                    (stdout, stderr) ->
                            RuntimeOutputTransport.transportCheck(
                                    failing, stdout, stderr));
        }
    }

    public void testVersionAndCheckFlushFailuresRemainExitTwoAfterFullBytes()
            throws Exception {
        byte[] versionBytes = VersionOutputV1Renderer.render("3.4.5");
        assertStdoutFlushFailure(
                versionBytes,
                (stdout, stderr) ->
                        RuntimeOutputTransport.transportVersion(
                                versionBytes, stdout, stderr));

        for (byte[] payload : selectedPayloads()) {
            ConfigurationResolvedCheckOutcome clean =
                    ConfigurationResolvedCheckOutcome.complete(true, payload);
            assertStdoutFlushFailure(
                    payload,
                    (stdout, stderr) ->
                            RuntimeOutputTransport.transportCheck(
                                    clean, stdout, stderr));

            ConfigurationResolvedCheckOutcome failing =
                    ConfigurationResolvedCheckOutcome.complete(false, payload);
            assertStdoutFlushFailure(
                    payload,
                    (stdout, stderr) ->
                            RuntimeOutputTransport.transportCheck(
                                    failing, stdout, stderr));
        }
    }

    public void testDiagnosticWriteFailuresCoverEveryObservablePrefix() {
        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcome.failure(
                        plannedDiagnostic());
        byte[] diagnostic = outcome.stderr();

        for (int prefix = 0; prefix <= diagnostic.length; prefix++) {
            RecordingChannel stdout = RecordingChannel.success();
            RecordingChannel stderr = RecordingChannel.failWriteAfter(prefix);

            int exit =
                    RuntimeOutputTransport.transportCheck(
                            outcome, stdout, stderr);

            CliTestSupport.assertEquals(
                    2, exit, "diagnostic write failure changed final exit");
            assertUntouchedChannel(stdout);
            CliTestSupport.assertArrayEquals(
                    Arrays.copyOf(diagnostic, prefix),
                    stderr.bytes(),
                    "diagnostic failure exposed a non-prefix byte");
            CliTestSupport.assertEquals(
                    1, stderr.writeCalls(), "diagnostic write was retried");
            CliTestSupport.assertEquals(
                    0,
                    stderr.flushCalls(),
                    "diagnostic flush ran after write failure");
            assertNotClosed(stdout, stderr);
        }
    }

    public void testDiagnosticFlushFailureRemainsExitTwoAfterFullDiagnostic() {
        ConfigurationResolvedCheckOutcome outcome =
                ConfigurationResolvedCheckOutcome.failure(
                        plannedDiagnostic());
        byte[] diagnostic = outcome.stderr();
        RecordingChannel stdout = RecordingChannel.success();
        RecordingChannel stderr = RecordingChannel.failFlush();

        int exit =
                RuntimeOutputTransport.transportCheck(outcome, stdout, stderr);

        CliTestSupport.assertEquals(
                2, exit, "diagnostic flush failure changed final exit");
        assertUntouchedChannel(stdout);
        CliTestSupport.assertArrayEquals(
                diagnostic,
                stderr.bytes(),
                "diagnostic flush failure changed complete bytes");
        CliTestSupport.assertEquals(
                1, stderr.writeCalls(), "diagnostic write count changed");
        CliTestSupport.assertEquals(
                1, stderr.flushCalls(), "diagnostic flush was retried");
        assertNotClosed(stdout, stderr);
    }

    public void testFollowingDiagnosticWriteFailuresCoverEveryObservablePrefix()
            throws Exception {
        byte[] payload = VersionOutputV1Renderer.render("4.0.0");
        for (int prefix = 0; prefix <= TOOL_FAILURE_BYTES.length; prefix++) {
            RecordingChannel stdout =
                    RecordingChannel.failWriteAfter(payload.length);
            RecordingChannel stderr = RecordingChannel.failWriteAfter(prefix);

            int exit =
                    RuntimeOutputTransport.transportVersion(
                            payload, stdout, stderr);

            CliTestSupport.assertEquals(
                    2, exit, "combined transport failure changed final exit");
            CliTestSupport.assertArrayEquals(
                    payload, stdout.bytes(), "full intended stdout prefix changed");
            CliTestSupport.assertEquals(
                    1, stdout.writeCalls(), "stdout write was retried");
            CliTestSupport.assertEquals(
                    0, stdout.flushCalls(), "stdout flushed after write failure");
            CliTestSupport.assertArrayEquals(
                    Arrays.copyOf(TOOL_FAILURE_BYTES, prefix),
                    stderr.bytes(),
                    "following diagnostic exposed a non-prefix byte");
            CliTestSupport.assertEquals(
                    1,
                    stderr.writeCalls(),
                    "following diagnostic write was retried");
            CliTestSupport.assertEquals(
                    0,
                    stderr.flushCalls(),
                    "following diagnostic flushed after write failure");
            assertNotClosed(stdout, stderr);
        }
    }

    public void testFollowingDiagnosticFlushFailureNeverRetriesOrSwitchesChannels()
            throws Exception {
        byte[] payload = VersionOutputV1Renderer.render("4.0.1");
        RecordingChannel stdout = RecordingChannel.failFlush();
        RecordingChannel stderr = RecordingChannel.failFlush();

        int exit =
                RuntimeOutputTransport.transportVersion(
                        payload, stdout, stderr);

        CliTestSupport.assertEquals(
                2, exit, "combined flush failure changed final exit");
        CliTestSupport.assertArrayEquals(
                payload, stdout.bytes(), "complete stdout bytes changed");
        CliTestSupport.assertEquals(
                1, stdout.writeCalls(), "stdout write count changed");
        CliTestSupport.assertEquals(
                1, stdout.flushCalls(), "stdout flush was retried");
        CliTestSupport.assertArrayEquals(
                TOOL_FAILURE_BYTES,
                stderr.bytes(),
                "following diagnostic bytes changed");
        CliTestSupport.assertEquals(
                1, stderr.writeCalls(), "diagnostic write count changed");
        CliTestSupport.assertEquals(
                1, stderr.flushCalls(), "diagnostic flush was retried");
        assertNotClosed(stdout, stderr);
    }

    public void testEveryRouteUsesTheRequiredCrossChannelOrder() throws Exception {
        byte[] payload = VersionOutputV1Renderer.render("4.0.2");

        List<String> successEvents = new ArrayList<>();
        int successExit =
                RuntimeOutputTransport.transportVersion(
                        payload,
                        OrderedChannel.success("stdout", successEvents),
                        OrderedChannel.success("stderr", successEvents));
        CliTestSupport.assertEquals(0, successExit, "success order changed exit");
        assertEvents(
                successEvents,
                "stdout.write",
                "stdout.flush");

        List<String> writeFailureEvents = new ArrayList<>();
        int writeFailureExit =
                RuntimeOutputTransport.transportVersion(
                        payload,
                        OrderedChannel.failWrite("stdout", writeFailureEvents),
                        OrderedChannel.success("stderr", writeFailureEvents));
        CliTestSupport.assertEquals(
                2, writeFailureExit, "write-failure order changed exit");
        assertEvents(
                writeFailureEvents,
                "stdout.write",
                "stderr.write",
                "stderr.flush");

        List<String> flushFailureEvents = new ArrayList<>();
        int flushFailureExit =
                RuntimeOutputTransport.transportVersion(
                        payload,
                        OrderedChannel.failFlush("stdout", flushFailureEvents),
                        OrderedChannel.success("stderr", flushFailureEvents));
        CliTestSupport.assertEquals(
                2, flushFailureExit, "flush-failure order changed exit");
        assertEvents(
                flushFailureEvents,
                "stdout.write",
                "stdout.flush",
                "stderr.write",
                "stderr.flush");

        List<String> plannedFailureEvents = new ArrayList<>();
        int plannedFailureExit =
                RuntimeOutputTransport.transportCheck(
                        ConfigurationResolvedCheckOutcome.failure(
                                plannedDiagnostic()),
                        OrderedChannel.success("stdout", plannedFailureEvents),
                        OrderedChannel.success("stderr", plannedFailureEvents));
        CliTestSupport.assertEquals(
                2, plannedFailureExit, "planned-failure order changed exit");
        assertEvents(
                plannedFailureEvents,
                "stderr.write",
                "stderr.flush");
    }

    private static void assertSuccessfulCheck(
            ConfigurationResolvedCheckOutcome outcome,
            int expectedExit,
            byte[] expectedBytes) {
        RecordingChannel stdout = RecordingChannel.success();
        RecordingChannel stderr = RecordingChannel.success();

        int exit =
                RuntimeOutputTransport.transportCheck(outcome, stdout, stderr);

        CliTestSupport.assertEquals(
                expectedExit, exit, "planned check exit changed");
        assertSuccessfulChannel(stdout, expectedBytes);
        assertUntouchedChannel(stderr);
        assertNotClosed(stdout, stderr);
    }

    private static void assertWriteFailureMatrix(
            byte[] payload, TransportInvocation invocation) {
        byte[] unchanged = payload.clone();
        for (int prefix = 0; prefix <= payload.length; prefix++) {
            RecordingChannel stdout = RecordingChannel.failWriteAfter(prefix);
            RecordingChannel stderr = RecordingChannel.success();

            int exit = invocation.invoke(stdout, stderr);

            CliTestSupport.assertEquals(
                    2, exit, "stdout write failure changed final exit");
            CliTestSupport.assertArrayEquals(
                    Arrays.copyOf(payload, prefix),
                    stdout.bytes(),
                    "stdout failure exposed a non-prefix byte");
            CliTestSupport.assertEquals(
                    1, stdout.writeCalls(), "stdout write was retried");
            CliTestSupport.assertEquals(
                    0,
                    stdout.flushCalls(),
                    "stdout flush ran after write failure");
            assertSuccessfulChannel(stderr, TOOL_FAILURE_BYTES);
            assertNotClosed(stdout, stderr);
        }
        CliTestSupport.assertArrayEquals(
                unchanged, payload, "transport mutated the success payload");
    }

    private static void assertStdoutFlushFailure(
            byte[] payload, TransportInvocation invocation) {
        byte[] unchanged = payload.clone();
        RecordingChannel stdout = RecordingChannel.failFlush();
        RecordingChannel stderr = RecordingChannel.success();

        int exit = invocation.invoke(stdout, stderr);

        CliTestSupport.assertEquals(
                2, exit, "stdout flush failure changed final exit");
        CliTestSupport.assertArrayEquals(
                payload,
                stdout.bytes(),
                "stdout flush failure changed complete bytes");
        CliTestSupport.assertEquals(
                1, stdout.writeCalls(), "stdout write count changed");
        CliTestSupport.assertEquals(
                1, stdout.flushCalls(), "stdout flush was retried");
        assertSuccessfulChannel(stderr, TOOL_FAILURE_BYTES);
        CliTestSupport.assertArrayEquals(
                unchanged, payload, "flush failure mutated the success payload");
        assertNotClosed(stdout, stderr);
    }

    private static void assertSuccessfulChannel(
            RecordingChannel channel, byte[] expectedBytes) {
        CliTestSupport.assertArrayEquals(
                expectedBytes, channel.bytes(), "channel bytes changed");
        CliTestSupport.assertEquals(
                1, channel.writeCalls(), "channel write count changed");
        CliTestSupport.assertEquals(
                1, channel.flushCalls(), "channel flush count changed");
    }

    private static void assertUntouchedChannel(RecordingChannel channel) {
        CliTestSupport.assertEquals(
                0, channel.bytes().length, "untouched channel received bytes");
        CliTestSupport.assertEquals(
                0, channel.writeCalls(), "untouched channel was written");
        CliTestSupport.assertEquals(
                0, channel.flushCalls(), "untouched channel was flushed");
    }

    private static void assertNotClosed(RecordingChannel... channels) {
        for (RecordingChannel channel : channels) {
            CliTestSupport.assertEquals(
                    0, channel.closeCalls(), "caller channel was closed");
        }
    }

    private static void assertEvents(List<String> actual, String... expected) {
        CliTestSupport.assertEquals(
                Arrays.asList(expected), actual, "channel event order changed");
    }

    private static byte[] text(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[][] selectedPayloads() {
        CanonicalReportV1 emptyReport = CanonicalReportV1.create(List.of());
        return new byte[][] {
            CanonicalReportV1TextRenderer.render(emptyReport),
            CanonicalReportV1JsonRenderer.render(emptyReport),
            CanonicalReportV1SarifRenderer.render(emptyReport)
        };
    }

    private static DiagnosticV1 plannedDiagnostic() {
        DiagnosticPathV1 path =
                DiagnosticPathV1.fromTrustedD017RelativePath(
                                "fixtures/synthetic.json")
                        .orElseThrow();
        return DiagnosticV1.withPath(DiagnosticCategoryV1.INVALID_INPUT, path);
    }

    @FunctionalInterface
    private interface TransportInvocation {
        int invoke(RecordingChannel stdout, RecordingChannel stderr);
    }

    private static final class RecordingChannel
            implements RuntimeOutputTransport.ByteChannel {
        private final ByteArrayOutputStream observed = new ByteArrayOutputStream();
        private final int writeFailurePrefix;
        private final boolean failFlush;
        private int writeCalls;
        private int flushCalls;
        private int closeCalls;
        private byte[] observedArray;

        private RecordingChannel(int writeFailurePrefix, boolean failFlush) {
            this.writeFailurePrefix = writeFailurePrefix;
            this.failFlush = failFlush;
        }

        static RecordingChannel success() {
            return new RecordingChannel(-1, false);
        }

        static RecordingChannel failWriteAfter(int prefix) {
            return new RecordingChannel(prefix, false);
        }

        static RecordingChannel failFlush() {
            return new RecordingChannel(-1, true);
        }

        @Override
        public void write(byte[] bytes) throws IOException {
            writeCalls++;
            observedArray = bytes;
            int length =
                    writeFailurePrefix < 0
                            ? bytes.length
                            : writeFailurePrefix;
            observed.write(bytes, 0, length);
            if (writeFailurePrefix >= 0) {
                throw new SyntheticTransportException();
            }
        }

        @Override
        public void flush() throws IOException {
            flushCalls++;
            if (failFlush) {
                throw new SyntheticTransportException();
            }
        }

        public void close() {
            closeCalls++;
        }

        byte[] bytes() {
            return observed.toByteArray();
        }

        byte[] observedArray() {
            return observedArray;
        }

        int writeCalls() {
            return writeCalls;
        }

        int flushCalls() {
            return flushCalls;
        }

        int closeCalls() {
            return closeCalls;
        }
    }

    private static final class SyntheticTransportException extends IOException {
        private SyntheticTransportException() {
            super((String) null);
        }

        @Override
        public synchronized Throwable fillInStackTrace() {
            return this;
        }
    }

    private static final class OrderedChannel
            implements RuntimeOutputTransport.ByteChannel {
        private final String name;
        private final List<String> events;
        private final FailurePoint failurePoint;

        private OrderedChannel(
                String name,
                List<String> events,
                FailurePoint failurePoint) {
            this.name = name;
            this.events = events;
            this.failurePoint = failurePoint;
        }

        static OrderedChannel success(String name, List<String> events) {
            return new OrderedChannel(name, events, FailurePoint.NONE);
        }

        static OrderedChannel failWrite(String name, List<String> events) {
            return new OrderedChannel(name, events, FailurePoint.WRITE);
        }

        static OrderedChannel failFlush(String name, List<String> events) {
            return new OrderedChannel(name, events, FailurePoint.FLUSH);
        }

        @Override
        public void write(byte[] bytes) throws IOException {
            events.add(name + ".write");
            if (failurePoint == FailurePoint.WRITE) {
                throw new SyntheticTransportException();
            }
        }

        @Override
        public void flush() throws IOException {
            events.add(name + ".flush");
            if (failurePoint == FailurePoint.FLUSH) {
                throw new SyntheticTransportException();
            }
        }
    }

    private enum FailurePoint {
        NONE,
        WRITE,
        FLUSH
    }
}
