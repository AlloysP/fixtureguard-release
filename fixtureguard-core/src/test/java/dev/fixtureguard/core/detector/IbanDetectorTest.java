package dev.fixtureguard.core.detector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class IbanDetectorTest {
    @Test
    void acceptsEverySupportedNormalizedLengthAndPrintForm() {
        for (int length = 15; length <= 34; length++) {
            String contiguous = validValue(length, length);
            String lowercase = asciiCase(contiguous, false);
            String mixedCase = alternatingCase(contiguous);
            String printed = printForm(contiguous);

            assertOnlyCandidate(contiguous, contiguous);
            assertOnlyCandidate(lowercase, lowercase);
            assertOnlyCandidate(mixedCase, mixedCase);
            assertOnlyCandidate(printed, printed);
        }
    }

    @Test
    void acceptsAsciiCaseVariantsAndSyntheticPrefixes() {
        String uppercase = validValue(22, 101, "QX");
        String lowercase = asciiCase(uppercase, false);
        String mixedCase = alternatingCase(uppercase);
        String syntheticPrefix = validValue(27, 102, "ZZ");

        assertOnlyCandidate(uppercase, uppercase);
        assertOnlyCandidate(lowercase, lowercase);
        assertOnlyCandidate(mixedCase, mixedCase);
        assertOnlyCandidate(printForm(lowercase), printForm(lowercase));
        assertOnlyCandidate(syntheticPrefix, syntheticPrefix);
    }

    @Test
    void detectsAtContentEdgesAndAcrossFixturePunctuation() {
        String edge = validValue(15, 111);
        String expected = printForm(validValue(22, 112));
        assertOnlyCandidate(edge, edge);

        List<String> fixtures = List.of(
                "{\"iban\":\"" + expected + "\"}",
                "iban: " + expected + "\nnext: value",
                "<iban>" + expected + "</iban>",
                "iban=" + expected,
                "name," + expected + ",next",
                "text (" + expected + ").",
                "IBAN: " + expected + "\r\n",
                "VALUES ('" + expected + "');");

        for (String fixture : fixtures) {
            assertOnlyCandidate(fixture, expected);
        }
    }

    @Test
    void distinguishesTerminalPunctuationFromIdentifierContinuation() {
        String expected = validValue(24, 121);

        for (String delimiter : List.of(".", ":", "/", "-", "!", "?", "$", "\u20ac")) {
            assertOnlyCandidate(expected + delimiter, expected);
            assertTrue(IbanDetector.detect(expected + delimiter + "suffix").isEmpty());
            assertTrue(IbanDetector.detect("prefix" + delimiter + expected).isEmpty());
        }
    }

    @Test
    void returnsImmutableOrderedNonOverlappingDeterministicResults() {
        String first = validValue(15, 131);
        String second = printForm(validValue(22, 132));
        String third = validValue(34, 133);
        String content = first + ", " + second + "; " + third;

        List<IbanCandidate> candidates = IbanDetector.detect(content);

        assertTrue(candidates.size() == 3);
        assertTrue(candidates.get(0).startInclusive() < candidates.get(1).startInclusive());
        assertTrue(candidates.get(1).startInclusive() < candidates.get(2).startInclusive());
        assertTrue(candidates.get(0).endExclusive() <= candidates.get(1).startInclusive());
        assertTrue(candidates.get(1).endExclusive() <= candidates.get(2).startInclusive());
        assertEquals(candidates, IbanDetector.detect(content));
        assertEquals(candidates, IbanDetector.detect(content));
        assertThrows(
                UnsupportedOperationException.class,
                () -> candidates.add(new IbanCandidate(0, 1)));
    }

    @Test
    void reportsUtf16OffsetsAndExcludesFixtureWhitespace() {
        String prefix = "\ud83d\ude03 note: ";
        String expected = printForm(validValue(19, 141));
        String content = prefix + expected + "   ";

        List<IbanCandidate> candidates = IbanDetector.detect(content);

        assertTrue(candidates.size() == 1);
        assertCandidate(content, candidates.getFirst(), prefix.length(), expected);
        assertTrue(candidates.getFirst().endExclusive() == prefix.length() + expected.length());
        assertOnlyCandidate("  " + expected + "   ", expected);
        assertOnlyCandidate(prefix + expected + " next", expected);
    }

    @Test
    void stopsPrintCandidatesBeforeUnrelatedAsciiWhitespace() {
        for (int length = 16; length <= 32; length += 4) {
            String expected = printForm(validValue(length, 145 + length));

            assertOnlyCandidate(expected + " details", expected);
        }
    }

    @Test
    void rejectsPlausiblePrintContinuationsWithoutPrefixRecovery() {
        String candidate = validValue(16, 181);
        for (int continuationLength = 1; continuationLength <= 4; continuationLength++) {
            String continuation = invalidContinuation(candidate, continuationLength);

            assertTrue(
                    IbanDetector.detect(printForm(candidate) + " " + continuation).isEmpty());
        }

        String maximumFullGroupPrefix = validValue(32, 182);
        assertTrue(
                IbanDetector.detect(printForm(maximumFullGroupPrefix) + " ABC").isEmpty());
    }

    @Test
    void measuresSupplementaryPrintContinuationsInCodePoints() {
        String candidate = validValue(16, 183);
        String printed = printForm(candidate);
        String supplementaryLetter = new String(Character.toChars(0x10400));
        String supplementaryDigit = new String(Character.toChars(0x1d7ce));

        assertTrue(
                IbanDetector.detect(printed + " " + supplementaryLetter.repeat(3)).isEmpty());
        assertTrue(
                IbanDetector.detect(printed + " " + supplementaryDigit.repeat(4)).isEmpty());
        assertOnlyCandidate(printed + " " + supplementaryLetter.repeat(5), printed);
    }

    @Test
    void rejectsCheckDigitMutationsAtEveryLength() {
        for (int length = 15; length <= 34; length++) {
            String candidate = validValue(length, 150 + length);
            String firstCheckMutation = invalidMutation(candidate, 2);
            String secondCheckMutation = invalidMutation(candidate, 3);

            assertTrue(referenceRemainder(firstCheckMutation) != 1);
            assertTrue(referenceRemainder(secondCheckMutation) != 1);
            assertTrue(IbanDetector.detect(firstCheckMutation).isEmpty());
            assertTrue(IbanDetector.detect(secondCheckMutation).isEmpty());
        }
    }

    @Test
    void rejectsChecksumMutationsAcrossStructuralRegions() {
        String candidate = validValue(26, 181);
        int[] positions = {
            0,
            1,
            2,
            3,
            4,
            candidate.length() / 2,
            candidate.length() - 1
        };

        for (int position : positions) {
            String mutation = invalidMutation(candidate, position);
            assertTrue(referenceRemainder(mutation) != 1);
            assertTrue(IbanDetector.detect(mutation).isEmpty());
        }
    }

    @Test
    void rejectsWrongChecksumOrderAndLetterExpansion() {
        for (int mode = 0; mode < 4; mode++) {
            String candidate = wrongAlgorithmValue(23 + mode, 190 + mode, mode);

            assertTrue(wrongRemainder(candidate, mode) == 1);
            assertTrue(referenceRemainder(candidate) != 1);
            assertTrue(IbanDetector.detect(candidate).isEmpty());
        }
    }

    @Test
    void enforcesNormalizedLengthBoundsWithoutRecovery() {
        String eligible = validValue(22, 211);
        String suffixExtended = invalidSuffixExtension(eligible);

        assertTrue(IbanDetector.detect(validValue(14, 212)).isEmpty());
        assertTrue(IbanDetector.detect(validValue(35, 213)).isEmpty());
        assertTrue(IbanDetector.detect(validValue(48, 214)).isEmpty());
        assertTrue(IbanDetector.detect("A" + eligible).isEmpty());
        assertTrue(referenceRemainder(suffixExtended) != 1);
        assertTrue(IbanDetector.detect(suffixExtended).isEmpty());
        assertTrue(IbanDetector.detect("PREFIX" + eligible + "SUFFIX").isEmpty());
        assertTrue(IbanDetector.detect(printForm(validValue(35, 215))).isEmpty());
    }

    @Test
    void rejectsInvalidStructuralPositionsAndBbanPunctuation() {
        String candidate = validValue(24, 221);
        List<String> malformed = new ArrayList<>();
        malformed.add(replaceAt(candidate, 0, "7"));
        malformed.add(replaceAt(candidate, 1, "8"));
        malformed.add(replaceAt(candidate, 2, "A"));
        malformed.add(replaceAt(candidate, 3, "Z"));
        for (String punctuation : List.of(".", ":", "/", "_", "-", "$", "\u0000")) {
            malformed.add(replaceAt(candidate, 9, punctuation));
        }

        assertNone(malformed);
    }

    @Test
    void rejectsMalformedPrintSpacingAndGroups() {
        String candidate15 = validValue(15, 231);
        String candidate17 = validValue(17, 232);
        String candidate34 = validValue(34, 233);
        String printed = printForm(candidate17);
        int firstSpace = printed.indexOf(' ');

        List<String> malformed = List.of(
                grouped(candidate15, ' ', 3, 4, 4, 4),
                grouped(candidate15, ' ', 5, 4, 3, 3),
                grouped(candidate15, ' ', 4, 3, 4, 4),
                grouped(candidate15, ' ', 4, 4, 7),
                grouped(candidate17, ' ', 4, 4, 4, 5),
                grouped(candidate34, ' ', 4, 4, 4, 4, 3, 3, 3, 3, 3, 3),
                replaceAt(printed, firstSpace, "  "),
                replaceAt(printed, firstSpace, "\t"),
                replaceAt(printed, firstSpace, "\n"),
                replaceAt(printed, firstSpace, "\u00a0"),
                replaceAt(printed, firstSpace, "\u2003"),
                printed.replace(' ', '-'),
                replaceAt(printed, firstSpace, "-"));

        assertNone(malformed);
    }

    @Test
    void rejectsLargerAsciiAndConnectorBridgedEnvelopes() {
        String candidate = validValue(25, 241);
        assertTrue(IbanDetector.detect("A" + candidate).isEmpty());
        assertTrue(IbanDetector.detect(candidate + "7").isEmpty());

        List<String> connectors =
                List.of(
                        ".",
                        ":",
                        "/",
                        "_",
                        "-",
                        "--",
                        "$",
                        "\u20ac",
                        "\u2014",
                        "\u203f",
                        "\u00a0",
                        "\u2007",
                        "!",
                        "?",
                        "@",
                        "\\");
        for (String connector : connectors) {
            assertTrue(IbanDetector.detect("prefix" + connector + candidate).isEmpty());
            assertTrue(IbanDetector.detect(candidate + connector + "suffix").isEmpty());
        }
    }

    @Test
    void rejectsUnicodeCharactersWithoutRecovery() {
        String candidate = validValue(25, 251);
        List<String> unicodeStrongCharacters = List.of(
                "\u00e9",
                "\u0661",
                "\u2160",
                "\u00b2",
                "\u0301",
                new String(Character.toChars(0x10400)),
                new String(Character.toChars(0x1d7ce)));

        for (String character : unicodeStrongCharacters) {
            assertTrue(IbanDetector.detect(character + candidate).isEmpty());
            assertTrue(IbanDetector.detect(candidate + character).isEmpty());
            assertTrue(IbanDetector.detect(replaceAt(candidate, 8, character)).isEmpty());
        }

        for (String connector : List.of("\u2010", "\u2014", "\u203f", "\u00a0", "\u2003")) {
            assertTrue(IbanDetector.detect("prefix" + connector + candidate).isEmpty());
            assertTrue(IbanDetector.detect(candidate + connector + "suffix").isEmpty());
            assertTrue(IbanDetector.detect(replaceAt(candidate, 8, connector)).isEmpty());
        }
    }

    @Test
    void rejectsUnpairedSurrogateEnvelopes() {
        String candidate = validValue(25, 261);
        List<String> surrogates =
                List.of(String.valueOf('\ud800'), String.valueOf('\udc00'));

        for (String surrogate : surrogates) {
            assertTrue(IbanDetector.detect(surrogate + candidate).isEmpty());
            assertTrue(IbanDetector.detect(candidate + surrogate).isEmpty());
            assertTrue(IbanDetector.detect(replaceAt(candidate, 8, surrogate)).isEmpty());
        }
    }

    @Test
    void rejectsStructuredDataAndIdentifierLookalikes() {
        String candidate = validValue(24, 271);
        assertNone(List.of(
                "12.345",
                "v2.13.8",
                "2026-07-20T12:34:56",
                "00000000-0000-0000-0000-000000000000",
                "source_code_identifier_2026",
                "https://fixture.invalid/relative/path",
                "relative/path/item",
                "prefix_" + candidate,
                candidate + "_field",
                "https://fixture.invalid/" + candidate + "/next"));
    }

    private static void assertOnlyCandidate(String content, String expected) {
        List<IbanCandidate> candidates = IbanDetector.detect(content);
        int start = content.indexOf(expected);

        assertTrue(start >= 0);
        assertTrue(candidates.size() == 1);
        assertCandidate(content, candidates.getFirst(), start, expected);
    }

    private static void assertCandidate(
            String content, IbanCandidate candidate, int expectedStart, String expected) {
        assertTrue(candidate.startInclusive() == expectedStart);
        assertTrue(candidate.endExclusive() == expectedStart + expected.length());
        assertTrue(expected.equals(
                content.substring(candidate.startInclusive(), candidate.endExclusive())));
    }

    private static void assertNone(List<String> contents) {
        for (String content : contents) {
            assertTrue(IbanDetector.detect(content).isEmpty());
        }
    }

    private static String validValue(int normalizedLength, int seed) {
        char first = (char) ('Q' + Math.floorMod(seed, 3));
        char second = (char) ('X' - Math.floorMod(seed, 3));
        return validValue(normalizedLength, seed, new String(new char[] {first, second}));
    }

    private static String validValue(int normalizedLength, int seed, String prefix) {
        StringBuilder bban = new StringBuilder(normalizedLength - 4);
        for (int index = 0; index < normalizedLength - 4; index++) {
            int value = Math.floorMod(seed * 11 + index * 7, 36);
            if (index % 3 == 1) {
                bban.append((char) ('0' + value % 10));
            } else {
                bban.append((char) ('A' + value % 26));
            }
        }

        String placeholder = prefix + "00" + bban;
        int checkDigits = 98 - provisionalRemainder(placeholder);
        String candidate = prefix + twoDigits(checkDigits) + bban;
        assertTrue(candidate.length() == normalizedLength);
        assertTrue(referenceRemainder(candidate) == 1);
        return candidate;
    }

    private static int provisionalRemainder(String placeholder) {
        int remainder = 0;
        int decimalPlace = 1;
        for (int index = 3; index >= 0; index--) {
            int value = asciiValue(placeholder.charAt(index));
            remainder = (remainder + value * decimalPlace) % 97;
            decimalPlace = decimalPlace * (value >= 10 ? 100 : 10) % 97;
        }
        for (int index = placeholder.length() - 1; index >= 4; index--) {
            int value = asciiValue(placeholder.charAt(index));
            remainder = (remainder + value * decimalPlace) % 97;
            decimalPlace = decimalPlace * (value >= 10 ? 100 : 10) % 97;
        }
        return remainder;
    }

    private static int referenceRemainder(String value) {
        StringBuilder normalized = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            if (value.charAt(index) != ' ') {
                normalized.append(value.charAt(index));
            }
        }
        String rotated = normalized.substring(4) + normalized.substring(0, 4);
        StringBuilder decimal = new StringBuilder(rotated.length() * 2);
        for (int index = 0; index < rotated.length(); index++) {
            int valueAtIndex = asciiValue(rotated.charAt(index));
            decimal.append(valueAtIndex);
        }
        return decimalRemainder(decimal);
    }

    private static int decimalRemainder(CharSequence decimal) {
        int remainder = 0;
        int index = 0;
        while (index < decimal.length()) {
            int width = Math.min(6, decimal.length() - index);
            int chunk = 0;
            int power = 1;
            for (int offset = 0; offset < width; offset++) {
                chunk = chunk * 10 + decimal.charAt(index + offset) - '0';
                power *= 10;
            }
            remainder = (remainder * power + chunk) % 97;
            index += width;
        }
        return remainder;
    }

    private static int asciiValue(char character) {
        if (character >= '0' && character <= '9') {
            return character - '0';
        }
        char uppercase = character >= 'a' && character <= 'z'
                ? (char) (character - ('a' - 'A'))
                : character;
        return uppercase - 'A' + 10;
    }

    private static String wrongAlgorithmValue(int length, int seed, int mode) {
        for (int attempt = 0; attempt < 200; attempt++) {
            String valid = validValue(length, seed + attempt);
            String prefix = valid.substring(0, 2);
            String bban = valid.substring(4);
            for (int checkDigits = 0; checkDigits < 100; checkDigits++) {
                String candidate = prefix + twoDigits(checkDigits) + bban;
                if (wrongRemainder(candidate, mode) == 1
                        && referenceRemainder(candidate) != 1) {
                    return candidate;
                }
            }
        }
        throw new IllegalStateException();
    }

    private static int wrongRemainder(String value, int mode) {
        int rotation = switch (mode) {
            case 0 -> 0;
            case 1 -> 3;
            default -> 4;
        };
        String rotated = value.substring(rotation) + value.substring(0, rotation);
        if (mode == 3) {
            int remainder = 0;
            for (int index = 0; index < rotated.length(); index++) {
                remainder = (remainder * 36 + asciiValue(rotated.charAt(index))) % 97;
            }
            return remainder;
        }

        StringBuilder decimal = new StringBuilder(rotated.length() * 2);
        for (int index = 0; index < rotated.length(); index++) {
            int symbol = asciiValue(rotated.charAt(index));
            if (symbol < 10) {
                decimal.append(symbol);
            } else if (mode == 2) {
                decimal.append(symbol % 10);
                decimal.append(symbol / 10);
            } else {
                decimal.append(symbol);
            }
        }
        return decimalRemainder(decimal);
    }

    private static String invalidMutation(String candidate, int index) {
        char original = candidate.charAt(index);
        int limit = original >= '0' && original <= '9' ? 10 : 26;
        char base = original >= '0' && original <= '9' ? '0' : 'A';
        for (int offset = 1; offset < limit; offset++) {
            char replacement = (char) (base + Math.floorMod(original - base + offset, limit));
            String mutation = replaceAt(candidate, index, String.valueOf(replacement));
            if (referenceRemainder(mutation) != 1) {
                return mutation;
            }
        }
        throw new IllegalStateException();
    }

    private static String invalidSuffixExtension(String candidate) {
        for (char character = 'A'; character <= 'Z'; character++) {
            String extended = candidate + character;
            if (referenceRemainder(extended) != 1) {
                return extended;
            }
        }
        throw new IllegalStateException();
    }

    private static String printForm(String candidate) {
        StringBuilder printed = new StringBuilder(candidate.length() + candidate.length() / 4);
        for (int index = 0; index < candidate.length(); index++) {
            if (index > 0 && index % 4 == 0) {
                printed.append(' ');
            }
            printed.append(candidate.charAt(index));
        }
        return printed.toString();
    }

    private static String invalidContinuation(String candidate, int length) {
        for (int salt = 0; salt < 100; salt++) {
            StringBuilder continuation = new StringBuilder(length);
            for (int index = 0; index < length; index++) {
                continuation.append(
                        (char) ('A' + Math.floorMod(salt * 7 + index * 11, 26)));
            }
            if (referenceRemainder(candidate + continuation) != 1) {
                return continuation.toString();
            }
        }
        throw new IllegalStateException();
    }

    private static String grouped(String candidate, char separator, int... groupSizes) {
        StringBuilder grouped = new StringBuilder(candidate.length() + groupSizes.length - 1);
        int start = 0;
        for (int index = 0; index < groupSizes.length; index++) {
            if (index > 0) {
                grouped.append(separator);
            }
            int end = start + groupSizes[index];
            grouped.append(candidate, start, end);
            start = end;
        }
        assertTrue(start == candidate.length());
        return grouped.toString();
    }

    private static String asciiCase(String value, boolean uppercase) {
        StringBuilder result = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character >= 'A' && character <= 'Z' && !uppercase) {
                result.append((char) (character + ('a' - 'A')));
            } else if (character >= 'a' && character <= 'z' && uppercase) {
                result.append((char) (character - ('a' - 'A')));
            } else {
                result.append(character);
            }
        }
        return result.toString();
    }

    private static String alternatingCase(String value) {
        StringBuilder result = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character >= 'A' && character <= 'Z' && (index & 1) == 1) {
                result.append((char) (character + ('a' - 'A')));
            } else {
                result.append(character);
            }
        }
        return result.toString();
    }

    private static String replaceAt(String value, int index, String replacement) {
        return value.substring(0, index) + replacement + value.substring(index + 1);
    }

    private static String twoDigits(int value) {
        return new String(new char[] {
            (char) ('0' + value / 10),
            (char) ('0' + value % 10)
        });
    }
}
