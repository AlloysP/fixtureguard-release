package dev.fixtureguard.core.detector;

final class ReservedEmailDomains {
    private ReservedEmailDomains() {}

    static boolean contains(String content, int domainStart, int domainEnd) {
        return isEqualOrSubdomain(content, domainStart, domainEnd, "example.com")
                || isEqualOrSubdomain(content, domainStart, domainEnd, "example.net")
                || isEqualOrSubdomain(content, domainStart, domainEnd, "example.org")
                || hasTopLevelLabel(content, domainStart, domainEnd, "example")
                || hasTopLevelLabel(content, domainStart, domainEnd, "test")
                || hasTopLevelLabel(content, domainStart, domainEnd, "invalid")
                || hasTopLevelLabel(content, domainStart, domainEnd, "localhost");
    }

    private static boolean isEqualOrSubdomain(
            String content, int start, int end, String reservedDomain) {
        int suffixStart = end - reservedDomain.length();
        if (suffixStart < start || !equalsAsciiIgnoreCase(content, suffixStart, end, reservedDomain)) {
            return false;
        }
        return suffixStart == start || content.charAt(suffixStart - 1) == '.';
    }

    private static boolean hasTopLevelLabel(
            String content, int start, int end, String reservedLabel) {
        int labelStart = end;
        while (labelStart > start && content.charAt(labelStart - 1) != '.') {
            labelStart--;
        }
        return equalsAsciiIgnoreCase(content, labelStart, end, reservedLabel);
    }

    private static boolean equalsAsciiIgnoreCase(
            String content, int start, int end, String expected) {
        if (end - start != expected.length()) {
            return false;
        }
        for (int index = 0; index < expected.length(); index++) {
            if (toLowerAscii(content.charAt(start + index)) != expected.charAt(index)) {
                return false;
            }
        }
        return true;
    }

    private static char toLowerAscii(char character) {
        return character >= 'A' && character <= 'Z'
                ? (char) (character + ('a' - 'A'))
                : character;
    }
}
