package dev.fixtureguard.core.detector;

import java.util.ArrayList;
import java.util.List;

final class PublicIpv4Detector {
    static final String ID = "public_ipv4";

    private PublicIpv4Detector() {}

    static List<PublicIpv4Candidate> detect(String content) {
        if (content == null) {
            throw new NullPointerException("content");
        }

        List<PublicIpv4Candidate> candidates = new ArrayList<>();
        int index = 0;
        while (index < content.length()) {
            int codePoint = content.codePointAt(index);
            if (!isAsciiDigit(codePoint)) {
                index += Character.charCount(codePoint);
                continue;
            }

            int start = index;
            int end = findDottedRunEnd(content, start);
            long packedAddress = parsePackedAddress(content, start, end);
            int malformedRightEnd = findMalformedRightEnd(content, end);
            if (packedAddress < 0
                    || startsInsideIdentifier(content, start)
                    || malformedRightEnd != end) {
                index = malformedRightEnd != end
                        ? malformedRightEnd
                        : findRejectedEnvelopeEnd(content, end);
                continue;
            }

            index = end;
            if (PublicIpv4Ranges.isEligible(packedAddress)) {
                candidates.add(new PublicIpv4Candidate(start, end));
            }
        }
        return List.copyOf(candidates);
    }

    private static int findDottedRunEnd(String content, int start) {
        int index = start;
        while (index < content.length()) {
            char character = content.charAt(index);
            if (!isAsciiDigit(character) && character != '.') {
                break;
            }
            index++;
        }
        return index;
    }

    private static long parsePackedAddress(String content, int start, int end) {
        long packedAddress = 0;
        int index = start;
        for (int octet = 0; octet < 4; octet++) {
            int value = 0;
            int digits = 0;
            boolean leadingZero = index < end && content.charAt(index) == '0';
            while (index < end && isAsciiDigit(content.charAt(index))) {
                if (digits == 3) {
                    return -1;
                }
                value = value * 10 + content.charAt(index) - '0';
                digits++;
                index++;
            }
            if (digits == 0 || value > 255 || leadingZero && digits > 1) {
                return -1;
            }
            packedAddress = packedAddress << 8 | value;
            if (octet == 3) {
                return index == end ? packedAddress : -1;
            }
            if (index >= end || content.charAt(index) != '.') {
                return -1;
            }
            index++;
        }
        return -1;
    }

    private static boolean startsInsideIdentifier(String content, int start) {
        if (start == 0) {
            return false;
        }
        int previous = content.codePointBefore(start);
        if (isStrongContinuation(previous)
                || isPeriodLike(previous)
                || previous == ':'
                || previous == '@'
                || previous == '\\'
                || previous == '_'
                || previous == '+'
                || previous == '-') {
            return true;
        }
        if (previous == '/' || !isIdentifierConnector(previous)) {
            return false;
        }

        int connectorStart = start;
        do {
            connectorStart -= Character.charCount(content.codePointBefore(connectorStart));
        } while (connectorStart > 0
                && isIdentifierConnector(content.codePointBefore(connectorStart)));
        return connectorStart > 0
                && (isStrongContinuation(content.codePointBefore(connectorStart))
                        || isPeriodLike(content.codePointBefore(connectorStart)));
    }

    private static int findMalformedRightEnd(String content, int end) {
        if (end >= content.length()) {
            return end;
        }
        int next = content.codePointAt(end);
        if (isStrongContinuation(next)
                || isPeriodLike(next)
                || next == '@'
                || next == '\\'
                || next == '_') {
            return findRejectedEnvelopeEnd(content, end);
        }
        if (next == ':') {
            return findMalformedColonEnd(content, end);
        }
        if (next == '/') {
            return findMalformedSlashEnd(content, end);
        }
        if (!isIdentifierConnector(next)) {
            return end;
        }

        int connectorEnd = findConnectorEnd(content, end);
        if (connectorEnd < content.length()) {
            int afterConnector = content.codePointAt(connectorEnd);
            if (isStrongContinuation(afterConnector) || isPeriodLike(afterConnector)) {
                return findRejectedEnvelopeEnd(content, end);
            }
        }
        return end;
    }

    private static int findMalformedColonEnd(String content, int end) {
        int portStart = end + 1;
        if (portStart >= content.length()) {
            return end;
        }
        int first = content.codePointAt(portStart);
        if (!isAsciiDigit(first)) {
            if (first == ':'
                    || first == '/'
                    || isStrongContinuation(first)
                    || isPeriodLike(first)
                    || isIdentifierConnector(first)) {
                return findRejectedEnvelopeEnd(content, end);
            }
            return end;
        }

        int portEnd = portStart;
        while (portEnd < content.length() && isAsciiDigit(content.charAt(portEnd))) {
            portEnd++;
        }
        if (portEnd >= content.length()) {
            return end;
        }

        int afterPort = content.codePointAt(portEnd);
        if (afterPort == ':'
                || isStrongContinuation(afterPort)
                || isPeriodLike(afterPort)
                || afterPort == '@'
                || afterPort == '\\'
                || afterPort == '_') {
            return findRejectedEnvelopeEnd(content, end);
        }
        if (isIdentifierConnector(afterPort)) {
            int connectorEnd = findConnectorEnd(content, portEnd);
            if (connectorEnd < content.length()) {
                int afterConnector = content.codePointAt(connectorEnd);
                if (isStrongContinuation(afterConnector) || isPeriodLike(afterConnector)) {
                    return findRejectedEnvelopeEnd(content, end);
                }
            }
        }
        return end;
    }

    private static int findMalformedSlashEnd(String content, int end) {
        int afterSlash = end;
        while (afterSlash < content.length() && content.charAt(afterSlash) == '/') {
            afterSlash++;
        }
        if (afterSlash >= content.length()) {
            return end;
        }
        int next = content.codePointAt(afterSlash);
        if (isNumericContinuation(next) || next == '+' || next == '-') {
            return findRejectedEnvelopeEnd(content, end);
        }
        return end;
    }

    private static int findRejectedEnvelopeEnd(String content, int start) {
        int index = start;
        while (index < content.length()) {
            int codePoint = content.codePointAt(index);
            if (isStrongContinuation(codePoint)
                    || isPeriodLike(codePoint)
                    || codePoint == ':'
                    || codePoint == '/'
                    || isIdentifierConnector(codePoint)) {
                index += Character.charCount(codePoint);
                continue;
            }
            break;
        }
        return index;
    }

    private static int findConnectorEnd(String content, int start) {
        int index = start;
        while (index < content.length()
                && isIdentifierConnector(content.codePointAt(index))) {
            index += Character.charCount(content.codePointAt(index));
        }
        return index;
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

    private static boolean isIdentifierConnector(int codePoint) {
        int type = Character.getType(codePoint);
        return codePoint == '_'
                || codePoint == '-'
                || codePoint == '+'
                || codePoint == '@'
                || codePoint == '\\'
                || codePoint == '!'
                || codePoint == '?'
                || type == Character.DASH_PUNCTUATION
                || type == Character.CONNECTOR_PUNCTUATION
                || type == Character.CURRENCY_SYMBOL
                || (type == Character.SPACE_SEPARATOR && codePoint != ' ');
    }

    private static boolean isPeriodLike(int codePoint) {
        return codePoint == '.'
                || codePoint == 0x2024
                || codePoint == 0x3002
                || codePoint == 0xfe52
                || codePoint == 0xff0e
                || codePoint == 0xff61;
    }

    private static boolean isAsciiDigit(int codePoint) {
        return codePoint >= '0' && codePoint <= '9';
    }
}
