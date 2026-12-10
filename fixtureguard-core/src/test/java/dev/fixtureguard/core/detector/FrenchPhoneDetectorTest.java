package dev.fixtureguard.core.detector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FrenchPhoneDetectorTest {
    @Test
    void acceptsAuthorizedNationalCategoriesAndForms() {
        int[][] categories = {
            {1, 2}, {2, 2}, {3, 2}, {4, 2}, {5, 2}, {6, 2},
            {7, 3}, {7, 4}, {7, 5}, {7, 6}, {7, 7}, {7, 8}, {7, 9}, {9, 2}
        };

        for (int[] category : categories) {
            String contiguous = national(category[0], category[1]);
            assertOnlyCandidate(contiguous, contiguous);
            for (char separator : new char[] {' ', '-', '.'}) {
                String grouped = groupedNational(category[0], category[1], separator);
                assertOnlyCandidate(grouped, grouped);
            }
        }
    }

    @Test
    void acceptsAuthorizedInternationalCategoriesAndForms() {
        int[][] categories = {
            {1, 2}, {2, 2}, {3, 2}, {4, 2}, {5, 2}, {6, 2},
            {7, 3}, {7, 4}, {7, 5}, {7, 6}, {7, 7}, {7, 8}, {7, 9}, {9, 2}
        };
        for (String prefix : List.of(plusPrefix(), zeroPrefix())) {
            for (int[] category : categories) {
                String contiguous = international(prefix, category[0], category[1]);
                assertOnlyCandidate(contiguous, contiguous);
                for (char separator : new char[] {' ', '-', '.'}) {
                    String grouped =
                            groupedInternational(
                                    prefix, category[0], category[1], separator);
                    assertOnlyCandidate(grouped, grouped);
                }
            }
        }
    }

    @Test
    void acceptsFixtureFormatsAndOrdinaryPunctuation() {
        String candidate = national(1, 2);
        List<String> contents = List.of(
                candidate,
                "\"" + candidate + "\"",
                "'" + candidate + "'",
                "[" + candidate + "]",
                "(" + candidate + ")",
                "{\"phone\":\"" + candidate + "\"}",
                "phone: " + candidate,
                "<phone>" + candidate + "</phone>",
                "phone=" + candidate,
                "name," + candidate + ",next",
                "text (" + candidate + ").",
                "Phone: " + candidate + "\r\n",
                "VALUES ('" + candidate + "');",
                "tel:" + candidate,
                "TEL:" + candidate,
                "body " + candidate + " next");

        for (String content : contents) {
            assertOnlyCandidate(content, candidate);
        }
    }

    @Test
    void acceptsStandaloneTelPrefixAfterSafeDelimiters() {
        String candidate = national(1, 2);
        String tel = "tel:";

        for (String content : List.of(
                tel + candidate,
                " " + tel + candidate,
                "\t" + tel + candidate,
                "\"" + tel + candidate + "\"",
                "'" + tel + candidate + "'",
                "[" + tel + candidate + "]",
                "(" + tel + candidate + ")",
                "," + tel + candidate,
                ";" + tel + candidate,
                "=" + tel + candidate,
                "phone=" + tel + candidate,
                "name," + tel + candidate + ",next",
                "<phone>" + tel + candidate + "</phone>",
                "{\"phone\":\"" + tel + candidate + "\"}",
                "phone: " + tel + candidate,
                "Phone: " + tel + candidate + "\r\n",
                "VALUES ('" + tel + candidate + "');",
                "TEL:" + candidate)) {
            assertOnlyCandidate(content, candidate);
        }
    }

    @Test
    void acceptsWhitespaceSeparatedProseAndListPunctuation() {
        String candidate = national(1, 2);

        for (String content : List.of(
                "ordinary text. " + candidate,
                "ordinary text.   " + candidate,
                "- " + candidate,
                "-   " + candidate,
                "*  " + candidate,
                candidate + ". ordinary text",
                candidate + ".   ordinary text",
                candidate + ":  ordinary text")) {
            assertOnlyCandidate(content, candidate);
        }
    }

    @Test
    void enforcesNationalAndInternationalDigitCounts() {
        String national = national(1, 2);
        String plusInternational = international(plusPrefix(), 1, 2);
        String zeroInternational = international(zeroPrefix(), 1, 2);

        assertNone(List.of(
                national.substring(0, national.length() - 1),
                national + digit(2),
                plusInternational.substring(0, plusInternational.length() - 1),
                plusInternational + digit(2),
                zeroInternational.substring(0, zeroInternational.length() - 1),
                zeroInternational + digit(2)));
    }

    @Test
    void rejectsExcludedAndUnsupportedCategories() {
        List<String> excluded = new ArrayList<>();
        excluded.add(national(7, 0));
        excluded.add(national(7, 1));
        excluded.add(national(7, 2));
        excluded.add(national(8, 2));
        excluded.add(national(0, 2));
        excluded.add(national(7, 0) + digits(2, 3, 4, 5));
        excluded.add(digits(1, 1, 2));
        excluded.add(digits(1, 5));
        excluded.add(digits(1, 7));
        excluded.add(digits(1, 1, 8, 7, 1, 2));
        excluded.add(international(plusPrefix(), 7, 0));
        excluded.add(international(zeroPrefix(), 8, 2));
        excluded.add(otherCountryPrefix() + national(1, 2).substring(1));

        assertNone(excluded);
    }

    @Test
    void rejectsCountryCodeTrunkAndMalformedPrefixes() {
        String significant = national(1, 2).substring(1);
        String plus = plusPrefix();
        String zeros = zeroPrefix();
        List<String> malformed = List.of(
                plus + digit(0) + significant,
                zeros + digit(0) + significant,
                plus + "(0)" + significant,
                zeros + "(0)" + significant,
                "+" + plus + significant,
                digit(0) + plus + significant,
                zeros + zeros + significant,
                "+" + zeros + significant,
                "+3" + significant,
                "003" + significant,
                "00" + significant,
                "++" + digits(3, 3) + significant,
                plus.substring(0, 2),
                zeros.substring(0, 3));

        assertNone(malformed);
    }

    @Test
    void rejectsMalformedGroupingWithoutRecovery() {
        String national = groupedNational(1, 2, ' ');
        String plus = groupedInternational(plusPrefix(), 1, 2, ' ');
        String zeros = groupedInternational(zeroPrefix(), 1, 2, ' ');

        assertNone(List.of(
                replaceAt(national, 5, "-"),
                replaceAt(national, 5, "."),
                replaceAt(national, 2, "  "),
                replaceAt(national, 2, ""),
                replaceAt(national, 2, "/"),
                national + "-",
                national + " " + digit(2),
                "-" + national,
                "." + national,
                replaceAt(plus, plusPrefix().length(), ""),
                replaceAt(plus, plusPrefix().length(), "  "),
                replaceAt(plus, plusPrefix().length() + 2, "-"),
                replaceAt(zeros, zeroPrefix().length() + 2, "."),
                zeros + "-"));
    }

    @Test
    void rejectsUnicodeDigitsMarksAndSeparators() {
        String contiguous = national(1, 2);
        String grouped = groupedNational(1, 2, ' ');
        List<String> malformed = new ArrayList<>();
        malformed.add(replaceAt(contiguous, 4, "\u0664"));
        malformed.add(replaceAt(contiguous, 4, "\uff14"));
        malformed.add(replaceAt(contiguous, 4, "\u2163"));
        malformed.add(replaceAt(contiguous, 4, "\u00b2"));
        malformed.add(replaceAt(contiguous, 4, "\u0301"));
        malformed.add(replaceAt(contiguous, 4, "\u0903"));
        malformed.add(replaceAt(contiguous, 4, "\u20dd"));
        malformed.add(replaceAt(contiguous, 4, String.valueOf((char) 0xd800)));
        malformed.add(replaceAt(contiguous, 4, String.valueOf((char) 0xdc00)));

        for (String separator : List.of(
                "\t", "\n", "\r", "\u00a0", "\u2003", "\u202f",
                "\u2010", "\u2011", "\u2013", "\u2212",
                "\u2024", "\u3002", "\ufe52", "\uff0e", "\uff61")) {
            malformed.add(replaceAt(grouped, 2, separator));
        }

        assertNone(malformed);
    }

    @Test
    void rejectsUnicodeAndSurrogateEnvelopesWithoutRecovery() {
        String candidate = national(1, 2);
        List<String> strongCharacters = List.of(
                "\u00e9",
                "\u0661",
                "\u2160",
                "\u00b2",
                "\u0301",
                "\u0903",
                "\u20dd",
                new String(Character.toChars(0x10400)),
                new String(Character.toChars(0x1d7ce)),
                String.valueOf((char) 0xd800),
                String.valueOf((char) 0xdc00));

        for (String character : strongCharacters) {
            assertTrue(FrenchPhoneDetector.detect(character + candidate).isEmpty());
            assertTrue(FrenchPhoneDetector.detect(candidate + character).isEmpty());
            assertTrue(
                    FrenchPhoneDetector.detect(
                                    replaceAt(candidate, candidate.length() / 2, character))
                            .isEmpty());
        }
    }

    @Test
    void rejectsLargerNumericAndIdentifierEnvelopes() {
        String candidate = national(1, 2);
        String grouped = groupedNational(1, 2, ' ');
        assertNone(List.of(
                digit(8) + candidate,
                candidate + digit(8),
                digit(8) + " " + grouped,
                grouped + " " + digit(8),
                digit(1) + "." + candidate,
                "v" + candidate,
                digits(2, 0, 2, 6) + "-" + candidate,
                digits(1, 2) + ":" + candidate,
                "id_" + candidate,
                candidate + "_id",
                "host." + candidate,
                candidate + ".invalid",
                "name@" + candidate,
                candidate + "@invalid",
                "https://" + candidate + "/path",
                "FR" + candidate + "ABC",
                digit(4) + " " + grouped + " " + digit(2),
                candidate + "/" + digits(2, 4),
                candidate + ":" + digits(1, 2)));
    }

    @Test
    void rejectsSpacedNumericBridgesAndDirectTokenPunctuation() {
        String candidate = national(1, 2);

        assertNone(List.of(
                digit(7) + ". " + candidate,
                digit(7) + " .  " + candidate,
                digits(2, 0, 2, 6) + "-  " + candidate,
                candidate + ". " + digit(7),
                candidate + ".   " + digit(7),
                candidate + ":  " + digit(7),
                candidate + "/  " + digit(7),
                "id_" + candidate,
                "host." + candidate,
                candidate + ".invalid"));
    }

    @Test
    void rejectsTelPrefixInsideLargerTokensWithoutRecovery() {
        String candidate = national(1, 2);
        String tel = "tel:";

        assertNone(List.of(
                "a" + tel + candidate,
                digit(7) + tel + candidate,
                "_" + tel + candidate,
                "x-" + tel + candidate,
                "." + tel + candidate,
                "+" + tel + candidate,
                "/" + tel + candidate,
                "\\" + tel + candidate,
                "@" + tel + candidate,
                "foo:" + tel + candidate,
                "\u2014" + tel + candidate,
                "\u203f" + tel + candidate,
                "\u2024" + tel + candidate,
                "\u00e9" + tel + candidate,
                "\u0301" + tel + candidate,
                "scheme:" + tel + candidate,
                "https://" + tel + candidate,
                "mailto:" + tel + candidate,
                tel + tel + candidate));
    }

    @Test
    void rejectsStrongConnectorBridges() {
        String candidate = national(1, 2);
        for (String connector : List.of(
                "_", "-", "--", "@", "\\", "\u2014", "\u203f", "\u00a0", "\u2007")) {
            assertTrue(FrenchPhoneDetector.detect("prefix" + connector + candidate).isEmpty());
            assertTrue(FrenchPhoneDetector.detect(candidate + connector + "suffix").isEmpty());
        }
    }

    @Test
    void returnsImmutableOrderedNonOverlappingDeterministicResults() {
        String first = national(1, 2);
        String second = groupedNational(7, 3, '-');
        String third = international(plusPrefix(), 9, 2);
        String content = first + ", " + second + "; " + third;

        List<FrenchPhoneCandidate> candidates = FrenchPhoneDetector.detect(content);

        assertTrue(candidates.size() == 3);
        assertTrue(candidates.get(0).startInclusive() < candidates.get(1).startInclusive());
        assertTrue(candidates.get(1).startInclusive() < candidates.get(2).startInclusive());
        assertTrue(candidates.get(0).endExclusive() <= candidates.get(1).startInclusive());
        assertTrue(candidates.get(1).endExclusive() <= candidates.get(2).startInclusive());
        assertEquals(candidates, FrenchPhoneDetector.detect(content));
        assertEquals(candidates, FrenchPhoneDetector.detect(content));
        assertThrows(
                UnsupportedOperationException.class,
                () -> candidates.add(new FrenchPhoneCandidate(0, 1)));
    }

    @Test
    void reportsUtf16OffsetsAfterSupplementaryContent() {
        String prefix = new String(Character.toChars(0x1f603)) + " note: ";
        String candidate = groupedInternational(zeroPrefix(), 7, 9, '.');
        String content = prefix + candidate;

        List<FrenchPhoneCandidate> candidates = FrenchPhoneDetector.detect(content);

        assertTrue(candidates.size() == 1);
        assertCandidate(content, candidates.getFirst(), prefix.length(), candidate);
    }

    @Test
    void consumesLongMalformedEnvelopeWithoutRecovery() {
        String candidate = national(1, 2);
        StringBuilder content = new StringBuilder();
        for (int index = 0; index < 2_000; index++) {
            content.append(candidate).append('-');
        }
        content.append("suffix");

        assertTrue(FrenchPhoneDetector.detect(content.toString()).isEmpty());
    }

    private static void assertOnlyCandidate(String content, String expected) {
        List<FrenchPhoneCandidate> candidates = FrenchPhoneDetector.detect(content);
        int start = content.indexOf(expected);

        assertTrue(start >= 0);
        assertTrue(candidates.size() == 1);
        assertCandidate(content, candidates.getFirst(), start, expected);
    }

    private static void assertCandidate(
            String content,
            FrenchPhoneCandidate candidate,
            int expectedStart,
            String expected) {
        assertTrue(candidate.startInclusive() == expectedStart);
        assertTrue(candidate.endExclusive() == expectedStart + expected.length());
        assertTrue(
                expected.equals(
                        content.substring(
                                candidate.startInclusive(), candidate.endExclusive())));
    }

    private static void assertNone(List<String> contents) {
        for (String content : contents) {
            assertTrue(FrenchPhoneDetector.detect(content).isEmpty());
        }
    }

    private static String national(int first, int second) {
        return digits(0, first, second, 4, 5, 6, 7, 8, 9, 1);
    }

    private static String groupedNational(int first, int second, char separator) {
        String value = national(first, second);
        return value.substring(0, 2)
                + separator
                + value.substring(2, 4)
                + separator
                + value.substring(4, 6)
                + separator
                + value.substring(6, 8)
                + separator
                + value.substring(8);
    }

    private static String international(String prefix, int first, int second) {
        return prefix + national(first, second).substring(1);
    }

    private static String groupedInternational(
            String prefix, int first, int second, char separator) {
        String significant = national(first, second).substring(1);
        return prefix
                + separator
                + significant.charAt(0)
                + separator
                + significant.substring(1, 3)
                + separator
                + significant.substring(3, 5)
                + separator
                + significant.substring(5, 7)
                + separator
                + significant.substring(7);
    }

    private static String plusPrefix() {
        return "+" + digits(3, 3);
    }

    private static String zeroPrefix() {
        return digits(0, 0, 3, 3);
    }

    private static String otherCountryPrefix() {
        return "+" + digits(4, 4);
    }

    private static String digits(int... digits) {
        StringBuilder value = new StringBuilder();
        for (int digit : digits) {
            value.append((char) ('0' + digit));
        }
        return value.toString();
    }

    private static String digit(int digit) {
        return Character.toString('0' + digit);
    }

    private static String replaceAt(String value, int index, String replacement) {
        return value.substring(0, index)
                + replacement
                + value.substring(index + 1);
    }
}
