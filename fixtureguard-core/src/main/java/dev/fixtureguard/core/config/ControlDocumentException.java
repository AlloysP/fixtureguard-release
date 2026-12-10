package dev.fixtureguard.core.config;

import java.util.Objects;

/** A category-only failure that retains no control-document or parser data. */
public final class ControlDocumentException extends Exception {
    private final ControlDocumentError error;

    ControlDocumentException(ControlDocumentError error) {
        super(Objects.requireNonNull(error, "error").name(), null, false, false);
        this.error = error;
    }

    public ControlDocumentError error() {
        return error;
    }
}
