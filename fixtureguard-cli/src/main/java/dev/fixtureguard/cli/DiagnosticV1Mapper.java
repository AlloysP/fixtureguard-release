package dev.fixtureguard.cli;

import dev.fixtureguard.core.config.ControlDocumentError;
import dev.fixtureguard.core.config.ControlDocumentException;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.util.Objects;
import java.util.Optional;

/**
 * Maps safe core failures to D020 diagnostics.
 *
 * <p>The configuration-resolved entry point is deliberately package-private because the
 * exception type itself does not prove that its optional path uses the D017-root-relative
 * coordinate. Its caller must supply only a failure propagated by the configuration-resolved
 * D017 pipeline.
 */
final class DiagnosticV1Mapper {
    private DiagnosticV1Mapper() {}

    static DiagnosticV1 mapConfigurationResolved(FixtureSelectionException failure) {
        Objects.requireNonNull(failure, "failure");
        return map(failure.error(), failure.relativePath());
    }

    static DiagnosticV1 mapDirectControlDocument(ControlDocumentException failure) {
        Objects.requireNonNull(failure, "failure");
        return map(failure.error());
    }

    static DiagnosticV1 map(
            FixtureSelectionError error,
            Optional<String> trustedD017RelativePath) {
        DiagnosticMappingV1 mapping = mapping(error);
        Objects.requireNonNull(trustedD017RelativePath, "trustedD017RelativePath");

        if (mapping.pathDisposition() == DiagnosticPathDisposition.OMIT) {
            return DiagnosticV1.categoryOnly(mapping.category());
        }

        return trustedD017RelativePath
                .flatMap(DiagnosticPathV1::fromTrustedD017RelativePath)
                .map(path -> DiagnosticV1.withPath(mapping.category(), path))
                .orElseGet(() -> DiagnosticV1.categoryOnly(mapping.category()));
    }

    static DiagnosticV1 map(ControlDocumentError error) {
        DiagnosticMappingV1 mapping = mapping(error);
        return DiagnosticV1.categoryOnly(mapping.category());
    }

    static DiagnosticMappingV1 mapping(FixtureSelectionError error) {
        Objects.requireNonNull(error, "error");
        return switch (error) {
            case INVALID_CONTROL_LOCATION ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_CONFIGURATION,
                            DiagnosticPathDisposition.OMIT);
            case MISSING_CONTROL_INPUT ->
                    fixed(
                            DiagnosticCategoryV1.UNAVAILABLE_INPUT,
                            DiagnosticPathDisposition.ELIGIBLE);
            case UNREADABLE_CONTROL_INPUT ->
                    fixed(
                            DiagnosticCategoryV1.UNAVAILABLE_INPUT,
                            DiagnosticPathDisposition.PATH_SCOPED_ONLY);
            case NONREGULAR_CONTROL_INPUT ->
                    fixed(
                            DiagnosticCategoryV1.UNAVAILABLE_INPUT,
                            DiagnosticPathDisposition.ELIGIBLE);
            case UNSUPPORTED_CONTROL_SYMLINK ->
                    fixed(
                            DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                            DiagnosticPathDisposition.ELIGIBLE);
            case ESCAPING_CONTROL_SYMLINK ->
                    fixed(
                            DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                            DiagnosticPathDisposition.ELIGIBLE);
            case UNSUPPORTED_OVERSIZED_CONTROL_INPUT ->
                    fixed(
                            DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                            DiagnosticPathDisposition.ELIGIBLE);
            case INVALID_CONTROL_ENCODING ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_INPUT,
                            DiagnosticPathDisposition.OMIT);
            case INVALID_CONTROL_YAML ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_INPUT,
                            DiagnosticPathDisposition.OMIT);
            case INVALID_CONFIGURATION ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_CONFIGURATION,
                            DiagnosticPathDisposition.PATH_SCOPED_ONLY);
            case INVALID_WAIVER ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_WAIVER,
                            DiagnosticPathDisposition.OMIT);
            case INCOMPLETE_CONTROL_INPUT ->
                    fixed(
                            DiagnosticCategoryV1.INCOMPLETE_INPUT,
                            DiagnosticPathDisposition.PATH_SCOPED_ONLY);
            case DIRECT_CONTROL_NOMINATION ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_CONFIGURATION,
                            DiagnosticPathDisposition.ELIGIBLE);
            case INVALID_REPOSITORY_ROOT ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_CONFIGURATION,
                            DiagnosticPathDisposition.OMIT);
            case INVALID_NOMINATION ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_CONFIGURATION,
                            DiagnosticPathDisposition.PATH_SCOPED_ONLY);
            case MISSING_NOMINATION ->
                    fixed(
                            DiagnosticCategoryV1.UNAVAILABLE_INPUT,
                            DiagnosticPathDisposition.ELIGIBLE);
            case UNREADABLE_INPUT ->
                    fixed(
                            DiagnosticCategoryV1.UNAVAILABLE_INPUT,
                            DiagnosticPathDisposition.PATH_SCOPED_ONLY);
            case UNSUPPORTED_SYMLINK ->
                    fixed(
                            DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                            DiagnosticPathDisposition.ELIGIBLE);
            case ESCAPING_SYMLINK ->
                    fixed(
                            DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                            DiagnosticPathDisposition.ELIGIBLE);
            case INVALID_UTF8 ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_INPUT,
                            DiagnosticPathDisposition.ELIGIBLE);
            case UNSUPPORTED_OVERSIZED_INPUT ->
                    fixed(
                            DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                            DiagnosticPathDisposition.ELIGIBLE);
            case ZERO_SELECTED_FILES ->
                    fixed(
                            DiagnosticCategoryV1.NO_SUPPORTED_INPUT,
                            DiagnosticPathDisposition.OMIT);
            case INCOMPLETE_IO ->
                    fixed(
                            DiagnosticCategoryV1.INCOMPLETE_INPUT,
                            DiagnosticPathDisposition.PATH_SCOPED_ONLY);
        };
    }

    static DiagnosticMappingV1 mapping(ControlDocumentError error) {
        Objects.requireNonNull(error, "error");
        return switch (error) {
            case UNSUPPORTED_OVERSIZED_CONTROL_INPUT ->
                    fixed(
                            DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                            DiagnosticPathDisposition.OMIT);
            case INVALID_CONTROL_ENCODING ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_INPUT,
                            DiagnosticPathDisposition.OMIT);
            case INVALID_CONTROL_YAML ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_INPUT,
                            DiagnosticPathDisposition.OMIT);
            case INVALID_CONFIGURATION ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_CONFIGURATION,
                            DiagnosticPathDisposition.OMIT);
            case INVALID_WAIVER ->
                    fixed(
                            DiagnosticCategoryV1.INVALID_WAIVER,
                            DiagnosticPathDisposition.OMIT);
        };
    }

    private static DiagnosticMappingV1 fixed(
            DiagnosticCategoryV1 category,
            DiagnosticPathDisposition pathDisposition) {
        return new DiagnosticMappingV1(category, pathDisposition);
    }
}
