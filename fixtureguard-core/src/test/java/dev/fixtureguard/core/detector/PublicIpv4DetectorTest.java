package dev.fixtureguard.core.detector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PublicIpv4DetectorTest {
    private static final long ADDRESS_MASK = 0xffff_ffffL;

    /*
     * Independent test-only transcription of the 25 current IANA records,
     * representing 26 concrete prefixes. The final column is the registry's
     * Globally Reachable classification; deprecated/absent is represented as
     * false. Production range helpers are never used to derive expectations.
     */
    private static final long[][] SPECIAL_PREFIXES = {
        {pack(0, 0, 0, 0), 8, 0},
        {pack(0, 0, 0, 0), 32, 0},
        {pack(10, 0, 0, 0), 8, 0},
        {pack(100, 64, 0, 0), 10, 0},
        {pack(127, 0, 0, 0), 8, 0},
        {pack(169, 254, 0, 0), 16, 0},
        {pack(172, 16, 0, 0), 12, 0},
        {pack(192, 0, 0, 0), 24, 0},
        {pack(192, 0, 0, 0), 29, 0},
        {pack(192, 0, 0, 8), 32, 0},
        {pack(192, 0, 0, 9), 32, 1},
        {pack(192, 0, 0, 10), 32, 1},
        {pack(192, 0, 0, 170), 32, 0},
        {pack(192, 0, 0, 171), 32, 0},
        {pack(192, 0, 2, 0), 24, 0},
        {pack(192, 31, 196, 0), 24, 1},
        {pack(192, 52, 193, 0), 24, 1},
        {pack(192, 88, 99, 0), 24, 0},
        {pack(192, 88, 99, 2), 32, 0},
        {pack(192, 168, 0, 0), 16, 0},
        {pack(192, 175, 48, 0), 24, 1},
        {pack(198, 18, 0, 0), 15, 0},
        {pack(198, 51, 100, 0), 24, 0},
        {pack(203, 0, 113, 0), 24, 0},
        {pack(240, 0, 0, 0), 4, 0},
        {pack(255, 255, 255, 255), 32, 0}
    };

    @Test
    void acceptsOneTwoAndThreeDigitOctets() {
        for (long packedAddress : List.of(
                pack(11, 7, 88, 123),
                pack(12, 34, 5, 167),
                pack(13, 99, 100, 254))) {
            String candidate = address(packedAddress);

            assertOnlyCandidate(candidate, candidate);
            assertTrue(candidate.chars().filter(character -> character == '.').count() == 3);
        }
    }

    @Test
    void enforcesOctetValueAndWidthBoundaries() {
        int[] values = {-1, 0, 1, 8, 9, 10, 11, 98, 99, 100, 101, 254, 255, 256};
        for (int value : values) {
            String content = address(11, 22, 33, value);
            if (value >= 0 && value <= 255) {
                assertOnlyCandidate(content, content);
            } else {
                assertTrue(PublicIpv4Detector.detect(content).isEmpty());
            }
        }
    }

    @Test
    void detectsAcrossFixtureAndNetworkTextPunctuation() {
        String candidate = address(pack(11, 22, 123, 234));
        List<String> fixtures = List.of(
                candidate,
                "\"" + candidate + "\"",
                "'" + candidate + "'",
                "[" + candidate + "]",
                "(" + candidate + ")",
                "{\"address\":\"" + candidate + "\"}",
                "address: " + candidate,
                "<address>" + candidate + "</address>",
                "address=" + candidate,
                "name," + candidate + ",next",
                "text (" + candidate + ").",
                "Host: " + candidate + "\r\n",
                "VALUES ('" + candidate + "');",
                "https://" + candidate + "/asset",
                "https://fixture.invalid/" + candidate + "/asset",
                "https://[" + candidate + "]:8443/asset",
                candidate + ":8443",
                candidate + ":00080/asset",
                candidate + "/asset",
                candidate + "!",
                candidate + ":");

        for (String fixture : fixtures) {
            assertOnlyCandidate(fixture, candidate);
        }
    }

    @Test
    void returnsImmutableOrderedNonOverlappingDeterministicResults() {
        String first = address(pack(11, 22, 33, 44));
        String second = address(pack(12, 34, 56, 78));
        String third = address(pack(13, 45, 67, 189));
        String content = first + ", " + second + "; " + third;

        List<PublicIpv4Candidate> candidates = PublicIpv4Detector.detect(content);

        assertTrue(candidates.size() == 3);
        assertTrue(candidates.get(0).startInclusive() < candidates.get(1).startInclusive());
        assertTrue(candidates.get(1).startInclusive() < candidates.get(2).startInclusive());
        assertTrue(candidates.get(0).endExclusive() <= candidates.get(1).startInclusive());
        assertTrue(candidates.get(1).endExclusive() <= candidates.get(2).startInclusive());
        assertEquals(candidates, PublicIpv4Detector.detect(content));
        assertEquals(candidates, PublicIpv4Detector.detect(content));
        assertThrows(
                UnsupportedOperationException.class,
                () -> candidates.add(new PublicIpv4Candidate(0, 1)));
    }

    @Test
    void reportsUtf16OffsetsAfterSupplementaryContent() {
        String prefix = new String(Character.toChars(0x1f603)) + " note: ";
        String candidate = address(pack(11, 22, 33, 144));
        String content = prefix + candidate;

        List<PublicIpv4Candidate> candidates = PublicIpv4Detector.detect(content);

        assertTrue(candidates.size() == 1);
        assertCandidate(content, candidates.getFirst(), prefix.length(), candidate);
    }

    @Test
    void rejectsMalformedOctetAndPeriodStructuresWithoutRecovery() {
        String candidate = address(pack(11, 22, 33, 144));
        List<String> malformed = List.of(
                rawOctets("11", "22", "33"),
                rawOctets("11", "22", "33", "44", "55"),
                rawOctets("11", "", "22", "33"),
                "." + candidate,
                candidate + ".",
                candidate + "..",
                candidate + ".5",
                rawOctets("11", "1234", "22", "33"),
                rawOctets("11", "256", "22", "33"),
                rawOctets("11", "022", "33", "44"),
                rawOctets("011", "22", "33", "44"),
                "9" + candidate,
                candidate + "7",
                candidate.replace(".", ""),
                "0x" + candidate,
                Long.toString(pack(11, 22, 33, 44)));

        assertNone(malformed);
    }

    @Test
    void rejectsSignsWhitespaceControlsAndNonAsciiPeriods() {
        String candidate = address(pack(11, 22, 33, 144));
        int firstPeriod = candidate.indexOf('.');
        List<String> malformed = new ArrayList<>();
        malformed.add("+" + candidate);
        malformed.add("-" + candidate);
        malformed.add(replaceAt(candidate, firstPeriod, " ."));
        malformed.add(replaceAt(candidate, firstPeriod, ". "));
        malformed.add(replaceAt(candidate, firstPeriod, "\t"));
        malformed.add(replaceAt(candidate, firstPeriod, "\n"));
        malformed.add(replaceAt(candidate, firstPeriod, "\r"));
        malformed.add(replaceAt(candidate, firstPeriod, "\u0000"));
        malformed.add(replaceAt(candidate, firstPeriod, "\u00a0"));
        malformed.add(replaceAt(candidate, firstPeriod, "\u2003"));
        for (String period : List.of(
                "\u2024", "\u3002", "\ufe52", "\uff0e", "\uff61")) {
            malformed.add(replaceAt(candidate, firstPeriod, period));
        }
        for (String punctuation : List.of(",", ";", "|", "#")) {
            malformed.add(replaceAt(candidate, firstPeriod, punctuation));
        }

        assertNone(malformed);
    }

    @Test
    void rejectsUnicodeAndSurrogateEnvelopesWithoutRecovery() {
        String candidate = address(pack(11, 22, 33, 144));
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
                String.valueOf('\ud800'),
                String.valueOf('\udc00'));

        for (String character : strongCharacters) {
            assertTrue(PublicIpv4Detector.detect(character + candidate).isEmpty());
            assertTrue(PublicIpv4Detector.detect(candidate + character).isEmpty());
            assertTrue(PublicIpv4Detector.detect(replaceAt(candidate, 4, character)).isEmpty());
        }
    }

    @Test
    void rejectsIdentifierHostnameEmailAndConnectorBridges() {
        String candidate = address(pack(11, 22, 33, 144));
        List<String> connectors = List.of(
                "_",
                "-",
                "--",
                "@",
                "\\",
                "$",
                "\u20ac",
                "\u2014",
                "\u203f",
                "\u00a0",
                "\u2007",
                "!",
                "?");

        assertNone(List.of(
                "prefix" + candidate,
                candidate + "suffix",
                "host." + candidate,
                candidate + ".example",
                "name@" + candidate,
                candidate + "@example",
                "v" + candidate,
                candidate + ".5",
                "_" + candidate,
                candidate + "_",
                "field_" + candidate,
                candidate + "_field",
                candidate + "+suffix",
                candidate + ":80+suffix"));
        for (String connector : connectors) {
            assertTrue(PublicIpv4Detector.detect("prefix" + connector + candidate).isEmpty());
            assertTrue(PublicIpv4Detector.detect(candidate + connector + "suffix").isEmpty());
        }
    }

    @Test
    void distinguishesHostPortsAndPathsFromMalformedColonContexts() {
        String candidate = address(pack(11, 22, 33, 144));
        for (String suffix : List.of(":0", ":99999", ":00080", ":80/path", "/path", "/v1", "//path")) {
            assertOnlyCandidate(candidate + suffix, candidate);
        }

        assertNone(List.of(
                ":" + candidate,
                "key:" + candidate,
                candidate + "::80",
                candidate + ":80:90",
                candidate + ":port",
                candidate + ":+80",
                candidate + ":-1",
                candidate + ":\u0661",
                candidate + ":.",
                candidate + ":.suffix",
                candidate + ":\u2024suffix",
                candidate + ":80.example",
                candidate + ":80_",
                candidate + ":80_,",
                candidate + "://path"));
    }

    @Test
    void rejectsCidrLikeSuffixesWithoutValidatingNetworks() {
        String candidate = address(pack(11, 22, 33, 144));
        for (String suffix : List.of(
                "/0",
                "/1",
                "/31",
                "/32",
                "/33",
                "/999",
                "/01",
                "/+1",
                "/-1",
                "/\u0661",
                "/\u2160",
                "/\u00b2",
                "//24")) {
            assertTrue(PublicIpv4Detector.detect(candidate + suffix).isEmpty());
        }
    }

    @Test
    void rejectsIpv6AndMappedIpv6Envelopes() {
        String candidate = address(pack(11, 22, 33, 144));

        assertNone(List.of(
                "::" + candidate,
                "2001:db8::" + candidate,
                "::ffff:" + candidate,
                "[::ffff:" + candidate + "]",
                "1:" + candidate,
                candidate + "::1",
                candidate + ":80:1"));
    }

    @Test
    void excludesEveryReviewedNonPublicCategory() {
        long[] categorySamples = {
            pack(0, 1, 2, 3),
            pack(10, 1, 2, 3),
            pack(100, 64, 2, 3),
            pack(127, 1, 2, 3),
            pack(169, 254, 2, 3),
            pack(172, 16, 2, 3),
            pack(192, 0, 0, 8),
            pack(192, 0, 2, 3),
            pack(192, 88, 99, 3),
            pack(192, 168, 2, 3),
            pack(198, 18, 2, 3),
            pack(198, 51, 100, 3),
            pack(203, 0, 113, 3),
            pack(224, 1, 2, 3),
            pack(240, 1, 2, 3),
            pack(255, 255, 255, 255)
        };

        for (long packedAddress : categorySamples) {
            assertTrue(PublicIpv4Detector.detect(address(packedAddress)).isEmpty());
        }
    }

    @Test
    void matchesEverySpecialRegistryPrefixBoundaryIndependently() {
        for (long[] prefix : SPECIAL_PREFIXES) {
            long mask = prefixMask((int) prefix[1]);
            long first = prefix[0] & mask;
            long last = first | ~mask & ADDRESS_MASK;

            assertSourceExpectation(first);
            assertSourceExpectation(last);
            if (first > 0) {
                assertSourceExpectation(first - 1);
            }
            if (last < ADDRESS_MASK) {
                assertSourceExpectation(last + 1);
            }
        }
    }

    @Test
    void preservesMostSpecificExceptionsAndOrdinaryEligibleSpace() {
        for (long packedAddress : List.of(
                pack(192, 0, 0, 9),
                pack(192, 0, 0, 10),
                pack(192, 31, 196, 1),
                pack(192, 52, 193, 1),
                pack(192, 175, 48, 1),
                pack(11, 22, 33, 144),
                pack(128, 66, 1, 2))) {
            assertSourceExpectation(packedAddress);
            assertOnlyCandidate(address(packedAddress), address(packedAddress));
        }

        assertSourceExpectation(pack(192, 0, 0, 8));
        assertSourceExpectation(pack(192, 0, 0, 11));
    }

    @Test
    void enforcesMulticastReservedAndBroadcastBoundaries() {
        for (long packedAddress : List.of(
                pack(223, 255, 255, 255),
                pack(224, 0, 0, 0),
                pack(239, 255, 255, 255),
                pack(240, 0, 0, 0),
                pack(255, 255, 255, 254),
                pack(255, 255, 255, 255))) {
            assertSourceExpectation(packedAddress);
        }
    }

    @Test
    void consumesLongMalformedEnvelopeWithoutRecovery() {
        String candidate = address(pack(11, 22, 33, 144));
        StringBuilder content = new StringBuilder();
        for (int index = 0; index < 2_000; index++) {
            content.append(candidate).append('-');
        }
        content.append("suffix");

        assertTrue(PublicIpv4Detector.detect(content.toString()).isEmpty());
    }

    private static void assertSourceExpectation(long packedAddress) {
        String content = address(packedAddress);
        List<PublicIpv4Candidate> candidates = PublicIpv4Detector.detect(content);
        if (expectedEligible(packedAddress)) {
            assertTrue(candidates.size() == 1);
            assertCandidate(content, candidates.getFirst(), 0, content);
        } else {
            assertTrue(candidates.isEmpty());
        }
    }

    private static boolean expectedEligible(long packedAddress) {
        if ((packedAddress & 0xf000_0000L) == 0xe000_0000L) {
            return false;
        }

        int mostSpecific = -1;
        boolean eligible = true;
        for (long[] prefix : SPECIAL_PREFIXES) {
            int prefixLength = (int) prefix[1];
            long mask = prefixMask(prefixLength);
            if (prefixLength > mostSpecific
                    && (packedAddress & mask) == (prefix[0] & mask)) {
                mostSpecific = prefixLength;
                eligible = prefix[2] == 1;
            }
        }
        return eligible;
    }

    private static long prefixMask(int prefixLength) {
        return ADDRESS_MASK << 32 - prefixLength & ADDRESS_MASK;
    }

    private static void assertOnlyCandidate(String content, String expected) {
        List<PublicIpv4Candidate> candidates = PublicIpv4Detector.detect(content);
        int start = content.indexOf(expected);

        assertTrue(start >= 0);
        assertTrue(candidates.size() == 1);
        assertCandidate(content, candidates.getFirst(), start, expected);
    }

    private static void assertCandidate(
            String content,
            PublicIpv4Candidate candidate,
            int expectedStart,
            String expected) {
        assertTrue(candidate.startInclusive() == expectedStart);
        assertTrue(candidate.endExclusive() == expectedStart + expected.length());
        assertTrue(expected.equals(
                content.substring(candidate.startInclusive(), candidate.endExclusive())));
    }

    private static void assertNone(List<String> contents) {
        for (String content : contents) {
            assertTrue(PublicIpv4Detector.detect(content).isEmpty());
        }
    }

    private static String address(long packedAddress) {
        return address(
                (int) (packedAddress >>> 24 & 0xff),
                (int) (packedAddress >>> 16 & 0xff),
                (int) (packedAddress >>> 8 & 0xff),
                (int) (packedAddress & 0xff));
    }

    private static String address(int first, int second, int third, int fourth) {
        return rawOctets(
                Integer.toString(first),
                Integer.toString(second),
                Integer.toString(third),
                Integer.toString(fourth));
    }

    private static String rawOctets(String... octets) {
        return String.join(".", octets);
    }

    private static long pack(int first, int second, int third, int fourth) {
        return (long) first << 24
                | (long) second << 16
                | (long) third << 8
                | fourth;
    }

    private static String replaceAt(String value, int index, String replacement) {
        return value.substring(0, index) + replacement + value.substring(index + 1);
    }
}
