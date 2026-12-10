package dev.fixtureguard.cli;

/**
 * A fixed safe failure for missing or invalid caller-supplied CLI artifact-version data.
 *
 * <p>The rejected value is neither retained nor included in the message or diagnostic.
 */
public final class InvalidArtifactVersionException extends Exception {
    InvalidArtifactVersionException() {
        super("fixtureguard-cli artifact version is missing or invalid", null, false, false);
    }

    public DiagnosticV1 diagnostic() {
        return DiagnosticV1.missingOrInvalidArtifactVersion();
    }
}
