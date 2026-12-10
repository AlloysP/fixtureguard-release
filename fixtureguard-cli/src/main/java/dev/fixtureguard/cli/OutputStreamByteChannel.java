package dev.fixtureguard.cli;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Objects;

/** A short-lived no-close bridge from an OutputStream to the D020 channel. */
final class OutputStreamByteChannel
        implements RuntimeOutputTransport.ByteChannel {
    private final OutputStream outputStream;

    OutputStreamByteChannel(OutputStream outputStream) {
        this.outputStream = Objects.requireNonNull(outputStream);
    }

    @Override
    public void write(byte[] bytes) throws IOException {
        outputStream.write(bytes);
    }

    @Override
    public void flush() throws IOException {
        outputStream.flush();
    }
}
