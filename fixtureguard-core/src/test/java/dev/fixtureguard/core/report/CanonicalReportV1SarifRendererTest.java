package dev.fixtureguard.core.report;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;

class CanonicalReportV1SarifRendererTest {
    private static final String ACTIVE_FINGERPRINT =
            "fgfp1:607a67f63bf7dbb428b4cd54c00f78c127bdae09afc6a6ab084806dd677b4403";
    private static final String UNWAIVED_FINGERPRINT =
            "fgfp1:b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea";
    private static final String EXPIRED_FINGERPRINT =
            "fgfp1:6379bfa958de63f70315f3c5f1dc0c64d1c839e0e0a70d390b5b42654be83aed";

    @Test
    void rendersExactD022EmptyAndMixedExamples() throws Exception {
        String empty =
                "{\"version\":\"2.1.0\",\"$schema\":"
                        + "\"https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/"
                        + "schemas/sarif-schema-2.1.0.json\",\"runs\":[{\"tool\":{\"driver\":{"
                        + "\"name\":\"FixtureGuard\",\"rules\":[],\"isComprehensive\":false,"
                        + "\"properties\":{\"fixtureguardSarifMapping\":"
                        + "\"fixtureguard.sarif.v1\"}}},\"newlineSequences\":["
                        + "\"\\r\\n\",\"\\r\",\"\\n\"],\"columnKind\":"
                        + "\"unicodeCodePoints\",\"results\":[]}]}\n";
        assertArrayEquals(
                empty.getBytes(UTF_8),
                CanonicalReportV1SarifRenderer.render(CanonicalReportV1.create(List.of())));

        EvaluatedFinding active = finding(
                "public_ipv4",
                "a/b.txt",
                2,
                3,
                ACTIVE_FINGERPRINT,
                EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding unwaived = finding(
                "email",
                "fixtures/example.json",
                1,
                1,
                UNWAIVED_FINGERPRINT,
                EvaluatedFinding.WaiverState.UNWAIVED);
        EvaluatedFinding expired = finding(
                "fr_phone",
                "fixtures/échantillon.txt",
                17,
                9,
                EXPIRED_FINGERPRINT,
                EvaluatedFinding.WaiverState.EXPIRED);
        String expected =
                "{\"version\":\"2.1.0\",\"$schema\":"
                        + "\"https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/"
                        + "schemas/sarif-schema-2.1.0.json\",\"runs\":[{\"tool\":{\"driver\":{"
                        + "\"name\":\"FixtureGuard\",\"rules\":[{\"id\":\"email\","
                        + "\"shortDescription\":{\"text\":\"Potential email candidate\"},"
                        + "\"defaultConfiguration\":{\"enabled\":true,\"level\":\"error\"}},"
                        + "{\"id\":\"public_ipv4\",\"shortDescription\":{\"text\":"
                        + "\"Potential public-IPv4 candidate\"},\"defaultConfiguration\":{"
                        + "\"enabled\":true,\"level\":\"error\"}},{\"id\":\"fr_phone\","
                        + "\"shortDescription\":{\"text\":"
                        + "\"Potential French-phone candidate\"},\"defaultConfiguration\":{"
                        + "\"enabled\":true,\"level\":\"error\"}}],"
                        + "\"isComprehensive\":false,\"properties\":{"
                        + "\"fixtureguardSarifMapping\":\"fixtureguard.sarif.v1\"}}},"
                        + "\"newlineSequences\":[\"\\r\\n\",\"\\r\",\"\\n\"],"
                        + "\"columnKind\":\"unicodeCodePoints\",\"results\":[{"
                        + "\"ruleId\":\"public_ipv4\",\"ruleIndex\":1,\"level\":\"error\","
                        + "\"message\":{\"text\":\"Potential public-IPv4 candidate\"},"
                        + "\"locations\":[{\"physicalLocation\":{\"artifactLocation\":{"
                        + "\"uri\":\"a/b.txt\"},\"region\":{\"startLine\":2,"
                        + "\"startColumn\":3,\"endColumn\":3}}}],\"partialFingerprints\":{"
                        + "\"fixtureguard/fgfp/v1\":\"" + ACTIVE_FINGERPRINT + "\"},"
                        + "\"suppressions\":[{\"kind\":\"external\",\"status\":"
                        + "\"accepted\"}],\"properties\":{\"fixtureguardWaiverState\":"
                        + "\"active\"}},{\"ruleId\":\"email\",\"ruleIndex\":0,"
                        + "\"level\":\"error\",\"message\":{\"text\":"
                        + "\"Potential email candidate\"},\"locations\":[{"
                        + "\"physicalLocation\":{\"artifactLocation\":{\"uri\":"
                        + "\"fixtures/example.json\"},\"region\":{\"startLine\":1,"
                        + "\"startColumn\":1,\"endColumn\":1}}}],\"partialFingerprints\":{"
                        + "\"fixtureguard/fgfp/v1\":\"" + UNWAIVED_FINGERPRINT + "\"},"
                        + "\"suppressions\":[],\"properties\":{"
                        + "\"fixtureguardWaiverState\":\"unwaived\"}},{\"ruleId\":"
                        + "\"fr_phone\",\"ruleIndex\":2,\"level\":\"error\","
                        + "\"message\":{\"text\":\"Potential French-phone candidate\"},"
                        + "\"locations\":[{\"physicalLocation\":{\"artifactLocation\":{"
                        + "\"uri\":\"fixtures/%C3%A9chantillon.txt\"},\"region\":{"
                        + "\"startLine\":17,\"startColumn\":9,\"endColumn\":9}}}],"
                        + "\"partialFingerprints\":{\"fixtureguard/fgfp/v1\":\""
                        + EXPIRED_FINGERPRINT + "\"},\"suppressions\":[],\"properties\":{"
                        + "\"fixtureguardWaiverState\":\"expired\"}}]}]}\n";

        assertArrayEquals(
                expected.getBytes(UTF_8),
                CanonicalReportV1SarifRenderer.render(
                        CanonicalReportV1.create(List.of(active, unwaived, expired))));
    }

    @Test
    void rendersStandaloneWaiverStatesAndRepeatedEqualResultsExactly() throws Exception {
        String unwaivedResult = expectedIbanResult(
                fingerprint('1'), "[]", "unwaived");
        assertArrayEquals(
                expectedIbanReport(unwaivedResult).getBytes(UTF_8),
                CanonicalReportV1SarifRenderer.render(CanonicalReportV1.create(List.of(finding(
                        "iban",
                        "fixtures/item.txt",
                        3,
                        5,
                        fingerprint('1'),
                        EvaluatedFinding.WaiverState.UNWAIVED)))));

        String activeResult = expectedIbanResult(
                fingerprint('2'),
                "[{\"kind\":\"external\",\"status\":\"accepted\"}]",
                "active");
        EvaluatedFinding active = finding(
                "iban",
                "fixtures/item.txt",
                3,
                5,
                fingerprint('2'),
                EvaluatedFinding.WaiverState.ACTIVE);
        assertArrayEquals(
                expectedIbanReport(activeResult).getBytes(UTF_8),
                CanonicalReportV1SarifRenderer.render(CanonicalReportV1.create(List.of(active))));

        String expiredResult = expectedIbanResult(
                fingerprint('3'), "[]", "expired");
        assertArrayEquals(
                expectedIbanReport(expiredResult).getBytes(UTF_8),
                CanonicalReportV1SarifRenderer.render(CanonicalReportV1.create(List.of(finding(
                        "iban",
                        "fixtures/item.txt",
                        3,
                        5,
                        fingerprint('3'),
                        EvaluatedFinding.WaiverState.EXPIRED)))));

        assertArrayEquals(
                expectedIbanReport(activeResult + "," + activeResult).getBytes(UTF_8),
                CanonicalReportV1SarifRenderer.render(
                        CanonicalReportV1.create(List.of(active, active))));
    }

    @Test
    void filtersDescriptorsByFixedPrecedenceAndUsesFilteredIndexes() throws Exception {
        EvaluatedFinding firstResult = finding(
                "fr_phone",
                "a-first.txt",
                1,
                1,
                fingerprint('1'),
                EvaluatedFinding.WaiverState.UNWAIVED);
        EvaluatedFinding secondResult = finding(
                "email",
                "z-second.txt",
                1,
                1,
                fingerprint('2'),
                EvaluatedFinding.WaiverState.UNWAIVED);
        String filtered = render(firstResult, secondResult);

        assertTrue(filtered.indexOf("\"id\":\"email\"")
                < filtered.indexOf("\"id\":\"fr_phone\""));
        assertTrue(filtered.indexOf("\"ruleId\":\"fr_phone\",\"ruleIndex\":1")
                < filtered.indexOf("\"ruleId\":\"email\",\"ruleIndex\":0"));
        assertTrue(filtered.contains("\"isComprehensive\":false"));
        assertFalse(filtered.contains("\"enabled\":false"));

        EvaluatedFinding repeated = finding(
                "public_ipv4",
                "repeated.txt",
                4,
                7,
                fingerprint('3'),
                EvaluatedFinding.WaiverState.ACTIVE);
        String repeatedOutput = render(repeated, repeated);
        assertEquals(1, occurrences(repeatedOutput, "\"id\":\"public_ipv4\""));
        assertEquals(
                2,
                occurrences(
                        repeatedOutput,
                        "\"ruleId\":\"public_ipv4\",\"ruleIndex\":0"));
        assertEquals(2, occurrences(repeatedOutput, repeated.fingerprint()));

        EvaluatedFinding loneFinalRule = finding(
                "fr_phone",
                "single.txt",
                2,
                2,
                fingerprint('4'),
                EvaluatedFinding.WaiverState.ACTIVE);
        String single = render(loneFinalRule);
        assertTrue(single.contains("\"ruleId\":\"fr_phone\",\"ruleIndex\":0"));
        assertFalse(single.contains("\"ruleIndex\":4"));
    }

    @Test
    void emitsAllFiveRulesMessagesAndConditionalComprehensiveness() throws Exception {
        CanonicalReportV1 allFive = allFiveReport();
        String output = new String(CanonicalReportV1SarifRenderer.render(allFive), UTF_8);

        assertInOrder(
                output,
                "\"id\":\"email\"",
                "\"id\":\"payment_card\"",
                "\"id\":\"iban\"",
                "\"id\":\"public_ipv4\"",
                "\"id\":\"fr_phone\"");
        assertTrue(output.contains("\"isComprehensive\":true"));
        assertEquals(5, occurrences(output, "\"enabled\":true,\"level\":\"error\""));
        assertTrue(output.contains("\"ruleId\":\"fr_phone\",\"ruleIndex\":4"));
        assertTrue(output.contains("\"ruleId\":\"payment_card\",\"ruleIndex\":1"));
        assertTrue(output.contains("\"ruleId\":\"public_ipv4\",\"ruleIndex\":3"));
        assertTrue(output.contains("\"ruleId\":\"email\",\"ruleIndex\":0"));
        assertTrue(output.contains("\"ruleId\":\"iban\",\"ruleIndex\":2"));
        for (String message : List.of(
                "Potential email candidate",
                "Potential payment-card candidate",
                "Potential IBAN candidate",
                "Potential public-IPv4 candidate",
                "Potential French-phone candidate")) {
            assertEquals(2, occurrences(output, message));
        }
    }

    @Test
    void projectsAllWaiverStatesWithoutRejectedStatusOrOutcomeMetadata() throws Exception {
        EvaluatedFinding unwaived = finding(
                "iban",
                "same.txt",
                3,
                5,
                fingerprint('5'),
                EvaluatedFinding.WaiverState.UNWAIVED);
        EvaluatedFinding active = finding(
                "iban",
                "same.txt",
                3,
                5,
                fingerprint('5'),
                EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding expired = finding(
                "iban",
                "same.txt",
                3,
                5,
                fingerprint('5'),
                EvaluatedFinding.WaiverState.EXPIRED);
        String output = render(unwaived, active, expired);

        assertEquals(
                1,
                occurrences(
                        output,
                        "\"suppressions\":[],\"properties\":{"
                                + "\"fixtureguardWaiverState\":\"unwaived\"}"));
        assertEquals(
                1,
                occurrences(
                        output,
                        "\"suppressions\":[{\"kind\":\"external\",\"status\":"
                                + "\"accepted\"}],\"properties\":{"
                                + "\"fixtureguardWaiverState\":\"active\"}"));
        assertEquals(
                1,
                occurrences(
                        output,
                        "\"suppressions\":[],\"properties\":{"
                                + "\"fixtureguardWaiverState\":\"expired\"}"));
        assertFalse(output.contains("\"status\":\"rejected\""));
        assertFalse(output.contains("\"kind\":\"fail\""));
        assertFalse(output.contains("\"outcome\""));
        assertFalse(output.contains("\"count\""));
        assertFalse(output.contains("\"exit"));
        assertFalse(output.contains("resolvedDetector"));
    }

    @Test
    void encodesEveryUriBoundaryLexicallyWithShortestUppercaseUtf8() throws Exception {
        String path =
                "fixtures/AZaz09-._~/percent% space \u0000\u001f/"
                        + "\u061c\u200e\u200f\u202a\u202b\u202c\u202d\u202e"
                        + "\u2066\u2067\u2068\u2069/:/?#[]@!$&'()*+,;=\\/"
                        + "é-e\u0301-\uD83D\uDE00.txt";
        EvaluatedFinding finding = finding(
                "email",
                path,
                1,
                1,
                fingerprint('6'),
                EvaluatedFinding.WaiverState.UNWAIVED);
        String output = render(finding);
        String uri =
                "fixtures/AZaz09-._~/percent%25%20space%20%00%1F/"
                        + "%D8%9C%E2%80%8E%E2%80%8F%E2%80%AA%E2%80%AB%E2%80%AC"
                        + "%E2%80%AD%E2%80%AE%E2%81%A6%E2%81%A7%E2%81%A8%E2%81%A9/"
                        + "%3A/%3F%23%5B%5D%40%21%24%26%27%28%29%2A%2B%2C%3B%3D%5C/"
                        + "%C3%A9-e%CC%81-%F0%9F%98%80.txt";

        assertTrue(output.contains("\"artifactLocation\":{\"uri\":\"" + uri + "\"}"));
        assertFalse(output.contains("%c3"));
        assertFalse(output.contains("%f0"));
        assertFalse(output.contains("%e2"));
        assertFalse(output.contains("%d8"));
        assertFalse(output.contains("%uff"));

        StringBuilder controls = new StringBuilder("controls-");
        for (char character = 0; character <= 0x1f; character++) {
            controls.append(character);
        }
        controls.append(".txt");
        String controlsOutput = render(finding(
                "email",
                controls.toString(),
                1,
                1,
                fingerprint('0'),
                EvaluatedFinding.WaiverState.UNWAIVED));
        assertTrue(controlsOutput.contains(
                "\"uri\":\"controls-"
                        + "%00%01%02%03%04%05%06%07%08%09%0A%0B%0C%0D%0E%0F"
                        + "%10%11%12%13%14%15%16%17%18%19%1A%1B%1C%1D%1E%1F.txt\""));

        String nearDotSegments = render(finding(
                "email",
                "a/.hidden/b/..name/c.txt",
                1,
                1,
                fingerprint('7'),
                EvaluatedFinding.WaiverState.UNWAIVED));
        assertTrue(nearDotSegments.contains("\"uri\":\"a/.hidden/b/..name/c.txt\""));

        String literalPercent = render(finding(
                "email",
                "literal%2F.txt",
                1,
                1,
                fingerprint('8'),
                EvaluatedFinding.WaiverState.UNWAIVED));
        assertTrue(literalPercent.contains("\"uri\":\"literal%252F.txt\""));
        assertFalse(literalPercent.contains("\"uri\":\"literal%2F.txt\""));

        String scalarBoundaries = render(finding(
                "email",
                "boundaries-\u007f\u0080\u07ff\u0800\uffff\uD800\uDC00\uDBFF\uDFFF.txt",
                1,
                1,
                fingerprint('9'),
                EvaluatedFinding.WaiverState.UNWAIVED));
        assertTrue(scalarBoundaries.contains(
                "\"uri\":\"boundaries-%7F%C2%80%DF%BF%E0%A0%80%EF%BF%BF"
                        + "%F0%90%80%80%F4%8F%BF%BF.txt\""));

        EvaluatedFinding rawFirst = finding(
                "email",
                "z-result.txt",
                1,
                1,
                fingerprint('a'),
                EvaluatedFinding.WaiverState.UNWAIVED);
        EvaluatedFinding rawSecond = finding(
                "email",
                "é-result.txt",
                1,
                1,
                fingerprint('b'),
                EvaluatedFinding.WaiverState.UNWAIVED);
        String order = render(rawFirst, rawSecond);
        assertTrue(order.indexOf("\"uri\":\"z-result.txt\"")
                < order.indexOf("\"uri\":\"%C3%A9-result.txt\""));
    }

    @Test
    void usesTheExactJsonScalarGrammarAndCanonicalFraming() throws Exception {
        Method appendJsonString = CanonicalReportV1SarifRenderer.class.getDeclaredMethod(
                "appendJsonString", StringBuilder.class, String.class);
        appendJsonString.setAccessible(true);
        StringBuilder encoded = new StringBuilder();
        appendJsonString.invoke(
                null,
                encoded,
                "\"\\\b\t\n\f\r\u0000\u000b\u001f/-é-e\u0301-\uD83D\uDE00");
        assertEquals(
                "\"\\\"\\\\\\b\\t\\n\\f\\r\\u0000\\u000b\\u001f/"
                        + "-é-e\u0301-\uD83D\uDE00\"",
                encoded.toString());

        byte[] output = CanonicalReportV1SarifRenderer.render(allFiveReport());
        assertEquals('{', output[0]);
        assertEquals('}', output[output.length - 2]);
        assertEquals('\n', output[output.length - 1]);
        assertEquals(1, countByte(output, (byte) '\n'));
        assertEquals(0, countByte(output, (byte) '\r'));
        assertEquals(0, countByte(output, (byte) '\t'));
        assertFalse(new String(output, UTF_8).contains(": "));
        assertFalse(new String(output, UTF_8).contains(", "));
        assertFalse(new String(output, UTF_8).contains("\\/"));
        assertFalse(startsWith(output, new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0xbf}));
    }

    @Test
    void isFreshDeterministicSilentAmbientIndependentAndNonMutating() throws Exception {
        EvaluatedFinding finding = finding(
                "payment_card",
                "fixtures/item.txt",
                8,
                13,
                fingerprint('8'),
                EvaluatedFinding.WaiverState.ACTIVE);
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(finding));
        List<EvaluatedFinding> retained = report.findings();
        byte[] baseline = CanonicalReportV1SarifRenderer.render(report);

        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        String originalSeparator = System.getProperty("line.separator");
        String originalEncoding = System.getProperty("file.encoding");
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        byte[] changed;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            System.setProperty("line.separator", "\r\n");
            System.setProperty("file.encoding", "UTF-16");
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            changed = CanonicalReportV1SarifRenderer.render(report);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalTimeZone);
            restoreProperty("line.separator", originalSeparator);
            restoreProperty("file.encoding", originalEncoding);
        }

        assertArrayEquals(baseline, changed);
        assertNotSame(baseline, changed);
        changed[0] = '!';
        byte[] afterMutation = CanonicalReportV1SarifRenderer.render(report);
        assertArrayEquals(baseline, afterMutation);
        assertNotSame(baseline, afterMutation);
        assertSame(retained, report.findings());
        assertSame(finding, report.findings().getFirst());
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void rejectsEveryMalformedModelBeforeReturningBytesWithFixedFailures() throws Exception {
        NullPointerException nullFailure = assertThrows(
                NullPointerException.class,
                () -> CanonicalReportV1SarifRenderer.render(null));
        assertFailure(nullFailure, "report is required");

        List<CanonicalReportV1> malformed = new ArrayList<>();
        malformed.add(withFindingField("detectorId", "unknown"));
        malformed.add(withFindingField("severity", "warning"));
        malformed.add(withFindingField("repositoryRelativePath", ""));
        malformed.add(withFindingField("repositoryRelativePath", "/private/item.txt"));
        malformed.add(withFindingField("repositoryRelativePath", "fixtures/"));
        malformed.add(withFindingField("repositoryRelativePath", "fixtures//item.txt"));
        malformed.add(withFindingField("repositoryRelativePath", "fixtures/./item.txt"));
        malformed.add(withFindingField("repositoryRelativePath", "fixtures/../item.txt"));
        malformed.add(withFindingField("line", 0));
        malformed.add(withFindingField("line", -1));
        malformed.add(withFindingField("column", 0));
        malformed.add(withFindingField("column", -1));
        malformed.add(withFindingField("fingerprint", "fgfp2:" + "a".repeat(64)));
        malformed.add(withFindingField("fingerprint", "fgfp1:" + "A".repeat(64)));
        malformed.add(withFindingField("fingerprint", "fgfp1:" + "a".repeat(63)));
        malformed.add(withFindingField("fingerprint", "fgfp1:" + "a".repeat(65)));
        malformed.add(withFindingField("fingerprint", "fgfp1:" + "g".repeat(64)));
        malformed.add(withFindingField("message", "Alternate category"));
        malformed.add(withFindingField("repositoryRelativePath", "bad-\uD800.txt"));
        malformed.add(withFindingField("repositoryRelativePath", "bad-\uDC00.txt"));
        malformed.add(withFindingField("repositoryRelativePath", "bad-\uD800x\uDC00.txt"));
        malformed.add(withFindingField("detectorId", "bad-\uDC00"));
        malformed.add(withFindingField("severity", "bad-\uD800"));
        malformed.add(withFindingField("fingerprint", "fgfp1:" + "a".repeat(63) + "\uD800"));
        malformed.add(withFindingField("message", "bad-\uD800"));
        malformed.add(withFindingField("detectorId", null));
        malformed.add(withFindingField("severity", null));
        malformed.add(withFindingField("repositoryRelativePath", null));
        malformed.add(withFindingField("fingerprint", null));
        malformed.add(withFindingField("message", null));
        malformed.add(withWaiverState(null));
        malformed.add(withNullSafeFinding());
        malformed.add(withNullFindings());
        malformed.add(withNullFindingMember());
        malformed.addAll(withEveryBrokenCanonicalOrder());

        for (CanonicalReportV1 report : malformed) {
            IllegalArgumentException failure = assertThrows(
                    IllegalArgumentException.class,
                    () -> CanonicalReportV1SarifRenderer.render(report));
            assertFailure(failure, "report is invalid");
        }
    }

    @Test
    void propagatesFatalErrorsWithoutTranslation() throws Exception {
        AssertionError fatal = new AssertionError("controlled-fatal-marker");
        List<EvaluatedFinding> fatalList = new AbstractList<>() {
            @Override
            public EvaluatedFinding get(int index) {
                throw fatal;
            }

            @Override
            public int size() {
                return 1;
            }
        };
        CanonicalReportV1 report = CanonicalReportV1.create(List.of());
        setField(report, "findings", fatalList);

        assertSame(
                fatal,
                assertThrows(
                        AssertionError.class,
                        () -> CanonicalReportV1SarifRenderer.render(report)));
    }

    static CanonicalReportV1 allFiveReport() throws Exception {
        return CanonicalReportV1.create(List.of(
                finding(
                        "fr_phone",
                        "a.txt",
                        1,
                        1,
                        fingerprint('9'),
                        EvaluatedFinding.WaiverState.ACTIVE),
                finding(
                        "payment_card",
                        "b.txt",
                        2,
                        2,
                        fingerprint('a'),
                        EvaluatedFinding.WaiverState.UNWAIVED),
                finding(
                        "public_ipv4",
                        "c.txt",
                        3,
                        3,
                        fingerprint('b'),
                        EvaluatedFinding.WaiverState.EXPIRED),
                finding(
                        "email",
                        "d.txt",
                        4,
                        4,
                        fingerprint('c'),
                        EvaluatedFinding.WaiverState.ACTIVE),
                finding(
                        "iban",
                        "e.txt",
                        5,
                        5,
                        fingerprint('d'),
                        EvaluatedFinding.WaiverState.UNWAIVED)));
    }

    static EvaluatedFinding finding(
            String detectorId,
            String path,
            int line,
            int column,
            String fingerprint,
            EvaluatedFinding.WaiverState waiverState)
            throws Exception {
        Constructor<SafeFinding> safeConstructor = SafeFinding.class.getDeclaredConstructor(
                String.class,
                String.class,
                String.class,
                int.class,
                int.class,
                String.class,
                String.class);
        safeConstructor.setAccessible(true);
        SafeFinding safeFinding = safeConstructor.newInstance(
                detectorId,
                "error",
                path,
                line,
                column,
                fingerprint,
                message(detectorId));
        Constructor<EvaluatedFinding> evaluatedConstructor =
                EvaluatedFinding.class.getDeclaredConstructor(
                        SafeFinding.class, EvaluatedFinding.WaiverState.class);
        evaluatedConstructor.setAccessible(true);
        return evaluatedConstructor.newInstance(safeFinding, waiverState);
    }

    private static String render(EvaluatedFinding... findings) {
        return new String(
                CanonicalReportV1SarifRenderer.render(
                        CanonicalReportV1.create(List.of(findings))),
                UTF_8);
    }

    private static String expectedIbanReport(String results) {
        return "{\"version\":\"2.1.0\",\"$schema\":"
                + "\"https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/"
                + "schemas/sarif-schema-2.1.0.json\",\"runs\":[{\"tool\":{\"driver\":{"
                + "\"name\":\"FixtureGuard\",\"rules\":[{\"id\":\"iban\","
                + "\"shortDescription\":{\"text\":\"Potential IBAN candidate\"},"
                + "\"defaultConfiguration\":{\"enabled\":true,\"level\":\"error\"}}],"
                + "\"isComprehensive\":false,\"properties\":{\"fixtureguardSarifMapping\":"
                + "\"fixtureguard.sarif.v1\"}}},\"newlineSequences\":[\"\\r\\n\","
                + "\"\\r\",\"\\n\"],\"columnKind\":\"unicodeCodePoints\",\"results\":["
                + results
                + "]}]}\n";
    }

    private static String expectedIbanResult(
            String fingerprint, String suppressions, String waiverState) {
        return "{\"ruleId\":\"iban\",\"ruleIndex\":0,\"level\":\"error\",\"message\":{"
                + "\"text\":\"Potential IBAN candidate\"},\"locations\":[{"
                + "\"physicalLocation\":{\"artifactLocation\":{\"uri\":"
                + "\"fixtures/item.txt\"},\"region\":{\"startLine\":3,\"startColumn\":5,"
                + "\"endColumn\":5}}}],\"partialFingerprints\":{\"fixtureguard/fgfp/v1\":"
                + "\""
                + fingerprint
                + "\"},\"suppressions\":"
                + suppressions
                + ",\"properties\":{\"fixtureguardWaiverState\":\""
                + waiverState
                + "\"}}";
    }

    private static CanonicalReportV1 withFindingField(String fieldName, Object value)
            throws Exception {
        EvaluatedFinding finding = finding(
                "email",
                "fixtures/item.txt",
                1,
                1,
                fingerprint('e'),
                EvaluatedFinding.WaiverState.UNWAIVED);
        Field safeField = EvaluatedFinding.class.getDeclaredField("finding");
        safeField.setAccessible(true);
        setField(safeField.get(finding), fieldName, value);
        return CanonicalReportV1.create(List.of(finding));
    }

    private static CanonicalReportV1 withWaiverState(
            EvaluatedFinding.WaiverState waiverState) throws Exception {
        EvaluatedFinding finding = finding(
                "email",
                "fixtures/item.txt",
                1,
                1,
                fingerprint('e'),
                EvaluatedFinding.WaiverState.UNWAIVED);
        setField(finding, "waiverState", waiverState);
        return CanonicalReportV1.create(List.of(finding));
    }

    private static CanonicalReportV1 withNullFindings() throws Exception {
        CanonicalReportV1 report = CanonicalReportV1.create(List.of());
        setField(report, "findings", null);
        return report;
    }

    private static CanonicalReportV1 withNullSafeFinding() throws Exception {
        EvaluatedFinding finding = finding(
                "email",
                "fixtures/item.txt",
                1,
                1,
                fingerprint('e'),
                EvaluatedFinding.WaiverState.UNWAIVED);
        setField(finding, "finding", null);
        return CanonicalReportV1.create(List.of(finding));
    }

    private static CanonicalReportV1 withNullFindingMember() throws Exception {
        EvaluatedFinding finding = finding(
                "email",
                "fixtures/item.txt",
                1,
                1,
                fingerprint('e'),
                EvaluatedFinding.WaiverState.UNWAIVED);
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(finding));
        List<EvaluatedFinding> values = new ArrayList<>();
        values.add(finding);
        values.add(null);
        setField(report, "findings", values);
        return report;
    }

    private static List<CanonicalReportV1> withEveryBrokenCanonicalOrder() throws Exception {
        return List.of(
                outOfOrder(
                        finding("email", "a.txt", 1, 1, fingerprint('1'),
                                EvaluatedFinding.WaiverState.UNWAIVED),
                        finding("email", "b.txt", 1, 1, fingerprint('2'),
                                EvaluatedFinding.WaiverState.UNWAIVED)),
                outOfOrder(
                        finding("email", "same.txt", 1, 1, fingerprint('1'),
                                EvaluatedFinding.WaiverState.UNWAIVED),
                        finding("email", "same.txt", 2, 1, fingerprint('2'),
                                EvaluatedFinding.WaiverState.UNWAIVED)),
                outOfOrder(
                        finding("email", "same.txt", 1, 1, fingerprint('1'),
                                EvaluatedFinding.WaiverState.UNWAIVED),
                        finding("email", "same.txt", 1, 2, fingerprint('2'),
                                EvaluatedFinding.WaiverState.UNWAIVED)),
                outOfOrder(
                        finding("email", "same.txt", 1, 1, fingerprint('1'),
                                EvaluatedFinding.WaiverState.UNWAIVED),
                        finding("iban", "same.txt", 1, 1, fingerprint('2'),
                                EvaluatedFinding.WaiverState.UNWAIVED)),
                outOfOrder(
                        finding("email", "same.txt", 1, 1, fingerprint('1'),
                                EvaluatedFinding.WaiverState.UNWAIVED),
                        finding("email", "same.txt", 1, 1, fingerprint('2'),
                                EvaluatedFinding.WaiverState.UNWAIVED)));
    }

    private static CanonicalReportV1 outOfOrder(
            EvaluatedFinding first, EvaluatedFinding second) throws Exception {
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(first, second));
        setField(report, "findings", List.of(second, first));
        return report;
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static String message(String detectorId) {
        return switch (detectorId) {
            case "email" -> "Potential email candidate";
            case "payment_card" -> "Potential payment-card candidate";
            case "iban" -> "Potential IBAN candidate";
            case "public_ipv4" -> "Potential public-IPv4 candidate";
            case "fr_phone" -> "Potential French-phone candidate";
            default -> "Potential email candidate";
        };
    }

    private static String fingerprint(char hex) {
        return "fgfp1:" + Character.toString(hex).repeat(64);
    }

    private static void assertInOrder(String value, String... tokens) {
        int previous = -1;
        for (String token : tokens) {
            int current = value.indexOf(token);
            assertTrue(current > previous);
            previous = current;
        }
    }

    private static int occurrences(String value, String target) {
        int count = 0;
        int index = 0;
        while ((index = value.indexOf(target, index)) >= 0) {
            count++;
            index += target.length();
        }
        return count;
    }

    private static int countByte(byte[] bytes, byte target) {
        int count = 0;
        for (byte value : bytes) {
            if (value == target) {
                count++;
            }
        }
        return count;
    }

    private static boolean startsWith(byte[] value, byte[] prefix) {
        if (value.length < prefix.length) {
            return false;
        }
        for (int index = 0; index < prefix.length; index++) {
            if (value[index] != prefix[index]) {
                return false;
            }
        }
        return true;
    }

    private static void restoreProperty(String name, String value) {
        if (value == null) {
            System.clearProperty(name);
        } else {
            System.setProperty(name, value);
        }
    }

    private static void assertFailure(RuntimeException failure, String message) {
        assertEquals(message, failure.getMessage());
        assertEquals(null, failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }
}
