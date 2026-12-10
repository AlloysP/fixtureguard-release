package dev.fixtureguard.core.detector;

import java.util.ArrayList;
import java.util.List;

final class FrenchPhoneDetector {
    static final String ID = "fr_phone";

    private FrenchPhoneDetector() {}

    static List<FrenchPhoneCandidate> detect(String content) {
        if (content == null) {
            throw new NullPointerException("content");
        }

        List<FrenchPhoneCandidate> candidates = new ArrayList<>();
        int index = 0;
        while (index < content.length()) {
            int codePoint = content.codePointAt(index);
            if (codePoint != '+' && codePoint != '0') {
                index = isNumericContinuation(codePoint)
                        ? findRejectedEnvelopeEnd(content, index)
                        : index + Character.charCount(codePoint);
                continue;
            }

            int start = index;
            int end = parseCandidateEnd(content, start);
            if (end >= 0
                    && !startsInsideMalformedEnvelope(content, start)
                    && !endsInsideMalformedEnvelope(content, end)) {
                candidates.add(new FrenchPhoneCandidate(start, end));
                index = end;
            } else {
                int rejectedEnd = findRejectedEnvelopeEnd(content, start);
                index = rejectedEnd > start
                        ? rejectedEnd
                        : start + Character.charCount(codePoint);
            }
        }
        return List.copyOf(candidates);
    }

    private static int parseCandidateEnd(String content, int start) {
        if (content.charAt(start) == '+') {
            if (hasAsciiPrefix(content, start, '+', '3', '3')) {
                return parseInternationalEnd(content, start + 3);
            }
            return -1;
        }
        if (hasAsciiPrefix(content, start, '0', '0', '3', '3')) {
            return parseInternationalEnd(content, start + 4);
        }
        return parseNationalEnd(content, start);
    }

    private static int parseNationalEnd(String content, int start) {
        int contiguousEnd = start + 10;
        if (contiguousEnd <= content.length()
                && hasAsciiDigits(content, start, contiguousEnd)) {
            int firstNationalSignificantDigit = content.charAt(start + 1) - '0';
            int secondDigit = content.charAt(start + 2) - '0';
            return FrenchPhoneNumberPlan.isEligible(
                            firstNationalSignificantDigit, secondDigit)
                    ? contiguousEnd
                    : -1;
        }

        if (start + 2 >= content.length()
                || !isAsciiDigit(content.charAt(start + 1))) {
            return -1;
        }
        char separator = content.charAt(start + 2);
        if (!isAllowedSeparator(separator)) {
            return -1;
        }

        int index = start;
        int firstNationalSignificantDigit = -1;
        int secondDigit = -1;
        int normalizedIndex = 0;
        for (int group = 0; group < 5; group++) {
            for (int digit = 0; digit < 2; digit++) {
                if (index >= content.length()
                        || !isAsciiDigit(content.charAt(index))) {
                    return -1;
                }
                int value = content.charAt(index) - '0';
                if (normalizedIndex == 1) {
                    firstNationalSignificantDigit = value;
                } else if (normalizedIndex == 2) {
                    secondDigit = value;
                }
                normalizedIndex++;
                index++;
            }
            if (group < 4) {
                if (index >= content.length() || content.charAt(index) != separator) {
                    return -1;
                }
                index++;
            }
        }
        return FrenchPhoneNumberPlan.isEligible(
                        firstNationalSignificantDigit, secondDigit)
                ? index
                : -1;
    }

    private static int parseInternationalEnd(String content, int prefixEnd) {
        int contiguousEnd = prefixEnd + 9;
        if (contiguousEnd <= content.length()
                && hasAsciiDigits(content, prefixEnd, contiguousEnd)) {
            int firstNationalSignificantDigit = content.charAt(prefixEnd) - '0';
            int secondDigit = content.charAt(prefixEnd + 1) - '0';
            return FrenchPhoneNumberPlan.isEligible(
                            firstNationalSignificantDigit, secondDigit)
                    ? contiguousEnd
                    : -1;
        }

        if (prefixEnd >= content.length()) {
            return -1;
        }
        char separator = content.charAt(prefixEnd);
        if (!isAllowedSeparator(separator)) {
            return -1;
        }

        int index = prefixEnd + 1;
        if (index >= content.length() || !isAsciiDigit(content.charAt(index))) {
            return -1;
        }
        int firstNationalSignificantDigit = content.charAt(index) - '0';
        index++;
        if (index >= content.length() || content.charAt(index) != separator) {
            return -1;
        }
        index++;
        if (index >= content.length() || !isAsciiDigit(content.charAt(index))) {
            return -1;
        }
        int secondDigit = content.charAt(index) - '0';

        for (int group = 0; group < 4; group++) {
            for (int digit = 0; digit < 2; digit++) {
                if (index >= content.length()
                        || !isAsciiDigit(content.charAt(index))) {
                    return -1;
                }
                index++;
            }
            if (group < 3) {
                if (index >= content.length() || content.charAt(index) != separator) {
                    return -1;
                }
                index++;
            }
        }
        return FrenchPhoneNumberPlan.isEligible(
                        firstNationalSignificantDigit, secondDigit)
                ? index
                : -1;
    }

