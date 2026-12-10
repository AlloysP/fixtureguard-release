package dev.fixtureguard.cli;

import static java.nio.charset.StandardCharsets.UTF_8;

/** Validates and renders the caller-supplied D020 CLI artifact version. */
public final class VersionOutputV1Renderer {
    private VersionOutputV1Renderer() {}

    public static byte[] render(String artifactVersion)
            throws InvalidArtifactVersionException {
        if (!isValidVersionToken(artifactVersion)) {
            throw new InvalidArtifactVersionException();
        }
        return ("fixtureguard.version.v1 artifactVersion=" + artifactVersion + '\n')
                .getBytes(UTF_8);
    }

    private static boolean isValidVersionToken(String value) {
        if (value == null) {
            return false;
        }

        int index = consumeNumericIdentifier(value, 0);
        if (index < 0 || index >= value.length() || value.charAt(index) != '.') {
            return false;
        }
        index = consumeNumericIdentifier(value, index + 1);
        if (index < 0 || index >= value.length() || value.charAt(index) != '.') {
            return false;
        }
        index = consumeNumericIdentifier(value, index + 1);
        if (index < 0) {
            return false;
        }
        if (index == value.length()) {
            return true;
        }
        if (value.charAt(index) != '-') {
            return false;
        }
        return hasValidPrerelease(value, index + 1);
    }

    private static int consumeNumericIdentifier(String value, int start) {
        if (start >= value.length() || !isAsciiDigit(value.charAt(start))) {
            return -1;
        }
        if (value.charAt(start) == '0') {
            int next = start + 1;
            if (next < value.length() && isAsciiDigit(value.charAt(next))) {
                return -1;
            }
            return next;
        }

        int index = start + 1;
        while (index < value.length() && isAsciiDigit(value.charAt(index))) {
            index++;
        }
        return index;
    }

    private static boolean hasValidPrerelease(String value, int start) {
        if (start >= value.length()) {
            return false;
        }

        int identifierStart = start;
        boolean numeric = true;
        for (int index = start; index <= value.length(); index++) {
            if (index == value.length() || value.charAt(index) == '.') {
                if (index == identifierStart) {
                    return false;
                }
                if (numeric
                        && index - identifierStart > 1
                        && value.charAt(identifierStart) == '0') {
                    return false;
                }
                identifierStart = index + 1;
                numeric = true;
                continue;
            }

            char character = value.charAt(index);
            if (!isPrereleaseCharacter(character)) {
                return false;
            }
            if (!isAsciiDigit(character)) {
                numeric = false;
            }
        }
        return identifierStart == value.length() + 1;
    }

    private static boolean isPrereleaseCharacter(char character) {
        return isAsciiDigit(character)
                || (character >= 'A' && character <= 'Z')
                || (character >= 'a' && character <= 'z')
                || character == '-';
    }

    private static boolean isAsciiDigit(char character) {
        return character >= '0' && character <= '9';
    }
}
