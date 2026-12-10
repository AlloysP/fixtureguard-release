package dev.fixtureguard.maven;

import dev.fixtureguard.core.config.ControlDocumentError;
import dev.fixtureguard.core.report.CanonicalTextV1StringEncoder;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.util.Objects;
import java.util.Optional;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;

/** Builds cause-free Maven exceptions from the closed D020 diagnostic grammar. */
final class MavenDiagnosticV1 {
    private MavenDiagnosticV1() {}

    static MojoFailureException failure(FixtureSelectionException failure) {
        Objects.requireNonNull(failure, "failure");
        return new MojoFailureException(render(failure.error(), failure.relativePath()));
    }

    static MojoFailureException failure(ControlDocumentError error) {
        return new MojoFailureException(render(error));
    }

    static MojoFailureException invalidConfigurationFailure() {
        return new MojoFailureException(renderCategory("invalid-configuration"));
    }

    static MojoExecutionException toolFailure() {
        return new MojoExecutionException(renderCategory("tool-failure"));
    }

    static String render(
            FixtureSelectionError error, Optional<String> trustedRelativePath) {
        Objects.requireNonNull(trustedRelativePath, "trustedRelativePath");
        String diagnostic = renderCategory(categoryToken(error));
        if ("omit".equals(pathDisposition(error))) {
            return diagnostic;
        }
        return trustedRelativePath
                .filter(MavenDiagnosticV1::isSafeRelativeCoordinate)
                .map(path -> diagnostic
                        + " path="
                        + CanonicalTextV1StringEncoder.encodeQuoted(path))
                .orElse(diagnostic);
    }

    static String render(ControlDocumentError error) {
        return renderCategory(categoryToken(error));
    }

    static String categoryToken(FixtureSelectionError error) {
        Objects.requireNonNull(error, "error");
        return switch (error) {
            case INVALID_CONTROL_LOCATION,
                    DIRECT_CONTROL_NOMINATION,
                    INVALID_REPOSITORY_ROOT,
                    INVALID_NOMINATION,
                    INVALID_CONFIGURATION -> "invalid-configuration";
            case MISSING_CONTROL_INPUT,
                    UNREADABLE_CONTROL_INPUT,
                    NONREGULAR_CONTROL_INPUT,
                    MISSING_NOMINATION,
                    UNREADABLE_INPUT -> "unavailable-input";
            case UNSUPPORTED_CONTROL_SYMLINK,
                    ESCAPING_CONTROL_SYMLINK,
                    UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                    UNSUPPORTED_SYMLINK,
                    ESCAPING_SYMLINK,
                    UNSUPPORTED_OVERSIZED_INPUT -> "unsupported-input";
            case INVALID_CONTROL_ENCODING, INVALID_CONTROL_YAML, INVALID_UTF8 ->
                    "invalid-input";
            case INVALID_WAIVER -> "invalid-waiver";
            case INCOMPLETE_CONTROL_INPUT, INCOMPLETE_IO -> "incomplete-input";
            case ZERO_SELECTED_FILES -> "no-supported-input";
        };
    }

    static String pathDisposition(FixtureSelectionError error) {
        Objects.requireNonNull(error, "error");
        return switch (error) {
            case INVALID_CONTROL_LOCATION,
                    INVALID_CONTROL_ENCODING,
                    INVALID_CONTROL_YAML,
                    INVALID_WAIVER,
                    INVALID_REPOSITORY_ROOT,
                    ZERO_SELECTED_FILES -> "omit";
            case MISSING_CONTROL_INPUT,
                    NONREGULAR_CONTROL_INPUT,
                    UNSUPPORTED_CONTROL_SYMLINK,
                    ESCAPING_CONTROL_SYMLINK,
                    UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                    DIRECT_CONTROL_NOMINATION,
                    MISSING_NOMINATION,
                    UNSUPPORTED_SYMLINK,
                    ESCAPING_SYMLINK,
                    INVALID_UTF8,
                    UNSUPPORTED_OVERSIZED_INPUT -> "eligible";
            case UNREADABLE_CONTROL_INPUT,
                    INVALID_CONFIGURATION,
                    INCOMPLETE_CONTROL_INPUT,
                    INVALID_NOMINATION,
                    UNREADABLE_INPUT,
                    INCOMPLETE_IO -> "path-scoped-only";
        };
    }

    static String categoryToken(ControlDocumentError error) {
        Objects.requireNonNull(error, "error");
        return switch (error) {
            case UNSUPPORTED_OVERSIZED_CONTROL_INPUT -> "unsupported-input";
            case INVALID_CONTROL_ENCODING, INVALID_CONTROL_YAML -> "invalid-input";
            case INVALID_CONFIGURATION -> "invalid-configuration";
            case INVALID_WAIVER -> "invalid-waiver";
        };
    }

    static String pathDisposition(ControlDocumentError error) {
        Objects.requireNonNull(error, "error");
        return switch (error) {
            case UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                    INVALID_CONTROL_ENCODING,
                    INVALID_CONTROL_YAML,
                    INVALID_CONFIGURATION,
                    INVALID_WAIVER -> "omit";
        };
    }

    private static String renderCategory(String token) {
        return "fixtureguard.diagnostic.v1 category=" + token;
    }

    private static boolean isSafeRelativeCoordinate(String candidate) {
        if (candidate == null || candidate.isEmpty()) {
            return false;
        }
        int segmentStart = 0;
        for (int index = 0; index <= candidate.length(); index++) {
            if (index == candidate.length() || candidate.charAt(index) == '/') {
                if (index == segmentStart) {
                    return false;
                }
                int segmentLength = index - segmentStart;
                if ((segmentLength == 1 && candidate.charAt(segmentStart) == '.')
                        || (segmentLength == 2
                                && candidate.charAt(segmentStart) == '.'
                                && candidate.charAt(segmentStart + 1) == '.')) {
                    return false;
                }
                segmentStart = index + 1;
                continue;
            }
            char character = candidate.charAt(index);
            if (Character.isHighSurrogate(character)) {
                if (index + 1 >= candidate.length()
                        || !Character.isLowSurrogate(candidate.charAt(index + 1))) {
                    return false;
                }
                index++;
            } else if (Character.isLowSurrogate(character)) {
                return false;
            }
        }
        return true;
    }
}