    private static boolean startsInsideMalformedEnvelope(String content, int start) {
        if (start == 0) {
            return false;
        }
        int previous = content.codePointBefore(start);
        if (isStrongContinuation(previous)
                || previous == '+'
                || previous == '-'
                || isPeriodLike(previous)
                || previous == '/'
                || previous == '@'
                || previous == '\\'
                || previous == '_') {
            return true;
        }
        if (previous == ':') {
            return !hasTelPrefix(content, start);
        }
        if (previous != ' ') {
            return isUnicodeConnector(previous);
        }

        int beforeSpaces = start;
        do {
            beforeSpaces--;
        } while (beforeSpaces > 0 && content.charAt(beforeSpaces - 1) == ' ');
        if (beforeSpaces == 0) {
            return false;
        }
        int before = content.codePointBefore(beforeSpaces);
        if (isNumericContinuation(before) || before == '+') {
            return true;
        }
        if (before == '-' || isPeriodLike(before) || before == ':') {
            return hasNumericBridgeBefore(content, beforeSpaces);
        }
        return before == '/';
    }

    private static boolean endsInsideMalformedEnvelope(String content, int end) {
        if (end >= content.length()) {
            return false;
        }
        int next = content.codePointAt(end);
        if (isStrongContinuation(next)
                || next == '+'
                || next == '@'
                || next == '\\'
                || next == '_') {
            return true;
        }
        if (next == '-') {
            return true;
        }
        if (next == ' ') {
            int afterSpaces = end;
            do {
                afterSpaces++;
            } while (afterSpaces < content.length()
                    && content.charAt(afterSpaces) == ' ');
            if (afterSpaces >= content.length()) {
                return false;
            }
            int after = content.codePointAt(afterSpaces);
            return isNumericContinuation(after)
                    || after == '+'
                    || after == '-'
                    || isPeriodLike(after)
                    || after == '/'
                    || after == ':';
        }
        if ((isPeriodLike(next) || next == ':')
                && separatesFollowingProse(content, end)) {
            return false;
        }
        if (isPeriodLike(next)
                || next == '/'
                || next == ':'
                || isUnicodeConnector(next)) {
            int connectorEnd = findConnectorEnd(content, end);
            return connectorEnd < content.length()
                    && isStrongContinuation(content.codePointAt(connectorEnd));
        }
        return false;
    }

    private static boolean hasNumericBridgeBefore(String content, int end) {
        int index = end;
        while (index > 0) {
            int codePoint = content.codePointBefore(index);
            if (codePoint != ' '
                    && codePoint != '-'
                    && !isPeriodLike(codePoint)
                    && codePoint != '/'
                    && codePoint != ':'
                    && !isUnicodeConnector(codePoint)) {
                return isNumericContinuation(codePoint) || codePoint == '+';
            }
            index -= Character.charCount(codePoint);
        }
        return false;
    }

    private static boolean separatesFollowingProse(String content, int punctuationStart) {
        int index = punctuationStart
                + Character.charCount(content.codePointAt(punctuationStart));
        if (index >= content.length() || content.charAt(index) != ' ') {
            return false;
        }
        do {
            index++;
        } while (index < content.length() && content.charAt(index) == ' ');
        return index < content.length() && Character.isLetter(content.codePointAt(index));
    }

