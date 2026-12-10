package dev.fixtureguard.core.detector;

import java.util.ArrayList;
import java.util.List;

final class PaymentCardDetector {
    static final String ID = "payment_card";

    private PaymentCardDetector() {}

    static List<PaymentCardCandidate> detect(String content) {
        if (content == null) {
            throw new NullPointerException("content");
        }

        List<PaymentCardCandidate> candidates = new ArrayList<>();
        int index = 0;
        while (index < content.length()) {
            int codePoint = content.codePointAt(index);
            if (!isDecimalDigit(codePoint)) {
                index += Character.charCount(codePoint);
                continue;
            }

            int start = index;
            index = findEnvelopeEnd(content, start);
            int candidateEnd = trimTrailingSpaces(content, start, index);
            int separator = validatedSeparator(content, start, candidateEnd);
            if (separator >= 0
                    && !hasMalformedAdjacentContinuation(content, start, candidateEnd)
                    && passesLuhn(content, start, candidateEnd, separator)
                    && !SyntheticPaymentCards.contains(
                            content, start, candidateEnd, separator)) {
                candidates.add(new PaymentCardCandidate(start, candidateEnd));
            }
        }
        return List.copyOf(candidates);
    }

    private static int findEnvelopeEnd(String content, int start) {
        int index = start;
        while (index < content.length()) {
            int codePoint = content.codePointAt(index);
            if (isDecimalDigit(codePoint)) {
                index += Character.charCount(codePoint);
                continue;
            }
            if (codePoint == ' ' || codePoint == '-') {
                index++;
                continue;
            }
            break;
        }
        return index;
    }

    private static int trimTrailingSpaces(String content, int start, int end) {
        while (end > start && content.charAt(end - 1) == ' ') {
            end--;
        }
        return end;
    }

    private static int validatedSeparator(String content, int start, int end) {
        int separator = 0;
        int totalDigits = 0;
        int groupDigits = 0;
        int groupCount = 1;

        for (int index = start; index < end; index++) {
            char character = content.charAt(index);
            if (isAsciiDigit(character)) {
                totalDigits++;
                groupDigits++;
                if (totalDigits > 19 || (separator != 0 && groupDigits > 6)) {
                    return -1;
                }
                continue;
            }
            if (character != ' ' && character != '-') {
                return -1;
            }
            if (groupDigits < 3 || groupDigits > 6) {
                return -1;
            }
            if (separator == 0) {
                separator = character;
            } else if (character != separator) {
                return -1;
            }
            groupCount++;
            if (groupCount > 6) {
                return -1;
            }
            groupDigits = 0;
        }

        if (totalDigits < 13 || totalDigits > 19) {
            return -1;
        }
        if (separator != 0 && (groupDigits < 3 || groupDigits > 6 || groupCount < 2)) {
            return -1;
        }
        return separator;
    }

    private static boolean passesLuhn(String content, int start, int end, int separator) {
        int sum = 0;
        boolean doubleDigit = false;
        for (int index = end - 1; index >= start; index--) {
            char character = content.charAt(index);
            if (separator != 0 && character == separator) {
                continue;
            }
            int digit = character - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }

    private static boolean hasMalformedAdjacentContinuation(
            String content, int start, int end) {
        return startsInsideNumericSyntax(content, start) || endsInsideNumericSyntax(content, end);
    }

    private static boolean startsInsideNumericSyntax(String content, int start) {
        if (start == 0) {
            return false;
        }
        int previous = content.codePointBefore(start);
        if (isStrongContinuation(previous)
                || previous == '+'
                || previous == '-'
                || previous == '@'
                || previous == '\\') {
            return true;
        }
        if (!isNumericConnector(previous)) {
            return false;
        }
        int connectorStart = start;
        do {
            connectorStart -= Character.charCount(content.codePointBefore(connectorStart));
        } while (connectorStart > 0
                && isNumericConnector(content.codePointBefore(connectorStart)));
        return connectorStart > 0 && isDecimalDigit(content.codePointBefore(connectorStart));
    }

    private static boolean endsInsideNumericSyntax(String content, int end) {
        if (end >= content.length()) {
            return false;
        }
        int next = content.codePointAt(end);
        if (isStrongContinuation(next) || next == '+' || next == '@' || next == '\\') {
            return true;
        }
        if (!isNumericConnector(next)) {
            return false;
        }
        int afterConnector = end;
        do {
            afterConnector += Character.charCount(content.codePointAt(afterConnector));
        } while (afterConnector < content.length()
                && isNumericConnector(content.codePointAt(afterConnector)));
        return afterConnector < content.length()
                && isDecimalDigit(content.codePointAt(afterConnector));
    }

    private static boolean isStrongContinuation(int codePoint) {
        int type = Character.getType(codePoint);
        return Character.isLetterOrDigit(codePoint)
                || type == Character.LETTER_NUMBER
                || type == Character.OTHER_NUMBER
                || type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK
                || type == Character.CONNECTOR_PUNCTUATION
                || type == Character.SURROGATE;
    }

    private static boolean isNumericConnector(int codePoint) {
        int type = Character.getType(codePoint);
        return codePoint == '.'
                || codePoint == ':'
                || codePoint == '/'
                || type == Character.DASH_PUNCTUATION
                || type == Character.SPACE_SEPARATOR;
    }

    private static boolean isDecimalDigit(int codePoint) {
        return Character.getType(codePoint) == Character.DECIMAL_DIGIT_NUMBER;
    }

    private static boolean isAsciiDigit(char character) {
        return character >= '0' && character <= '9';
    }
}
