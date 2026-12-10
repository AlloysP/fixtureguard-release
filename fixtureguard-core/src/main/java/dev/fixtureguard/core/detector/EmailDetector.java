package dev.fixtureguard.core.detector;

import java.util.ArrayList;
import java.util.List;

final class EmailDetector {
    static final String ID = "email";

    private EmailDetector() {}

    static List<EmailCandidate> detect(String content) {
        if (content == null) {
            throw new NullPointerException("content");
        }

        List<EmailCandidate> candidates = new ArrayList<>();
        int index = 0;
        while (index < content.length()) {
            if (!isMalformedTokenEnvelopeCharacter(content.charAt(index))) {
                index++;
                continue;
            }

            int start = index;
            while (index < content.length()
                    && isMalformedTokenEnvelopeCharacter(content.charAt(index))) {
                index++;
            }
            int envelopeEnd = index;

            int separator = start;
            while (separator < envelopeEnd
                    && isLocalTokenCharacter(content.charAt(separator))) {
                separator++;
            }
            if (separator == start
                    || separator == envelopeEnd
                    || content.charAt(separator) != '@') {
                continue;
            }

            int candidateEnd = findDomainEnd(content, separator + 1, envelopeEnd);
            if (candidateEnd <= separator + 1) {
                continue;
            }

            int candidateStart = start;
            if (candidateEnd < envelopeEnd
                    && content.charAt(candidateStart) == '\''
                    && content.charAt(candidateEnd) == '\'') {
                candidateStart++;
            }

            if (separator > candidateStart
                    && !hasMalformedAdjacentContinuation(content, candidateStart, envelopeEnd)
                    && isCandidate(content, candidateStart, separator, candidateEnd)) {
                candidates.add(new EmailCandidate(candidateStart, candidateEnd));
            }
        }
        return List.copyOf(candidates);
    }

    private static int findDomainEnd(String content, int start, int envelopeEnd) {
        int end = start;
        while (end < envelopeEnd && isDomainTokenCharacter(content.charAt(end))) {
            end++;
        }
        if (end == envelopeEnd
                || (end + 1 == envelopeEnd
                        && isTerminalFixtureDelimiter(content.charAt(end)))) {
            return end;
        }
        return -1;
    }

    private static boolean isCandidate(String content, int start, int separator, int end) {
        int localLength = separator - start;
        int domainLength = end - separator - 1;
        if (localLength > 64 || domainLength > 253 || end - start > 254) {
            return false;
        }
        return isLocalPart(content, start, separator)
                && isDomain(content, separator + 1, end)
                && !ReservedEmailDomains.contains(content, separator + 1, end);
    }

    private static boolean isLocalPart(String content, int start, int end) {
        boolean previousDot = true;
        for (int index = start; index < end; index++) {
            char character = content.charAt(index);
            if (character == '.') {
                if (previousDot) {
                    return false;
                }
                previousDot = true;
            } else if (isAtext(character)) {
                previousDot = false;
            } else {
                return false;
            }
        }
        return !previousDot;
    }

    private static boolean isDomain(String content, int start, int end) {
        int labelLength = 0;
        boolean labelEndsWithHyphen = false;
        boolean finalLabelHasLetter = false;

        for (int index = start; index < end; index++) {
            char character = content.charAt(index);
            if (character == '.') {
                if (labelLength == 0 || labelEndsWithHyphen || labelLength > 63) {
                    return false;
                }
                labelLength = 0;
                labelEndsWithHyphen = false;
                finalLabelHasLetter = false;
                continue;
            }
            if (!isAsciiLetter(character)
                    && !isAsciiDigit(character)
                    && character != '-') {
                return false;
            }
            if (character == '-' && labelLength == 0) {
                return false;
            }
            labelLength++;
            if (labelLength > 63) {
                return false;
            }
            labelEndsWithHyphen = character == '-';
            if (isAsciiLetter(character)) {
                finalLabelHasLetter = true;
            }
        }
        return labelLength > 0 && !labelEndsWithHyphen && finalLabelHasLetter;
    }

    private static boolean hasMalformedAdjacentContinuation(
            String content, int start, int end) {
        return startsAfterEmbeddedSyntax(content, start) || endsBeforeEmbeddedSyntax(content, end);
    }

    private static boolean startsAfterEmbeddedSyntax(String content, int start) {
        if (start == 0 || !isMailboxSyntax(content.charAt(start - 1))) {
            return false;
        }
        if (content.charAt(start - 1) == '\\') {
            return true;
        }
        return start >= 2 && isStrongContinuation(content.charAt(start - 2));
    }

    private static boolean endsBeforeEmbeddedSyntax(String content, int end) {
        if (end >= content.length() || !isMailboxSyntax(content.charAt(end))) {
            return false;
        }
        if (content.charAt(end) == '\\'
                || content.charAt(end) == '('
                || content.charAt(end) == '[') {
            return true;
        }
        return end + 1 < content.length()
                && isStrongContinuation(content.charAt(end + 1));
    }

    private static boolean isMailboxSyntax(char character) {
        return character == '"'
                || character == '\\'
                || character == '('
                || character == ')'
                || character == '['
                || character == ']';
    }

    private static boolean isMalformedTokenEnvelopeCharacter(char character) {
        if (character == '@' || isLocalTokenCharacter(character)) {
            return true;
        }
        if (character <= 0x7f) {
            return false;
        }
        int type = Character.getType(character);
        return Character.isLetterOrDigit(character)
                || type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK
                || type == Character.SURROGATE;
    }

    private static boolean isLocalTokenCharacter(char character) {
        return character == '.' || isAtext(character);
    }

    private static boolean isDomainTokenCharacter(char character) {
        return isAsciiLetter(character)
                || isAsciiDigit(character)
                || character == '-'
                || character == '.';
    }

    private static boolean isTerminalFixtureDelimiter(char character) {
        return character == '!' || character == '?' || character == '\'';
    }

    private static boolean isStrongContinuation(char character) {
        if (isAsciiLetter(character)
                || isAsciiDigit(character)
                || character == '.'
                || character == '@') {
            return true;
        }
        if (character <= 0x7f) {
            return false;
        }
        int type = Character.getType(character);
        return Character.isLetterOrDigit(character)
                || type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK
                || type == Character.SURROGATE;
    }

    private static boolean isAtext(char character) {
        return isAsciiLetter(character)
                || isAsciiDigit(character)
                || switch (character) {
                    case '!', '#', '$', '%', '&', '\'', '*', '+', '-', '/', '=', '?', '^', '_',
                            '`', '{', '|', '}', '~' -> true;
                    default -> false;
                };
    }

    private static boolean isAsciiLetter(char character) {
        return character >= 'A' && character <= 'Z'
                || character >= 'a' && character <= 'z';
    }

    private static boolean isAsciiDigit(char character) {
        return character >= '0' && character <= '9';
    }
}
