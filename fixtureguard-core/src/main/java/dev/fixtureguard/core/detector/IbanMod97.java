package dev.fixtureguard.core.detector;

final class IbanMod97 {
    private IbanMod97() {}

    static boolean isValid(String content, int start, int end) {
        int afterFirstFour = start;
        int normalizedCharacters = 0;
        while (normalizedCharacters < 4) {
            if (content.charAt(afterFirstFour) != ' ') {
                normalizedCharacters++;
            }
            afterFirstFour++;
        }

        int remainder = appendRange(content, afterFirstFour, end, 0);
        remainder = appendRange(content, start, afterFirstFour, remainder);
        return remainder == 1;
    }

    private static int appendRange(String content, int start, int end, int remainder) {
        for (int index = start; index < end; index++) {
            char character = content.charAt(index);
            if (character == ' ') {
                continue;
            }
            if (character >= '0' && character <= '9') {
                remainder = appendDigit(remainder, character - '0');
                continue;
            }

            int letterValue = character >= 'a'
                    ? character - 'a' + 10
                    : character - 'A' + 10;
            remainder = appendDigit(remainder, letterValue / 10);
            remainder = appendDigit(remainder, letterValue % 10);
        }
        return remainder;
    }

    private static int appendDigit(int remainder, int digit) {
        return (remainder * 10 + digit) % 97;
    }
}
