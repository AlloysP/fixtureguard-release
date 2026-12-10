package dev.fixtureguard.core.selection;

import java.util.Objects;
import java.util.Optional;

/** A privacy-safe categorical failure that prevented complete selection or loading. */
public final class FixtureSelectionException extends Exception {
    private final FixtureSelectionError error;
    private final String relativePath;

    FixtureSelectionException(FixtureSelectionError error, String relativePath) {
        super(message(error, relativePath), null, false, true);
        this.error = Objects.requireNonNull(error, "error");
        this.relativePath = relativePath;
    }

    public FixtureSelectionError error() {
        return error;
    }

    public Optional<String> relativePath() {
        return Optional.ofNullable(relativePath);
    }

    private static String message(FixtureSelectionError error, String relativePath) {
        Objects.requireNonNull(error, "error");
        return relativePath == null ? error.name() : error.name() + " at " + relativePath;
    }
}
