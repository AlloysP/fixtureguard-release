package dev.fixtureguard.cli;

/** One immutable, pre-rendered configuration-resolved check outcome. */
final class ConfigurationResolvedCheckOutcome {
    private final int exitCode;
    private final byte[] stdout;
    private final byte[] stderr;

    private ConfigurationResolvedCheckOutcome(
            int exitCode, byte[] stdout, byte[] stderr) {
        if (stdout == null || stderr == null) {
            throw new NullPointerException("channel payloads are required");
        }

        byte[] copiedStdout = stdout.clone();
        byte[] copiedStderr = stderr.clone();
        if (!isValidShape(exitCode, copiedStdout, copiedStderr)) {
            throw new IllegalArgumentException("invalid check outcome");
        }

        this.exitCode = exitCode;
        this.stdout = copiedStdout;
        this.stderr = copiedStderr;
    }

    static ConfigurationResolvedCheckOutcome complete(
            boolean clean, byte[] canonicalText) {
        return new ConfigurationResolvedCheckOutcome(
                clean ? 0 : 1, canonicalText, new byte[0]);
    }

    static ConfigurationResolvedCheckOutcome failure(DiagnosticV1 diagnostic) {
        return new ConfigurationResolvedCheckOutcome(
                2, new byte[0], DiagnosticV1Renderer.render(diagnostic));
    }

    int exitCode() {
        return exitCode;
    }

    byte[] stdout() {
        return stdout.clone();
    }

    byte[] stderr() {
        return stderr.clone();
    }

    private static boolean isValidShape(
            int exitCode, byte[] stdout, byte[] stderr) {
        if (exitCode == 0 || exitCode == 1) {
            return stdout.length > 0 && stderr.length == 0;
        }
        return exitCode == 2 && stdout.length == 0 && stderr.length > 0;
    }
}
