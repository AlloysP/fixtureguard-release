package dev.fixtureguard.core.detector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class EmailDetectorTest {
    @Test
    void acceptsConservativeAsciiDotAtoms() {
        String first = "a.b+tag!#$%&'*-/=?^_`{|}~@Mixed-Case.fixture";
        String second = "simple@sub.Example.dev";
        String content = first + " " + second;

        List<EmailCandidate> candidates = EmailDetector.detect(content);

        assertTrue(candidates.size() == 2);
        assertCandidate(content, candidates.get(0), 0, first);
        assertCandidate(content, candidates.get(1), first.length() + 1, second);
    }

    @Test
    void acceptsPunycodeShapedLdhLabels() {
        String content = "local@xn--fixture-label.dev";

        assertOnlyCandidate(content, content);
    }

    @Test
    void detectsAtContentEdgesAndAcrossFixturePunctuation() {
        String edge = "edge@fixture.dev";
        assertOnlyCandidate(edge, edge);

        List<List<String>> fixtures = List.of(
                List.of("{\"contact\":\"json@fixture.dev\"}", "json@fixture.dev"),
                List.of("contact: yaml@fixture.dev", "yaml@fixture.dev"),
                List.of("<contact>xml@fixture.dev</contact>", "xml@fixture.dev"),
                List.of("contact = properties@fixture.dev", "properties@fixture.dev"),
                List.of("name,csv@fixture.dev,next", "csv@fixture.dev"),
                List.of("(text@fixture.dev)", "text@fixture.dev"),
                List.of("To: http@fixture.dev\r\n", "http@fixture.dev"),
                List.of("VALUES ('sql@fixture.dev');", "sql@fixture.dev"));

        for (List<String> fixture : fixtures) {
            assertOnlyCandidate(fixture.get(0), fixture.get(1));
        }
    }

    @Test
    void detectsBeforeTerminalExclamation() {
        String prefix = "\ud83d\ude03 note: ";
        String expected = "terminal@fixture.dev";

        assertOnlyCandidateBefore(prefix + expected + "! next", expected, '!');
    }

    @Test
    void detectsBeforeTerminalQuestionMark() {
        String expected = "terminal@fixture.dev";

        assertOnlyCandidateBefore("contact: " + expected + "?\nnext: value", expected, '?');
    }

    @Test
    void detectsBeforeAsymmetricClosingQuote() {
        String expected = "terminal@fixture.dev";

        assertOnlyCandidateBefore("VALUES ('context " + expected + "');", expected, '\'');
    }

    @Test
    void rejectsTerminalLookingPunctuationBeforeStrongContinuation() {
        assertNone(List.of(
                "local@domain.dev!suffix",
                "local@domain.dev?7",
                "local@domain.dev'suffix",
                "local@domain.dev!_suffix",
                "local@domain.dev?@suffix",
                "local@domain.dev?\u00e9suffix",
                "local@domain.dev'\\suffix"));
    }

    @Test
    void returnsImmutableOrderedNonOverlappingDeterministicResults() {
        String first = "first@fixture.dev";
        String second = "second@fixture.dev";
        String third = "third@fixture.dev";
        String content = first + ", " + second + "; " + third;

        List<EmailCandidate> candidates = EmailDetector.detect(content);

        assertTrue(candidates.size() == 3);
        assertTrue(candidates.get(0).startInclusive() < candidates.get(1).startInclusive());
        assertTrue(candidates.get(1).startInclusive() < candidates.get(2).startInclusive());
        assertTrue(candidates.get(0).endExclusive() <= candidates.get(1).startInclusive());
        assertTrue(candidates.get(1).endExclusive() <= candidates.get(2).startInclusive());
        assertEquals(candidates, EmailDetector.detect(content));
        assertEquals(candidates, EmailDetector.detect(content));
        assertThrows(
                UnsupportedOperationException.class,
                () -> candidates.add(new EmailCandidate(0, 1)));
    }

    @Test
    void reportsUtf16OffsetsAfterNonAsciiPrefix() {
        String prefix = "\ud83d\ude03 ";
        String expected = "offset@fixture.dev";
        String content = prefix + expected;

        List<EmailCandidate> candidates = EmailDetector.detect(content);

        assertTrue(candidates.size() == 1);
        EmailCandidate candidate = candidates.getFirst();
        assertTrue(candidate.startInclusive() == prefix.length());
        assertTrue(candidate.endExclusive() == content.length());
        assertTrue(expected.equals(
                content.substring(candidate.startInclusive(), candidate.endExclusive())));
    }

    @Test
    void excludesEveryReservedFamilyAndSubdomainCaseInsensitively() {
        List<String> domains = List.of(
                "example.com",
                "sub.example.com",
                "SuB.ExAmPlE.CoM",
                "example.net",
                "sub.example.net",
                "SuB.ExAmPlE.NeT",
                "example.org",
                "sub.example.org",
                "deep.Example.Org",
                "example",
                "sub.example",
                "sub.EXAMPLE",
                "test",
                "sub.test",
                "sub.Test",
                "invalid",
                "sub.invalid",
                "sub.INVALID",
                "localhost",
                "sub.localhost",
                "sub.LocalHost");

        for (String domain : domains) {
            assertTrue(EmailDetector.detect("local@" + domain).isEmpty());
        }
    }

    @Test
    void keepsReservedWordLookalikesEligible() {
        List<String> domains = List.of(
                "notexample.com",
                "example.commerce",
                "example.net.dev",
                "example.organic",
                "mytest",
                "test.dev",
                "invalidated",
                "localhosted");

        for (String domain : domains) {
            String content = "local@" + domain;
            assertOnlyCandidate(content, content);
        }
    }

    @Test
    void rejectsMissingPartsDotsAndWhitespaceOrControlSplits() {
        assertNone(List.of(
                "@domain.dev",
                "local@",
                ".local@domain.dev",
                "local.@domain.dev",
                "local..part@domain.dev",
                "local @domain.dev",
                "local@ domain.dev",
                "local\t@domain.dev",
                "local@\ndomain.dev",
                "local\u0000@domain.dev"));
    }

    @Test
    void rejectsMalformedDomains() {
        assertNone(List.of(
                "local@.domain.dev",
                "local@domain..dev",
                "local@domain.dev.",
                "local@-domain.dev",
                "local@domain-.dev",
                "local@domain.-dev",
                "local@domain_.dev",
                "local@domain.123",
                "local@[127.0.0.1]",
                "local@doma\u00efn.dev"));
    }

    @Test
    void rejectsQuotedCommentedEscapedAndUnicodeLocals() {
        assertNone(List.of(
                "\"local\"@domain.dev",
                "local(comment)@domain.dev",
                "local(comment)part@domain.dev",
                "local\\part@domain.dev",
                "local@domain.dev(comment)",
                "local@domain.dev()",
                "l\u00f6cal@domain.dev"));
    }

    @Test
    void rejectsMultipleSeparatorsAndEmbeddedMalformedTokens() {
        assertNone(List.of(
                "local@@domain.dev",
                "local@middle@domain.dev",
                ".suffix@domain.dev",
                "prefix\\suffix@domain.dev",
                "prefix\u00e9suffix@domain.dev",
                "local@domain.dev\\suffix"));
    }

    @Test
    void rejectsSupplementaryUnicodeInsidePlausibleTokens() {
        String supplementaryLetter = new String(Character.toChars(0x10400));

        assertTrue(EmailDetector.detect(
                        supplementaryLetter + "local@domain.dev")
                .isEmpty());
        assertTrue(EmailDetector.detect(
                        "local@domain" + supplementaryLetter + ".dev")
                .isEmpty());
    }

    @Test
    void enforcesLocalPartLengthBoundariesWithoutSuffixRecovery() {
        String domain = "fixture.dev";
        String below = "a".repeat(63) + "@" + domain;
        String at = "a".repeat(64) + "@" + domain;
        String above = "a".repeat(65) + "@" + domain;

        assertOnlyCandidate(below, below);
        assertOnlyCandidate(at, at);
        assertTrue(EmailDetector.detect(above).isEmpty());
    }

    @Test
    void enforcesDomainLabelLengthBoundariesWithoutSuffixRecovery() {
        String below = "local@" + "a".repeat(62) + ".dev";
        String at = "local@" + "a".repeat(63) + ".dev";
        String above = "local@" + "a".repeat(64) + ".dev";

        assertOnlyCandidate(below, below);
        assertOnlyCandidate(at, at);
        assertTrue(EmailDetector.detect(above).isEmpty());
    }

    @Test
    void enforcesDomainLengthBoundaries() {
        String belowDomain = domainOfLength(252);
        String atDomain = domainOfLength(253);
        String aboveDomain = domainOfLength(254);
        String below = "a@" + belowDomain;
        String at = "a@" + atDomain;
        String above = "a@" + aboveDomain;

        assertTrue(belowDomain.length() == 252);
        assertTrue(atDomain.length() == 253);
        assertTrue(aboveDomain.length() == 254);
        assertOnlyCandidate(below, below);
        assertTrue(EmailDetector.detect(at).isEmpty());
        assertTrue(EmailDetector.detect(above).isEmpty());
    }

    @Test
    void enforcesWholeCandidateLengthBoundaries() {
        String below = "a@" + domainOfLength(251);
        String at = "a@" + domainOfLength(252);
        String above = "a@" + domainOfLength(253);

        assertTrue(below.length() == 253);
        assertTrue(at.length() == 254);
        assertTrue(above.length() == 255);
        assertOnlyCandidate(below, below);
        assertOnlyCandidate(at, at);
        assertTrue(EmailDetector.detect(above).isEmpty());
    }

    private static void assertOnlyCandidate(String content, String expected) {
        List<EmailCandidate> candidates = EmailDetector.detect(content);
        int start = content.indexOf(expected);
        assertTrue(start >= 0);
        assertTrue(candidates.size() == 1);
        assertCandidate(content, candidates.getFirst(), start, expected);
    }

    private static void assertOnlyCandidateBefore(
            String content, String expected, char delimiter) {
        List<EmailCandidate> candidates = EmailDetector.detect(content);
        int start = content.indexOf(expected);
        assertTrue(start >= 0);
        assertTrue(candidates.size() == 1);
        EmailCandidate candidate = candidates.getFirst();
        assertCandidate(content, candidate, start, expected);
        assertTrue(content.charAt(candidate.endExclusive()) == delimiter);
    }

    private static void assertCandidate(
            String content, EmailCandidate candidate, int expectedStart, String expected) {
        assertTrue(candidate.startInclusive() == expectedStart);
        assertTrue(candidate.endExclusive() == expectedStart + expected.length());
        assertTrue(expected.equals(
                content.substring(candidate.startInclusive(), candidate.endExclusive())));
    }

    private static void assertNone(List<String> contents) {
        for (String content : contents) {
            assertTrue(EmailDetector.detect(content).isEmpty());
        }
    }

    private static String domainOfLength(int length) {
        List<String> labels = new ArrayList<>();
        int remaining = length;
        while (remaining > 63) {
            labels.add("a".repeat(63));
            remaining -= 64;
        }
        labels.add("a".repeat(remaining));
        return String.join(".", labels);
    }
}
