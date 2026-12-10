package dev.fixtureguard.core.detector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PaymentCardDetectorTest {
    @Test
    void acceptsEverySupportedNormalizedLength() {
        for (int length = 13; length <= 19; length++) {
            String expected = validValue(length, length);

            assertOnlyCandidate(expected, expected);
        }
    }

    @Test
    void acceptsSupportedSeparatedGroupings() {
        String fourByFour = format(validValue(16, 21), ' ', 4, 4, 4, 4);
        String fourSixFive = format(validValue(15, 22), '-', 4, 6, 5);
        String fourByFourThenThree = format(validValue(19, 23), ' ', 4, 4, 4, 4, 3);
        String sixGroups = format(validValue(18, 24), '-', 3, 3, 3, 3, 3, 3);

        assertOnlyCandidate(fourByFour, fourByFour);
        assertOnlyCandidate(fourSixFive, fourSixFive);
        assertOnlyCandidate(fourByFourThenThree, fourByFourThenThree);
        assertOnlyCandidate(sixGroups, sixGroups);
    }

    @Test
    void detectsAtContentEdgesAndAcrossFixturePunctuation() {
        String edge = validValue(16, 31);
        String expected = format(validValue(16, 32), ' ', 4, 4, 4, 4);
        assertOnlyCandidate(edge, edge);

        List<String> fixtures = List.of(
                "{\"card\":\"" + expected + "\"}",
                "card: " + expected + "\nnext: value",
                "<card>" + expected + "</card>",
                "card=" + expected,
                "name," + expected + ",next",
                "text (" + expected + ").",
                "Card: " + expected + "\r\n",
                "VALUES ('" + expected + "');");

        for (String fixture : fixtures) {
            assertOnlyCandidate(fixture, expected);
        }
    }

    @Test
    void returnsImmutableOrderedNonOverlappingDeterministicResults() {
        String first = validValue(13, 41);
        String second = format(validValue(15, 42), '-', 4, 6, 5);
        String third = format(validValue(19, 43), ' ', 4, 4, 4, 4, 3);
        String content = first + ", " + second + "; " + third;

        List<PaymentCardCandidate> candidates = PaymentCardDetector.detect(content);

        assertTrue(candidates.size() == 3);
        assertTrue(candidates.get(0).startInclusive() < candidates.get(1).startInclusive());
        assertTrue(candidates.get(1).startInclusive() < candidates.get(2).startInclusive());
        assertTrue(candidates.get(0).endExclusive() <= candidates.get(1).startInclusive());
        assertTrue(candidates.get(1).endExclusive() <= candidates.get(2).startInclusive());
        assertEquals(candidates, PaymentCardDetector.detect(content));
        assertEquals(candidates, PaymentCardDetector.detect(content));
        assertThrows(
                UnsupportedOperationException.class,
                () -> candidates.add(new PaymentCardCandidate(0, 1)));
    }

    @Test
    void reportsUtf16OffsetsAfterSupplementaryPrefix() {
        String prefix = "\ud83d\ude03 note: ";
        String expected = format(validValue(16, 51), '-', 4, 4, 4, 4);
        String content = prefix + expected + "!";

        List<PaymentCardCandidate> candidates = PaymentCardDetector.detect(content);

        assertTrue(candidates.size() == 1);
        assertCandidate(content, candidates.getFirst(), prefix.length(), expected);
        assertTrue(content.charAt(candidates.getFirst().endExclusive()) == '!');
    }

    @Test
    void excludesSurroundingAsciiSpacesFromOffsets() {
        String prefix = "card: ";
        String expected = format(validValue(16, 52), '-', 4, 4, 4, 4);
        String content = prefix + expected + "   next";

        List<PaymentCardCandidate> candidates = PaymentCardDetector.detect(content);

        assertTrue(candidates.size() == 1);
        assertCandidate(content, candidates.getFirst(), prefix.length(), expected);
        assertTrue(content.charAt(candidates.getFirst().endExclusive()) == ' ');
    }

    @Test
    void rejectsChecksumMutationsAtEveryLength() {
        List<String> invalid = new ArrayList<>();
        for (int length = 13; length <= 19; length++) {
            invalid.add(mutateCheckDigit(validValue(length, 60 + length)));
        }

        assertNone(invalid);
    }

    @Test
    void rejectsParitySensitiveChecks() {
        assertNone(List.of(wrongParityValue(13), wrongParityValue(16), wrongParityValue(19)));
    }

    @Test
    void enforcesNormalizedLengthBoundsWithoutRecovery() {
        String valid = validValue(16, 71);

        assertNone(List.of(
                validValue(12, 72),
                validValue(20, 73),
                "0000" + valid,
                valid + "0000",
                validValue(21, 74)));
    }

    @Test
    void rejectsMalformedSeparatorsAndGroups() {
        String value = validValue(16, 81);
        String longer = validValue(21, 82);
        String below = validValue(12, 83);
        String above = validValue(20, 84);

        assertNone(List.of(
                "-" + value,
                value + "-",
                format(value, '-', 2, 4, 4, 6),
                format(value, '-', 4, 2, 4, 6),
                format(value, '-', 4, 4, 6, 2),
                format(value, ' ', 7, 3, 3, 3),
                format(below, ' ', 6, 6),
                format(above, '-', 5, 5, 5, 5),
                value.substring(0, 4) + "  " + value.substring(4),
                value.substring(0, 4) + "--" + value.substring(4),
                value.substring(0, 4)
                        + " "
                        + value.substring(4, 8)
                        + "-"
                        + value.substring(8, 12)
                        + " "
                        + value.substring(12),
                format(longer, ' ', 3, 3, 3, 3, 3, 3, 3)));
    }

    @Test
    void rejectsLargerMalformedNumericEnvelopes() {
        String value = validValue(16, 91);

        assertNone(List.of(
                "123 " + value,
                value + " 123",
                value + "  123",
                "1234-" + value,
                value + "-1234-5678",
                "123\u2011" + value,
                value + "\u2011123",
                "123\u00a0" + value,
                value + "\u00a0123",
                value.substring(0, 8) + "\t" + value.substring(8),
                value.substring(0, 8) + "\n" + value.substring(8),
                value.substring(0, 8) + "\u0000" + value.substring(8)));
    }

    @Test
    void rejectsUnicodeDecimalDigitsWithoutRecovery() {
        String value = validValue(16, 101);
        String supplementaryDigit = new String(Character.toChars(0x1D7D8));

        assertNone(List.of(
                "\u0665" + value,
                value + "\u0665",
                value.substring(0, 8) + "\u0665" + value.substring(8),
                supplementaryDigit + value,
                value + supplementaryDigit,
                value.substring(0, 8) + supplementaryDigit + value.substring(8)));
    }

    @Test
    void rejectsDecimalVersionTimestampIdentifierAndPhoneLookalikes() {
        String value = validValue(16, 111);
        String spaced = format(value, ' ', 4, 4, 4, 4);

        assertNone(List.of(
                "1." + value,
                value + ".25",
                "2." + value + ".1",
                "1.." + value,
                value + ":/2",
                "2026-07-20T" + value,
                "identifier_" + value,
                value + "_suffix",
                "\u216b" + value,
                value + "\u00b2",
                "\ud800" + value,
                value + "\udfff",
                "+" + spaced,
                "12:" + value,
                value + "/12",
                "33 123 456 789"));
    }

    @Test
    void excludesEveryApprovedReferenceInContiguousAndFormattedForms() {
        int index = 0;
        for (String reference : approvedReferences()) {
            char separator = index++ % 2 == 0 ? ' ' : '-';

            assertTrue(PaymentCardDetector.detect(reference).isEmpty());
            assertTrue(PaymentCardDetector.detect(formatReference(reference, separator)).isEmpty());
        }
    }

    @Test
    void keepsNarrowLuhnValidNonReferenceVariantsEligible() {
        List<String> references = approvedReferences();
        for (String reference : references) {
            String variant = narrowVariant(reference);

            assertTrue(references.stream().noneMatch(variant::equals));
            assertOnlyCandidate(variant, variant);
        }
    }

    @Test
    void nullInputFailsDeterministically() {
        NullPointerException first =
                assertThrows(NullPointerException.class, () -> PaymentCardDetector.detect(null));
        NullPointerException second =
                assertThrows(NullPointerException.class, () -> PaymentCardDetector.detect(null));

        assertTrue("content".equals(first.getMessage()));
        assertTrue(first.getMessage().equals(second.getMessage()));
        assertTrue(first.getCause() == null);
        assertTrue(first.getSuppressed().length == 0);
    }

    private static void assertOnlyCandidate(String content, String expected) {
        List<PaymentCardCandidate> candidates = PaymentCardDetector.detect(content);
        int start = content.indexOf(expected);
        assertTrue(start >= 0);
        assertTrue(candidates.size() == 1);
        assertCandidate(content, candidates.getFirst(), start, expected);
    }

    private static void assertCandidate(
            String content, PaymentCardCandidate candidate, int expectedStart, String expected) {
        assertTrue(candidate.startInclusive() == expectedStart);
        assertTrue(candidate.endExclusive() == expectedStart + expected.length());
        assertTrue(expected.equals(
                content.substring(candidate.startInclusive(), candidate.endExclusive())));
    }

    private static void assertNone(List<String> contents) {
        for (String content : contents) {
            assertTrue(PaymentCardDetector.detect(content).isEmpty());
        }
    }

    private static String validValue(int length, int seed) {
        StringBuilder body = new StringBuilder(length - 1);
        for (int index = 0; index < length - 1; index++) {
            int digit = index == 0 ? 8 : Math.floorMod(seed + index * 7, 10);
            body.append((char) ('0' + digit));
        }
        return appendCheckDigit(body.toString(), true);
    }

    private static String wrongParityValue(int length) {
        for (int seed = 0; seed < 100; seed++) {
            StringBuilder body = new StringBuilder(length - 1);
            for (int index = 0; index < length - 1; index++) {
                body.append((char) ('0' + Math.floorMod(seed + index * 3, 10)));
            }
            String candidate = appendCheckDigit(body.toString(), false);
            if (!passesLuhn(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException();
    }

    private static String appendCheckDigit(String body, boolean correctParity) {
        int fullLength = body.length() + 1;
        int sum = 0;
        for (int index = 0; index < body.length(); index++) {
            int digit = body.charAt(index) - '0';
            boolean doubleDigit = ((fullLength - 1 - index) & 1) == (correctParity ? 1 : 0);
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
        }
        return body + (char) ('0' + (10 - sum % 10) % 10);
    }

    private static boolean passesLuhn(String value) {
        int sum = 0;
        boolean doubleDigit = false;
        for (int index = value.length() - 1; index >= 0; index--) {
            int digit = value.charAt(index) - '0';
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

    private static String mutateCheckDigit(String value) {
        int replacement = (value.charAt(value.length() - 1) - '0' + 1) % 10;
        return value.substring(0, value.length() - 1) + replacement;
    }

    private static String narrowVariant(String reference) {
        StringBuilder body = new StringBuilder(reference.substring(0, reference.length() - 1));
        int index = body.length() - 1;
        int replacement = (body.charAt(index) - '0' + 1) % 10;
        body.setCharAt(index, (char) ('0' + replacement));
        return appendCheckDigit(body.toString(), true);
    }

    private static String format(String digits, char separator, int... groupSizes) {
        StringBuilder formatted = new StringBuilder(digits.length() + groupSizes.length - 1);
        int start = 0;
        for (int index = 0; index < groupSizes.length; index++) {
            if (index > 0) {
                formatted.append(separator);
            }
            int end = start + groupSizes[index];
            formatted.append(digits, start, end);
            start = end;
        }
        assertTrue(start == digits.length());
        return formatted.toString();
    }

    private static String formatReference(String reference, char separator) {
        return switch (reference.length()) {
            case 14 -> format(reference, separator, 4, 4, 3, 3);
            case 15 -> format(reference, separator, 4, 6, 5);
            case 16 -> format(reference, separator, 4, 4, 4, 4);
            case 19 -> format(reference, separator, 4, 4, 4, 4, 3);
            default -> throw new IllegalStateException();
        };
    }

    private static List<String> approvedReferences() {
        return List.of(
                "4242424242424242",
                "5555555555554444",
                "378282246310005",
                "36227206271667",
                "3566002020360505",
                "6205500000000000004",
                "4111111111111111",
                "2223000048400011",
                "36259600000004",
                "6011000991300009",
                "3530111333300000",
                "6243030000000001");
    }
}
