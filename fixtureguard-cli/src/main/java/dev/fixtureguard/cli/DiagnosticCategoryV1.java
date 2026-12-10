package dev.fixtureguard.cli;

import java.util.Objects;

/** The closed public D020 diagnostic category-token inventory. */
public enum DiagnosticCategoryV1 {
    MALFORMED_USAGE("malformed-usage"),
    INVALID_CONFIGURATION("invalid-configuration"),
    INVALID_WAIVER("invalid-waiver"),
    UNAVAILABLE_INPUT("unavailable-input"),
    INVALID_INPUT("invalid-input"),
    UNSUPPORTED_INPUT("unsupported-input"),
    INCOMPLETE_INPUT("incomplete-input"),
    NO_SUPPORTED_INPUT("no-supported-input"),
    TOOL_FAILURE("tool-failure");

    private final String token;

    DiagnosticCategoryV1(String token) {
        this.token = Objects.requireNonNull(token, "token");
    }

    public String token() {
        return token;
    }
}
