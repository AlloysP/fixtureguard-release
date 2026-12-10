package dev.fixtureguard.cli;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public final class OutputStreamByteChannelTest {
    public void testWritesExactArrayOnceThenFlushesOnceWithoutClosing()
            throws Exception {
        RecordingOutputStream output = new RecordingOutputStream();
        OutputStreamByteChannel channel = new OutputStreamByteChannel(output);
        byte[] payload =
                bytes("fixtureguard.version.v1 artifactVersion=1.2.3\n");

        channel.write(payload);
        channel.flush();

        CliTestSupport.assertSame(
                payload, output.observedBytes(), "channel changed array identity");
        CliTestSupport.assertEquals(
                1, output.arrayWriteCalls(), "channel write count changed");
        CliTestSupport.assertEquals(
                0, output.scalarWriteCalls(), "channel used scalar writes");
        CliTestSupport.assertEquals(
                1, output.flushCalls(), "channel flush count changed");
        CliTestSupport.assertEquals(
                0, output.closeCalls(), "channel closed its stream");
    }

    public void testDistinctChannelsNeverSwitchOrCrossStreams()
            throws Exception {
        RecordingOutputStream firstOutput = new RecordingOutputStream();
        RecordingOutputStream secondOutput = new RecordingOutputStream();
        OutputStreamByteChannel first =
                new OutputStreamByteChannel(firstOutput);
        OutputStreamByteChannel second =
                new OutputStreamByteChannel(secondOutput);
        byte[] firstBytes = bytes("first");
        byte[] secondBytes = bytes("second");

        first.write(firstBytes);
        first.flush();
        second.write(secondBytes);
        second.flush();

        CliTestSupport.assertSame(
                firstBytes,
                firstOutput.observedBytes(),
                "first channel switched streams");
        CliTestSupport.assertSame(
                secondBytes,
                secondOutput.observedBytes(),
                "second channel switched streams");
        CliTestSupport.assertEquals(
                1, firstOutput.arrayWriteCalls(), "first stream write count changed");
        CliTestSupport.assertEquals(
                1,
                secondOutput.arrayWriteCalls(),
                "second stream write count changed");
    }

    public void testWriteFailureSkipsFlushAndPreservesD020Diagnostic()
            throws Exception {
        PrefixFailingOutputStream stdoutStream =
                new PrefixFailingOutputStream(7, false);
        RecordingOutputStream stderrStream = new RecordingOutputStream();
        byte[] payload =
                bytes("fixtureguard.version.v1 artifactVersion=1.2.3\n");

        int exit =
                RuntimeOutputTransport.transportVersion(
                        payload,
                        new OutputStreamByteChannel(stdoutStream),
                        new OutputStreamByteChannel(stderrStream));

        CliTestSupport.assertEquals(2, exit, "write failure exit changed");
        CliTestSupport.assertEquals(
                7, stdoutStream.bytes().length, "stdout prefix changed");
        CliTestSupport.assertEquals(
                1, stdoutStream.arrayWriteCalls(), "stdout write was retried");
        CliTestSupport.assertEquals(
                0, stdoutStream.flushCalls(), "stdout flushed after write failure");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=tool-failure\n",
                stderrStream.bytes(),
                "following diagnostic changed");
        CliTestSupport.assertEquals(
                1, stderrStream.arrayWriteCalls(), "diagnostic write count changed");
        CliTestSupport.assertEquals(
                1, stderrStream.flushCalls(), "diagnostic flush count changed");
    }

    public void testFlushFailureAfterFullBytesStillExitsTwo()
            throws Exception {
        PrefixFailingOutputStream stdoutStream =
                new PrefixFailingOutputStream(Integer.MAX_VALUE, true);
        RecordingOutputStream stderrStream = new RecordingOutputStream();
        byte[] payload =
                bytes("fixtureguard.version.v1 artifactVersion=2.3.4\n");

        int exit =
                RuntimeOutputTransport.transportVersion(
                        payload,
                        new OutputStreamByteChannel(stdoutStream),
                        new OutputStreamByteChannel(stderrStream));

        CliTestSupport.assertEquals(2, exit, "flush failure exit changed");
        CliTestSupport.assertArrayEquals(
                payload, stdoutStream.bytes(), "full stdout bytes changed");
        CliTestSupport.assertEquals(
                1, stdoutStream.arrayWriteCalls(), "stdout write count changed");
        CliTestSupport.assertEquals(
                1, stdoutStream.flushCalls(), "stdout flush was retried");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=tool-failure\n",
                stderrStream.bytes(),
                "flush-failure diagnostic changed");
    }

    public void testUncheckedFailuresFollowExistingTransportBoundary() {
        RecordingOutputStream stderrStream = new RecordingOutputStream();
        int exit =
                RuntimeOutputTransport.transportVersion(
                        bytes(
                                "fixtureguard.version.v1 artifactVersion=3.4.5\n"),
                        new OutputStreamByteChannel(
                                new RuntimeFailingOutputStream()),
                        new OutputStreamByteChannel(stderrStream));

        CliTestSupport.assertEquals(
                2, exit, "unchecked stream failure exit changed");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=tool-failure\n",
                stderrStream.bytes(),
                "unchecked stream failure diagnostic changed");
    }

    public void testFatalWriteAndFlushErrorsPropagateUnchanged()
            throws Exception {
        AssertionError writeFatal =
                new AssertionError("synthetic fatal stream write");
        OutputStreamByteChannel writeChannel =
                new OutputStreamByteChannel(
                        new FatalOutputStream(writeFatal, null));
        AssertionError observedWrite =
                CliTestSupport.assertThrows(
                        AssertionError.class,
                        () -> writeChannel.write(bytes("synthetic")),
                        "fatal stream write was converted");
        CliTestSupport.assertSame(
                writeFatal, observedWrite, "fatal write identity changed");

        AssertionError flushFatal =
                new AssertionError("synthetic fatal stream flush");
        OutputStreamByteChannel flushChannel =
                new OutputStreamByteChannel(
                        new FatalOutputStream(null, flushFatal));
        AssertionError observedFlush =
                CliTestSupport.assertThrows(
                        AssertionError.class,
                        flushChannel::flush,
                        "fatal stream flush was converted");
        CliTestSupport.assertSame(
                flushFatal, observedFlush, "fatal flush identity changed");
    }

    public void testNullStreamFailsBeforeAnyTransportActivity() {
        CliTestSupport.assertThrows(
                NullPointerException.class,
                () -> new OutputStreamByteChannel(null),
                "null stream was accepted");
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static class RecordingOutputStream extends OutputStream {
        private final ByteArrayOutputStream output =
                new ByteArrayOutputStream();
        private byte[] observedBytes;
        private int arrayWriteCalls;
        private int scalarWriteCalls;
        private int flushCalls;
        private int closeCalls;

        @Override
        public void write(int value) {
            scalarWriteCalls++;
            throw new AssertionError("channel used scalar stream writes");
        }

        @Override
        public void write(byte[] bytes) throws IOException {
            arrayWriteCalls++;
            observedBytes = bytes;
            output.write(bytes);
        }

        @Override
        public void flush() {
            flushCalls++;
        }

        @Override
        public void close() {
            closeCalls++;
        }

        byte[] observedBytes() {
            return observedBytes;
        }

        byte[] bytes() {
            return output.toByteArray();
        }

        int arrayWriteCalls() {
            return arrayWriteCalls;
        }

        int scalarWriteCalls() {
            return scalarWriteCalls;
        }

        int flushCalls() {
            return flushCalls;
        }

        int closeCalls() {
            return closeCalls;
        }
    }

    private static final class PrefixFailingOutputStream
            extends RecordingOutputStream {
        private final int prefix;
        private final boolean failFlush;

        private PrefixFailingOutputStream(int prefix, boolean failFlush) {
            this.prefix = prefix;
            this.failFlush = failFlush;
        }

        @Override
        public void write(byte[] bytes) throws IOException {
            int accepted = Math.min(prefix, bytes.length);
            super.write(copyPrefix(bytes, accepted));
            if (accepted < bytes.length) {
                throw new IOException("synthetic partial stream failure");
            }
        }

        @Override
        public void flush() {
            super.flush();
            if (failFlush) {
                throw new SyntheticRuntimeException();
            }
        }

        private static byte[] copyPrefix(byte[] bytes, int length) {
            byte[] prefix = new byte[length];
            for (int index = 0; index < length; index++) {
                prefix[index] = bytes[index];
            }
            return prefix;
        }
    }

    private static final class RuntimeFailingOutputStream
            extends OutputStream {
        @Override
        public void write(int value) {
            throw new AssertionError("channel used scalar stream writes");
        }

        @Override
        public void write(byte[] bytes) {
            throw new SyntheticRuntimeException();
        }
    }

    private static final class FatalOutputStream extends OutputStream {
        private final AssertionError writeFatal;
        private final AssertionError flushFatal;

        private FatalOutputStream(
                AssertionError writeFatal, AssertionError flushFatal) {
            this.writeFatal = writeFatal;
            this.flushFatal = flushFatal;
        }

        @Override
        public void write(int value) {
            throw new AssertionError("channel used scalar stream writes");
        }

        @Override
        public void write(byte[] bytes) {
            if (writeFatal != null) {
                throw writeFatal;
            }
        }

        @Override
        public void flush() {
            if (flushFatal != null) {
                throw flushFatal;
            }
        }
    }

    private static final class SyntheticRuntimeException
            extends RuntimeException {
        private SyntheticRuntimeException() {
            super(null, null, false, false);
        }
    }
}
