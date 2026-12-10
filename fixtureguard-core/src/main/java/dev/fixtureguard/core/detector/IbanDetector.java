package dev.fixtureguard.core.detector;

import java.util.ArrayList;
import java.util.List;

final class IbanDetector {
    static final String ID = "iban";

    private IbanDetector() {}

    static List<IbanCandidate> detect(String content) {
        if (content == null) {
            throw new NullPointerException("content");
        }

        List<IbanCandidate> candidates = new ArrayList<>();
        int index = 0;
        while (index < content.length()) {
            int codePoint = content.codePointAt(index);
            if (!isStrongContinuation(codePoint)) {
                index += Character.charCount(codePoint);
                continue;
            }

            int start = index;
            int firstTokenEnd = findStrongTokenEnd(content, start);
            int envelopeEnd = firstTokenEnd;
            int end;
            if (isPrintPrefix(content, start, firstTokenEnd)) {
                end = findPrintCandidateEnd(content, start, firstTokenEnd);
                if (end < 0) {
                    envelopeEnd = findPrintEnvelopeEnd(content, firstTokenEnd);
                } else {
                    envelopeEnd = end;
                }
            } else {
                end = isCandidate(content, start, firstTokenEnd) ? firstTokenEnd : -1;
            }
            index = end >= 0 ? end : envelopeEnd;

            if (end >= 0 && !hasMalformedAdjacentContinuation(content, start, end)) {
                candidates.add(new IbanCandidate(start, end));
            }
        }
        return List.copyOf(candidates);
    }

    private static int findStrongTokenEnd(String content, int start) {
        int index = start;
        while (index < content.length()) {
            int codePoint = content.codePointAt(index);
            if (!isStrongContinuation(codePoint)) {
                break;
            }
            index += Character.charCount(codePoint);
        }
        return index;
    }

    private static boolean isPrintPrefix(String content, int start, int end) {
        return end - start == 4
                && isAsciiLetter(content.charAt(start))
                && isAsciiLetter(content.charAt(start + 1))
                && isAsciiDigit(content.charAt(start + 2))
                && isAsciiDigit(content.charAt(start + 3));
    }

    private static int findPrintEnvelopeEnd(String content, int firstTokenEnd) {
        int end = firstTokenEnd;
        int previousGroupLength = 4;
        while (previousGroupLength == 4
                && end < content.length()
                && content.charAt(end) == ' ') {
            int next = end;
            while (next < content.length() && content.charAt(next) == ' ') {
                next++;
            }
            if (next >= content.length()
                    || !isStrongContinuation(content.codePointAt(next))) {
                break;
            }
            int tokenEnd = findStrongTokenEnd(content, next);
            previousGroupLength = content.codePointCount(next, tokenEnd);
            end = tokenEnd;
        }
        return end;
    }

    private static int findPrintCandidateEnd(String content, int start, int firstTokenEnd) {
        int end = firstTokenEnd;
        int groupCount = 1;
        int normalizedLength = 4;
        int previousGroupLength = 4;

        while (previousGroupLength == 4
                && end < content.length()
                && content.charAt(end) == ' ') {
            int next = end + 1;
            if (next >= content.length()
                    || content.charAt(next) == ' '
                    || !isStrongContinuation(content.codePointAt(next))) {
                break;
            }

            int nextGroupEnd = findStrongTokenEnd(content, next);
            int nextGroupLength = content.codePointCount(next, nextGroupEnd);
            if (nextGroupLength > 4) {
                break;
            }
            if (groupCount == 9 || normalizedLength + nextGroupLength > 34) {
                return -1;
            }

            normalizedLength += nextGroupLength;
            groupCount++;
            previousGroupLength = nextGroupLength;
            end = nextGroupEnd;
        }
        return isCandidate(content, start, end) ? end : -1;
    }

    private static boolean isCandidate(String content, int start, int end) {
        return hasValidGrammar(content, start, end)
                && IbanMod97.isValid(content, start, end);
    }

    private static boolean hasValidGrammar(String content, int start, int end) {
        int normalizedLength = 0;
        int groupLength = 0;
        int groupCount = 1;
        boolean printForm = false;

        for (int index = start; index < end; index++) {
            char character = content.charAt(index);
            if (isAsciiLetter(character) || isAsciiDigit(character)) {
                if ((normalizedLength < 2 && !isAsciiLetter(character))
                        || (normalizedLength >= 2
                                && normalizedLength < 4
                                && !isAsciiDigit(character))) {
                    return false;
                }
                normalizedLength++;
                groupLength++;
                if (normalizedLength > 34 || printForm && groupLength > 4) {
                    return false;
                }
                continue;
            }
            if (character != ' ' || groupLength != 4) {
                return false;
            }
            printForm = true;
            groupCount++;
            if (groupCount > 9) {
                return false;
            }
            groupLength = 0;
        }

        if (normalizedLength < 15 || normalizedLength > 34) {
            return false;
        }
        return !printForm || groupCount >= 4 && groupLength >= 1 && groupLength <= 4;
    }

    private static boolean hasMalformedAdjacentContinuation(
            String content, int start, int end) {
        return startsInsideIdentifier(content, start) || endsInsideIdentifier(content, end);
    }

    private static boolean startsInsideIdentifier(String content, int start) {
        if (start == 0) {
            return false;
        }
        int previous = content.codePointBefore(start);
        if (isStrongContinuation(previous)) {
            return true;
        }
        if (!isIdentifierConnector(previous)) {
            return false;
        }

        int connectorStart = start;
        do {
            connectorStart -= Character.charCount(content.codePointBefore(connectorStart));
        } while (connectorStart > 0
                && isIdentifierConnector(content.codePointBefore(connectorStart)));
        return connectorStart > 0
                && isStrongContinuation(content.codePointBefore(connectorStart));
    }

    private static boolean endsInsideIdentifier(String content, int end) {
        if (end >= content.length()) {
            return false;
        }
        int next = content.codePointAt(end);
        if (isStrongContinuation(next)) {
            return true;
        }
        if (!isIdentifierConnector(next)) {
            return false;
        }

        int afterConnector = end;
        do {
            afterConnector += Character.charCount(content.codePointAt(afterConnector));
        } while (afterConnector < content.length()
                && isIdentifierConnector(content.codePointAt(afterConnector)));
        return afterConnector < content.length()
                && isStrongContinuation(content.codePointAt(afterConnector));
    }

    private static boolean isStrongContinuation(int codePoint) {
        int type = Character.getType(codePoint);
        return Character.isLetterOrDigit(codePoint)
                || type == Character.LETTER_NUMBER
                || type == Character.OTHER_NUMBER
                || type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK
                || type == Character.SURROGATE;
    }

    private static boolean isIdentifierConnector(int codePoint) {
        int type = Character.getType(codePoint);
        return codePoint == '.'
                || codePoint == ':'
                || codePoint == '/'
                || codePoint == '_'
                || codePoint == '-'
                || codePoint == '@'
                || codePoint == '\\'
                || codePoint == '!'
                || codePoint == '?'
                || type == Character.DASH_PUNCTUATION
                || type == Character.CONNECTOR_PUNCTUATION
                || type == Character.CURRENCY_SYMBOL
                || (type == Character.SPACE_SEPARATOR && codePoint != ' ');
    }

    private static boolean isAsciiLetter(char character) {
        return character >= 'A' && character <= 'Z'
                || character >= 'a' && character <= 'z';
    }

    private static boolean isAsciiDigit(char character) {
        return character >= '0' && character <= '9';
    }
}
