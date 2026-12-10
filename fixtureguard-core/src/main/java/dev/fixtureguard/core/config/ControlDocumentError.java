package dev.fixtureguard.core.config;

/** Fixed safe categories for failures at the bounded control-document parsing boundary. */
public enum ControlDocumentError {
    UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
    INVALID_CONTROL_ENCODING,
    INVALID_CONTROL_YAML,
    INVALID_CONFIGURATION,
    INVALID_WAIVER
}
