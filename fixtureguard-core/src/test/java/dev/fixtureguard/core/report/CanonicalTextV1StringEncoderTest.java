package dev.fixtureguard.core.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.waiver.EvaluatedFinding;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CanonicalTextV1StringEncoderTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void encodesEmptyQuotationReverseSolidusSolidusAndDirectUnicodeExactly() {
        assertEquals("\"\"", CanonicalTextV1StringEncoder.encodeQuoted(""));
        assertEquals(
                "\"quote\\\" reverse\\\\ solidus/\"",
                CanonicalTextV1StringEncoder.encodeQuoted("quote\" reverse\\ solidus/"));

        String composed = "é";
        String decomposed = "e\u0301";
        String supplementary = new String(Character.toChars(0x1f600));
        assertEquals(quoted(composed), CanonicalTextV1StringEncoder.encodeQuoted(composed));
        assertEquals(quoted(decomposed), CanonicalTextV1StringEncoder.encodeQuoted(decomposed));
        assertEquals(
                quoted(supplementary),
                CanonicalTextV1StringEncoder.encodeQuoted(supplementary));
        assertNotEquals(
                CanonicalTextV1StringEncoder.encodeQuoted(composed),
                CanonicalTextV1StringEncoder.encodeQuoted(decomposed));
    }

    @Test
    void encodesEveryC0AndC1ControlWithExactLowercaseSpelling() {
        for (int codePoint = 0; codePoint <= 0x001f; codePoint++) {
            String scalar = String.valueOf((char) codePoint);
            String encoded = CanonicalTextV1StringEncoder.encodeQuoted(scalar);
            assertEquals(quoted(controlEscape(codePoint)), encoded);
            assertFalse(encoded.contains(scalar));
        }
        for (int codePoint = 0x007f; codePoint <= 0x009f; codePoint++) {
            String scalar = String.valueOf((char) codePoint);
            String encoded = CanonicalTextV1StringEncoder.encodeQuoted(scalar);
            assertEquals(quoted(unicodeEscape(codePoint)), encoded);
            assertFalse(encoded.contains(scalar));
        }
    }

    @Test
    void encodesLineSeparatorsAndTheClosedBidirectionalInventoryExactly() {
        for (int codePoint : lineSeparatorsAndBidirectionalControls()) {
            String scalar = new String(Character.toChars(codePoint));
            String encoded = CanonicalTextV1StringEncoder.encodeQuoted(scalar);
            assertEquals(quoted(unicodeEscape(codePoint)), encoded);
            assertFalse(encoded.contains(scalar));
            assertEquals(encoded, encoded.toLowerCase());
        }
    }

    @Test
    void emitsUnlistedBoundaryScalarsDirectlyWithoutNormalization() {
        for (int codePoint : unlistedBoundaryScalars()) {
            String scalar = new String(Character.toChars(codePoint));
            String encoded = CanonicalTextV1StringEncoder.encodeQuoted(scalar);
            assertEquals(quoted(scalar), encoded);
            assertTrue(encoded.contains(scalar));
            assertFalse(encoded.contains(unicodeEscape(codePoint)));
        }
    }

    @Test
    void publicEncoderAndExistingReportRendererKeepExactEscapeParity() throws Exception {
        StringBuilder path = new StringBuilder("parity/quote\"-reverse\\-solidus/");
        for (int codePoint = 0; codePoint <= 0x001f; codePoint++) {
            path.appendCodePoint(codePoint);
        }
        for (int codePoint = 0x007f; codePoint <= 0x009f; codePoint++) {
            path.appendCodePoint(codePoint);
        }
        for (int codePoint : lineSeparatorsAndBidirectionalControls()) {
            path.appendCodePoint(codePoint);
        }
        path.append("é-e\u0301-");
        path.appendCodePoint(0x1f600);
        path.append(".txt");

        EvaluatedFinding finding =
                CanonicalReportV1JsonRendererTest.createDisplayPathFinding(
                        temporaryDirectory,
                        path.toString(),
                        EvaluatedFinding.WaiverState.UNWAIVED);
        String rendered = new String(
                CanonicalReportV1TextRenderer.render(
                        CanonicalReportV1.create(List.of(finding))),
                StandardCharsets.UTF_8);

        assertTrue(rendered.contains(
                " path="
                        + CanonicalTextV1StringEncoder.encodeQuoted(
                                finding.repositoryRelativePath())
                        + " line="));
    }

    @Test
    void rejectsNullAndMalformedUnicodeWithFixedSafeFailures() {
        NullPointerException nullFailure = assertThrows(
                NullPointerException.class,
                () -> CanonicalTextV1StringEncoder.encodeQuoted(null));
        assertFailure(nullFailure, "value is required");

        String marker = "controlled-value-marker";
        for (String malformed : List.of(
                marker + (char) 0xd800,
                marker + (char) 0xdc00,
                marker + (char) 0xd800 + "x" + (char) 0xdc00)) {
            IllegalArgumentException failure = assertThrows(
                    IllegalArgumentException.class,
                    () -> CanonicalTextV1StringEncoder.encodeQuoted(malformed));
            assertFailure(failure, "value contains invalid Unicode");
            assertFalse(failure.toString().contains(marker));
        }
    }

    private static String quoted(String body) {
        return "\"" + body + "\"";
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

    private static int[] lineSeparatorsAndBidirectionalControls() {
        return new int[] {
            0x2028,
            0x2029,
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

    private static void assertFailure(RuntimeException failure, String message) {
        assertEquals(message, failure.getMessage());
        assertEquals(null, failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }
}
