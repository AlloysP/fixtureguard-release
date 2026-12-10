package dev.fixtureguard.cli;

import java.util.Objects;
import java.util.Optional;

/** One immutable, complete D020 diagnostic value. */
public final class DiagnosticV1 {
    private final DiagnosticCategoryV1 category;
    private final DiagnosticPathV1 path;

    private DiagnosticV1(
            DiagnosticCategoryV1 category,
            DiagnosticPathV1 path) {
        this.category = Objects.requireNonNull(category, "category");
        this.path = path;
    }

    static DiagnosticV1 categoryOnly(DiagnosticCategoryV1 category) {
        return new DiagnosticV1(category, null);
    }

    static DiagnosticV1 withPath(
            DiagnosticCategoryV1 category,
            DiagnosticPathV1 path) {
        return new DiagnosticV1(category, Objects.requireNonNull(path, "path"));
    }

    public static DiagnosticV1 malformedUsage() {
        return categoryOnly(DiagnosticCategoryV1.MALFORMED_USAGE);
    }

    public static DiagnosticV1 missingOrInvalidArtifactVersion() {
        return categoryOnly(DiagnosticCategoryV1.TOOL_FAILURE);
    }

    public static DiagnosticV1 stdoutTransportFailure() {
        return categoryOnly(DiagnosticCategoryV1.TOOL_FAILURE);
    }

    public static DiagnosticV1 diagnosticTransportFailure() {
        return categoryOnly(DiagnosticCategoryV1.TOOL_FAILURE);
    }

    public static DiagnosticV1 unexpectedToolFailure() {
        return categoryOnly(DiagnosticCategoryV1.TOOL_FAILURE);
    }

    public DiagnosticCategoryV1 category() {
        return category;
    }

    public Optional<String> path() {
        return path == null ? Optional.empty() : Optional.of(path.value());
    }
}
