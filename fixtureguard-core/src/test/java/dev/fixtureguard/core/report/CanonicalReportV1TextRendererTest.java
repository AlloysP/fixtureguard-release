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
import dev.fixtureguard.core.finding.SafeFindingFactory;
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiverEvaluator;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CanonicalReportV1TextRendererTest {
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void rendersAllSixNormativeCompleteOutputsExactly() throws Exception {
        EvaluatedFinding active = finding(
                "a/b.txt",
                "\nxxplaceholder",
                "public_ipv4",
                3,
                EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding unwaived = finding(
                "fixtures/example.json",
                "placeholder",
                "email",
                0,
                EvaluatedFinding.WaiverState.UNWAIVED);
        EvaluatedFinding expired = finding(
                "fixtures/échantillon.txt",
                "\n".repeat(16) + "12345678placeholder",
                "fr_phone",
                24,
                EvaluatedFinding.WaiverState.EXPIRED);

        String activeLine =
                "finding detectorId=\"public_ipv4\" severity=\"error\" path=\"a/b.txt\""
                        + " line=2 column=3"
                        + " fingerprint=\"fgfp1:"
                        + "607a67f63bf7dbb428b4cd54c00f78c127bdae09afc6a6ab084806dd677b4403\""
                        + " waiverState=\"active\""
                        + " message=\"Potential public-IPv4 candidate\"\n";
        String unwaivedLine =
                "finding detectorId=\"email\" severity=\"error\""
                        + " path=\"fixtures/example.json\" line=1 column=1"
                        + " fingerprint=\"fgfp1:"
                        + "b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea\""
                        + " waiverState=\"unwaived\""
                        + " message=\"Potential email candidate\"\n";
        String expiredLine =
                "finding detectorId=\"fr_phone\" severity=\"error\""
                        + " path=\"fixtures/échantillon.txt\" line=17 column=9"
                        + " fingerprint=\"fgfp1:"
                        + "6379bfa958de63f70315f3c5f1dc0c64d1c839e0e0a70d390b5b42654be83aed\""
                        + " waiverState=\"expired\""
                        + " message=\"Potential French-phone candidate\"\n";

        assertText(
                "fixtureguard.text.v1 outcome=clean\n",
                CanonicalReportV1.create(List.of()));
        assertText(
                "fixtureguard.text.v1 outcome=clean\n" + activeLine,
                CanonicalReportV1.create(List.of(active)));
        assertText(
                "fixtureguard.text.v1 outcome=failing\n" + unwaivedLine,
                CanonicalReportV1.create(List.of(unwaived)));
        assertText(
                "fixtureguard.text.v1 outcome=failing\n" + expiredLine,
                CanonicalReportV1.create(List.of(expired)));
        assertText(
                "fixtureguard.text.v1 outcome=failing\n"
                        + activeLine
                        + unwaivedLine
                        + expiredLine,
                CanonicalReportV1.create(List.of(active, unwaived, expired)));
        assertText(
                "fixtureguard.text.v1 outcome=failing\n" + unwaivedLine + unwaivedLine,
                CanonicalReportV1.create(List.of(unwaived, unwaived)));
    }

    @Test
    void preservesModelOrderIdentityMultiplicityAndExactLineGrammar() throws Exception {
        SafeFinding safeFinding =
                safeFinding("fixtures/equal.txt", "placeholder", "email", 0);
        EvaluatedFinding active =
                evaluate(safeFinding, EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding unwaived =
                evaluate(safeFinding, EvaluatedFinding.WaiverState.UNWAIVED);
        CanonicalReportV1 report =
                CanonicalReportV1.create(List.of(active, unwaived, unwaived));
        List<EvaluatedFinding> retained = report.findings();

        String rendered = new String(CanonicalReportV1TextRenderer.render(report), UTF_8);

        assertSame(retained, report.findings());
        assertSame(active, report.findings().get(0));
        assertSame(unwaived, report.findings().get(1));
        assertSame(unwaived, report.findings().get(2));
        assertEquals(3, occurrences(rendered, "finding detectorId=\"email\""));
        assertEquals(1, occurrences(rendered, "waiverState=\"active\""));
        assertEquals(2, occurrences(rendered, "waiverState=\"unwaived\""));
        assertTrue(rendered.indexOf("waiverState=\"active\"")
                < rendered.indexOf("waiverState=\"unwaived\""));
        assertTrue(rendered.startsWith("fixtureguard.text.v1 outcome=failing\n"));
        assertFalse(rendered.contains("fixtureguard.report.v1"));
        assertFalse(rendered.contains(" count="));
        assertFalse(rendered.contains(" index="));
        assertFalse(rendered.contains("schema="));
        assertFalse(rendered.contains("\n\n"));

        EvaluatedFinding coordinates = finding(
                "z/coordinates.txt",
                "\n".repeat(122) + "x".repeat(455) + "placeholder",
                "email",
                577,
                EvaluatedFinding.WaiverState.UNWAIVED);
        String coordinateText = new String(
                CanonicalReportV1TextRenderer.render(
                        CanonicalReportV1.create(List.of(coordinates))),
                UTF_8);
        assertTrue(coordinateText.contains(" line=123 column=456 "));
        assertFalse(coordinateText.contains(" line=0123"));
        assertFalse(coordinateText.contains(" column=0456"));
    }

    @Test
    void implementsTheClosedEscapeInventoryAndDirectScalarBoundaries() throws Exception {
        StringBuilder displayName = new StringBuilder("controls-");
        for (int codePoint = 0; codePoint <= 0x001f; codePoint++) {
            displayName.appendCodePoint(codePoint);
        }
        displayName.append("-c1-");
        for (int codePoint = 0x007f; codePoint <= 0x009f; codePoint++) {
            displayName.appendCodePoint(codePoint);
        }
        displayName.append("-quote\"-reverse\\-solidus/");
        displayName.appendCodePoint(0x2028);
        displayName.appendCodePoint(0x2029);
        displayName.append("-ordinary-é-combining-e");
        displayName.appendCodePoint(0x0301);
        displayName.append("-supplementary-");
        displayName.appendCodePoint(0x1f600);
        displayName.append("-listed-");
        for (int codePoint : listedBidirectionalControls()) {
            displayName.appendCodePoint(codePoint);
        }
        displayName.append("-unlisted-");
        for (int codePoint : unlistedBoundaryScalars()) {
            displayName.appendCodePoint(codePoint);
        }
        displayName.append(".txt");

        EvaluatedFinding finding =
                CanonicalReportV1JsonRendererTest.createDisplayPathFinding(
                        temporaryDirectory,
                        displayName.toString(),
                        EvaluatedFinding.WaiverState.UNWAIVED);
        byte[] output = CanonicalReportV1TextRenderer.render(
                CanonicalReportV1.create(List.of(finding)));
        String rendered = new String(output, UTF_8);
        String renderedPath = rendered.substring(
                rendered.indexOf(" path=\"") + " path=\"".length(),
                rendered.indexOf("\" line="));

        for (int codePoint = 0; codePoint <= 0x001f; codePoint++) {
            assertTrue(renderedPath.contains(controlEscape(codePoint)));
        }
        for (int codePoint = 0x007f; codePoint <= 0x009f; codePoint++) {
            assertTrue(renderedPath.contains(unicodeEscape(codePoint)));
            assertFalse(renderedPath.contains(new String(Character.toChars(codePoint))));
        }
        assertTrue(renderedPath.contains("-quote\\\"-reverse\\\\-solidus/"));
        assertFalse(renderedPath.contains("solidus\\/"));
        assertTrue(renderedPath.contains("\\u2028\\u2029"));
        assertTrue(renderedPath.contains("ordinary-é-combining-e\u0301"));
        assertTrue(renderedPath.contains("supplementary-\uD83D\uDE00"));
        assertFalse(renderedPath.contains("\\u00e9"));
        assertFalse(renderedPath.contains("\\ud83d"));

        for (int codePoint : listedBidirectionalControls()) {
            assertTrue(renderedPath.contains(unicodeEscape(codePoint)));
            assertFalse(contains(output, scalarBytes(codePoint)));
        }
        for (int codePoint : unlistedBoundaryScalars()) {
            assertTrue(contains(output, scalarBytes(codePoint)));
            assertFalse(renderedPath.contains(unicodeEscape(codePoint)));
        }

        assertEquals(2, countByte(output, (byte) '\n'));
        assertEquals(0, countByte(output, (byte) '\r'));
        assertEquals(0, countByte(output, (byte) '\t'));
        assertEquals('\n', output[output.length - 1]);
        assertFalse(output.length >= 3
                && output[0] == (byte) 0xef
                && output[1] == (byte) 0xbb
                && output[2] == (byte) 0xbf);
    }

    @Test
    void fixedDomainStringsCannotIntroduceListedFormattingControls() throws Exception {
        List<EvaluatedFinding> findings = new ArrayList<>();
        String[] detectorIds = {
            "email", "payment_card", "iban", "public_ipv4", "fr_phone"
        };
        EvaluatedFinding.WaiverState[] states = {
            EvaluatedFinding.WaiverState.UNWAIVED,
            EvaluatedFinding.WaiverState.ACTIVE,
            EvaluatedFinding.WaiverState.EXPIRED
        };
        for (int index = 0; index < detectorIds.length; index++) {
            SafeFinding safeFinding = safeFinding(
                    "fixed/" + index + ".txt",
                    "placeholder",
                    detectorIds[index],
                    0);
            for (EvaluatedFinding.WaiverState state : states) {
                findings.add(evaluate(safeFinding, state));
            }
        }
        CanonicalReportV1 report = CanonicalReportV1.create(findings);
        byte[] rendered = CanonicalReportV1TextRenderer.render(report);

        for (EvaluatedFinding finding : report.findings()) {
            for (String fixedValue : List.of(
                    finding.detectorId(),
                    finding.severity(),
                    finding.fingerprint(),
                    waiverStateToken(finding.waiverState()),
                    finding.message())) {
                for (int codePoint : listedBidirectionalControls()) {
                    assertFalse(fixedValue.codePoints().anyMatch(value -> value == codePoint));
                }
            }
        }
        for (String fixedValue :
                List.of("fixtureguard.text.v1", "clean", "failing")) {
            for (int codePoint : listedBidirectionalControls()) {
                assertFalse(fixedValue.codePoints().anyMatch(value -> value == codePoint));
            }
        }
        for (int codePoint : listedBidirectionalControls()) {
            assertFalse(contains(rendered, scalarBytes(codePoint)));
        }
    }

    @Test
    void rejectsNullAndMalformedUnicodeAtomicallyWithFixedDiagnostics() throws Exception {
        NullPointerException nullFailure = assertThrows(
                NullPointerException.class,
                () -> CanonicalReportV1TextRenderer.render(null));
        assertFailure(nullFailure, "report is required");

        EvaluatedFinding valid = finding(
                "a-valid.txt",
                "placeholder",
                "email",
                0,
                EvaluatedFinding.WaiverState.UNWAIVED);
        String marker = "controlled-path-marker";
        List<String> malformedNames = List.of(
                marker + "-" + (char) 0xd800 + ".txt",
                marker + "-" + (char) 0xdc00 + ".txt",
                marker + "-" + (char) 0xd800 + "x" + (char) 0xdc00 + ".txt");

        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            for (String malformedName : malformedNames) {
                EvaluatedFinding malformed =
                        CanonicalReportV1JsonRendererTest.createDisplayPathFinding(
                                temporaryDirectory,
                                malformedName,
                                EvaluatedFinding.WaiverState.UNWAIVED);
                CanonicalReportV1 report =
                        CanonicalReportV1.create(List.of(valid, malformed));

                IllegalArgumentException failure = assertThrows(
                        IllegalArgumentException.class,
                        () -> CanonicalReportV1TextRenderer.render(report));

                assertFailure(failure, "report contains invalid Unicode");
                assertFalse(failure.toString().contains(marker));
                assertSame(valid, report.findings().getFirst());
                assertSame(malformed, report.findings().getLast());
            }
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
        assertTrue(new String(
                        CanonicalReportV1TextRenderer.render(
                                CanonicalReportV1.create(List.of(valid))),
                        UTF_8)
                .startsWith("fixtureguard.text.v1 outcome=failing\n"));
    }

    @Test
    void isFreshDeterministicSilentAmbientIndependentAndJsonPreserving() throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        Path fixturePath = root.resolve("fixtures/item.txt");
        Files.createDirectories(fixturePath.getParent());
        Files.writeString(fixturePath, "placeholder", UTF_8);
        LoadedFixture fixture =
                FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures/item.txt")))
                        .getFirst();
        SafeFinding safeFinding = SafeFindingFactory.create(fixture, "email", 0);
        EvaluatedFinding finding =
                evaluate(safeFinding, EvaluatedFinding.WaiverState.ACTIVE);
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(finding));
        List<EvaluatedFinding> retained = report.findings();
        byte[] baseline = CanonicalReportV1TextRenderer.render(report);
        byte[] jsonBaseline = CanonicalReportV1JsonRenderer.render(report);

        Files.delete(fixturePath);
        Files.delete(fixturePath.getParent());
        Files.delete(root);

        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        String originalLineSeparator = System.getProperty("line.separator");
        String originalFileEncoding = System.getProperty("file.encoding");
        String propertyName = "fixtureguard.text.renderer.synthetic";
        String originalSyntheticProperty = System.getProperty(propertyName);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        byte[] changedDefaults;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            System.setProperty("line.separator", "\r\n");
            System.setProperty("file.encoding", "UTF-16");
            System.setProperty(propertyName, "controlled-property-marker");
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            changedDefaults = CanonicalReportV1TextRenderer.render(report);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalTimeZone);
            restoreProperty("line.separator", originalLineSeparator);
            restoreProperty("file.encoding", originalFileEncoding);
            restoreProperty(propertyName, originalSyntheticProperty);
        }

        assertArrayEquals(baseline, changedDefaults);
        assertNotSame(baseline, changedDefaults);
        changedDefaults[0] = '!';
        byte[] afterMutation = CanonicalReportV1TextRenderer.render(report);
        assertArrayEquals(baseline, afterMutation);
        assertNotSame(baseline, afterMutation);
        assertArrayEquals(jsonBaseline, CanonicalReportV1JsonRenderer.render(report));
        assertSame(retained, report.findings());
        assertSame(finding, report.findings().getFirst());
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    private void assertText(String expected, CanonicalReportV1 report) {
        byte[] output = CanonicalReportV1TextRenderer.render(report);
        assertArrayEquals(expected.getBytes(UTF_8), output);
        assertEquals('\n', output[output.length - 1]);
        assertFalse(output.length >= 3
                && output[0] == (byte) 0xef
                && output[1] == (byte) 0xbb
                && output[2] == (byte) 0xbf);
    }

    private EvaluatedFinding finding(
            String relativePath,
            String content,
            String detectorId,
            int candidateStartUtf16Offset,
            EvaluatedFinding.WaiverState state)
            throws Exception {
        return evaluate(
                safeFinding(relativePath, content, detectorId, candidateStartUtf16Offset),
                state);
    }

    private SafeFinding safeFinding(
            String relativePath,
            String content,
            String detectorId,
            int candidateStartUtf16Offset)
            throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        Path path = root.resolve(relativePath);
        Files.createDirectories(path.getParent());
        Files.writeString(path, content, UTF_8);
        LoadedFixture fixture =
                FixtureSelector.selectAndLoad(root, List.of(Path.of(relativePath))).getFirst();
        return SafeFindingFactory.create(fixture, detectorId, candidateStartUtf16Offset);
    }

    private static EvaluatedFinding evaluate(
            SafeFinding finding, EvaluatedFinding.WaiverState state) {
        List<ExactFingerprintWaiver> waivers = switch (state) {
            case UNWAIVED -> List.of();
            case ACTIVE -> List.of(ExactFingerprintWaiver.create(
                    finding.fingerprint(), "reviewed-placeholder", "2026-04-30"));
            case EXPIRED -> List.of(ExactFingerprintWaiver.create(
                    finding.fingerprint(), "reviewed-placeholder", "2026-04-29"));
        };
        return ExactFingerprintWaiverEvaluator.evaluate(
                        List.of(finding), waivers, REFERENCE_DATE)
                .getFirst();
    }

    private static int[] listedBidirectionalControls() {
        return new int[] {
            0x061c,
            0x200e,
            0x200f,
            0x202a,
            0x202b,
            0x202c,
            0x202d,
            0x202e,
            0x2066,
            0x2067,
            0x2068,
            0x2069
        };
    }

    private static int[] unlistedBoundaryScalars() {
        return new int[] {
            0x061b, 0x061d, 0x200d, 0x2010, 0x202f, 0x2060, 0x2065, 0x206a
        };
    }

    private static String controlEscape(int codePoint) {
        return switch (codePoint) {
            case 0x0008 -> "\\b";
            case 0x0009 -> "\\t";
            case 0x000a -> "\\n";
            case 0x000c -> "\\f";
            case 0x000d -> "\\r";
            default -> unicodeEscape(codePoint);
        };
    }

    private static String unicodeEscape(int codePoint) {
        char[] escaped = {'\\', 'u', '0', '0', '0', '0'};
        for (int index = escaped.length - 1; index >= 2; index--) {
            int nibble = codePoint & 0x0f;
            escaped[index] = (char) (nibble < 10 ? '0' + nibble : 'a' + nibble - 10);
            codePoint >>>= 4;
        }
        return new String(escaped);
    }

    private static String waiverStateToken(EvaluatedFinding.WaiverState state) {
        return switch (state) {
            case UNWAIVED -> "unwaived";
            case ACTIVE -> "active";
            case EXPIRED -> "expired";
        };
    }

    private static byte[] scalarBytes(int codePoint) {
        return new String(Character.toChars(codePoint)).getBytes(UTF_8);
    }

    private static boolean contains(byte[] source, byte[] target) {
        for (int index = 0; index <= source.length - target.length; index++) {
            boolean match = true;
            for (int offset = 0; offset < target.length; offset++) {
                if (source[index + offset] != target[offset]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return true;
            }
        }
        return false;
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