    private static int findRejectedEnvelopeEnd(String content, int start) {
        int index = start;
        while (index < content.length()) {
            int codePoint = content.codePointAt(index);
            if (isStrongContinuation(codePoint)
                    || codePoint == '+'
                    || codePoint == '-'
                    || isPeriodLike(codePoint)
                    || codePoint == '/'
                    || codePoint == ':'
                    || codePoint == '@'
                    || codePoint == '\\'
                    || codePoint == '_'
                    || codePoint == '('
                    || codePoint == ')'
                    || isUnicodeConnector(codePoint)) {
                index += Character.charCount(codePoint);
                continue;
            }
            if (codePoint != ' ') {
                break;
            }

            int afterSpaces = index;
            do {
                afterSpaces++;
            } while (afterSpaces < content.length()
                    && content.charAt(afterSpaces) == ' ');
            if (afterSpaces >= content.length()) {
                break;
            }
            int after = content.codePointAt(afterSpaces);
            if (!isNumericContinuation(after)
                    && after != '+'
                    && after != '-'
                    && !isPeriodLike(after)
                    && after != '/'
                    && after != ':'
                    && !isUnicodeConnector(after)) {
                break;
            }
            index = afterSpaces;
        }
        return index;
    }

    private static int findConnectorEnd(String content, int start) {
        int index = start;
        while (index < content.length()) {
            int codePoint = content.codePointAt(index);
            if (codePoint != ' '
                    && codePoint != '-'
                    && !isPeriodLike(codePoint)
                    && codePoint != '/'
                    && codePoint != ':'
                    && !isUnicodeConnector(codePoint)) {
                break;
            }
            index += Character.charCount(codePoint);
        }
        return index;
    }

    private static boolean hasAsciiPrefix(
            String content, int start, char first, char second, char third) {
        return start + 3 <= content.length()
                && content.charAt(start) == first
                && content.charAt(start + 1) == second
                && content.charAt(start + 2) == third;
    }

    private static boolean hasAsciiPrefix(
            String content,
            int start,
            char first,
            char second,
            char third,
            char fourth) {
        return start + 4 <= content.length()
                && content.charAt(start) == first
                && content.charAt(start + 1) == second
                && content.charAt(start + 2) == third
                && content.charAt(start + 3) == fourth;
    }

    private static boolean hasAsciiDigits(String content, int start, int end) {
        for (int index = start; index < end; index++) {
            if (!isAsciiDigit(content.charAt(index))) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasTelPrefix(String content, int start) {
        return start >= 4
                && content.charAt(start - 1) == ':'
                && asciiEqualsIgnoreCase(content.charAt(start - 4), 't')
                && asciiEqualsIgnoreCase(content.charAt(start - 3), 'e')
                && asciiEqualsIgnoreCase(content.charAt(start - 2), 'l')
                && (start == 4
                        || !isTelPrefixContinuation(content.codePointBefore(start - 4)));
    }

    private static boolean isTelPrefixContinuation(int codePoint) {
        int type = Character.getType(codePoint);
        return isStrongContinuation(codePoint)
                || codePoint == '_'
                || codePoint == '+'
                || codePoint == '-'
                || isPeriodLike(codePoint)
                || codePoint == '/'
                || codePoint == '\\'
                || codePoint == '@'
                || codePoint == ':'
                || type == Character.DASH_PUNCTUATION
                || type == Character.CONNECTOR_PUNCTUATION;
    }

    private static boolean asciiEqualsIgnoreCase(char actual, char expectedLowercase) {
        return actual == expectedLowercase || actual == expectedLowercase - ('a' - 'A');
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

    private static boolean isNumericContinuation(int codePoint) {
        int type = Character.getType(codePoint);
        return Character.isDigit(codePoint)
                || type == Character.LETTER_NUMBER
                || type == Character.OTHER_NUMBER;
    }

    private static boolean isUnicodeConnector(int codePoint) {
        int type = Character.getType(codePoint);
        return type == Character.DASH_PUNCTUATION
                || type == Character.CONNECTOR_PUNCTUATION
                || type == Character.SPACE_SEPARATOR && codePoint != ' ';
    }

    private static boolean isPeriodLike(int codePoint) {
        return codePoint == '.'
                || codePoint == 0x2024
                || codePoint == 0x3002
                || codePoint == 0xfe52
                || codePoint == 0xff0e
                || codePoint == 0xff61;
    }

    private static boolean isAllowedSeparator(char character) {
        return character == ' ' || character == '-' || character == '.';
    }

    private static boolean isAsciiDigit(char character) {
        return character >= '0' && character <= '9';
    }
}
