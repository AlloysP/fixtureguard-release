package dev.fixtureguard.cli;

import java.util.Optional;

/** One already-established D017-root-relative diagnostic coordinate. */
final class DiagnosticPathV1 {
    private final String value;

    private DiagnosticPathV1(String value) {
        this.value = value;
    }

    static Optional<DiagnosticPathV1> fromTrustedD017RelativePath(String candidate) {
        if (!isValidCoordinate(candidate)) {
            return Optional.empty();
        }
        return Optional.of(new DiagnosticPathV1(candidate));
    }

    String value() {
        return value;
    }

    private static boolean isValidCoordinate(String candidate) {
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
