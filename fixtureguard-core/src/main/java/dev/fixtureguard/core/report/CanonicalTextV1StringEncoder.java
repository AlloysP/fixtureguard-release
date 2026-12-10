package dev.fixtureguard.core.report;

/** Encodes one string with the canonical text v1 quotation and escaping grammar. */
public final class CanonicalTextV1StringEncoder {
    private CanonicalTextV1StringEncoder() {}

    public static String encodeQuoted(String value) {
        if (value == null) {
            throw new NullPointerException("value is required");
        }
        if (!isWellFormedUnicode(value)) {
            throw new IllegalArgumentException("value contains invalid Unicode");
        }

        StringBuilder encoded = new StringBuilder();
        appendQuotedValidated(encoded, value);
        return encoded.toString();
    }

    static boolean isWellFormedUnicode(String value) {
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (Character.isHighSurrogate(character)) {
                if (index + 1 >= value.length()
                        || !Character.isLowSurrogate(value.charAt(index + 1))) {
                    return false;
                }
                index++;
            } else if (Character.isLowSurrogate(character)) {
                return false;
            }
        }
        return true;
    }

    static void appendQuotedValidated(StringBuilder encoded, String value) {
        encoded.append('"');
        for (int index = 0; index < value.length(); ) {
            int codePoint = value.codePointAt(index);
            switch (codePoint) {
                case '"' -> encoded.append("\\\"");
                case '\\' -> encoded.append("\\\\");
                case '\b' -> encoded.append("\\b");
                case '\t' -> encoded.append("\\t");
                case '\n' -> encoded.append("\\n");
                case '\f' -> encoded.append("\\f");
                case '\r' -> encoded.append("\\r");
                default -> {
                    if (mustUseUnicodeEscape(codePoint)) {
                        appendUnicodeEscape(encoded, codePoint);
                    } else {
                        encoded.appendCodePoint(codePoint);
                    }
                }
            }
            index += Character.charCount(codePoint);
        }
        encoded.append('"');
    }

    private static boolean mustUseUnicodeEscape(int codePoint) {
        return codePoint <= 0x001f
                || (codePoint >= 0x007f && codePoint <= 0x009f)
                || codePoint == 0x061c
                || codePoint == 0x200e
                || codePoint == 0x200f
                || (codePoint >= 0x2028 && codePoint <= 0x202e)
                || (codePoint >= 0x2066 && codePoint <= 0x2069);
    }

    private static void appendUnicodeEscape(StringBuilder encoded, int codePoint) {
        encoded.append("\\u");
        encoded.append(hexDigit((codePoint >>> 12) & 0x0f));
        encoded.append(hexDigit((codePoint >>> 8) & 0x0f));
        encoded.append(hexDigit((codePoint >>> 4) & 0x0f));
        encoded.append(hexDigit(codePoint & 0x0f));
    }

    private static char hexDigit(int value) {
        return (char) (value < 10 ? '0' + value : 'a' + value - 10);
    }
}
