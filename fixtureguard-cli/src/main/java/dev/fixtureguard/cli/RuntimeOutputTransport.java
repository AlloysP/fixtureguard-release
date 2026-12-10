package dev.fixtureguard.cli;

import java.io.IOException;

/**
 * Applies one already-rendered D020 outcome to caller-supplied output channels.
 */
final class RuntimeOutputTransport {
    private RuntimeOutputTransport() {}

    static int transportVersion(
            byte[] versionBytes, ByteChannel stdout, ByteChannel stderr) {
        return transportSuccess(versionBytes, 0, stdout, stderr);
    }

    static int transportCheck(
            ConfigurationResolvedCheckOutcome outcome,
            ByteChannel stdout,
            ByteChannel stderr) {
        int plannedExit = outcome.exitCode();
        if (plannedExit == 2) {
            return transportDiagnostic(outcome.stderr(), stderr);
        }
        return transportSuccess(
                outcome.stdout(), plannedExit, stdout, stderr);
    }

    private static int transportSuccess(
            byte[] stdoutBytes,
            int successExit,
            ByteChannel stdout,
            ByteChannel stderr) {
        try {
            stdout.write(stdoutBytes);
            stdout.flush();
            return successExit;
        } catch (IOException | RuntimeException ignored) {
            return transportDiagnostic(
                    DiagnosticV1Renderer.render(
                            DiagnosticV1.stdoutTransportFailure()),
                    stderr);
        }
    }

    private static int transportDiagnostic(
            byte[] diagnosticBytes, ByteChannel stderr) {
        try {
            stderr.write(diagnosticBytes);
            stderr.flush();
        } catch (IOException | RuntimeException ignored) {
            // Diagnostic transport failure cannot change the final exit.
        }
        return 2;
    }

    /**
     * One caller-owned byte channel. A successful {@link #write(byte[])} return
     * means that the complete supplied array was accepted.
     */
    interface ByteChannel {
        void write(byte[] bytes) throws IOException;

        void flush() throws IOException;
    }
}
