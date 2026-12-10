package dev.fixtureguard.cli;

import dev.fixtureguard.core.selection.FixtureSelectionError;
import java.util.Optional;

public final class DiagnosticPathV1Test {
    public void testEscapesQuotationReverseSolidusAndKeepsSolidusDirect() {
        assertEncodedPath(
                "dir/quo\"te/rev\\erse/end",
                "dir/quo\\\"te/rev\\\\erse/end");
    }

    public void testEscapesEveryShortControl() {
        assertEncodedPath(
                "dir/a\b\t\n\f\rb",
                "dir/a\\b\\t\\n\\f\\rb");
    }

    public void testEscapesOtherC0AndC1ControlsWithLowercaseHexadecimal() {
        assertEncodedPath(
                "dir/\u0000\u0001\u001f\u007f\u0080\u009f/end",
                "dir/\\u0000\\u0001\\u001f\\u007f\\u0080\\u009f/end");
    }

    public void testEscapesLineAndParagraphSeparators() {
        assertEncodedPath(
                "dir/\u2028\u2029/end",
                "dir/\\u2028\\u2029/end");
    }

    public void testEscapesAllTwelveBidirectionalFormattingControls() {
        assertEncodedPath(
                "dir/\u061c\u200e\u200f\u202a\u202b\u202c"
                        + "\u202d\u202e\u2066\u2067\u2068\u2069/end",
                "dir/\\u061c\\u200e\\u200f\\u202a\\u202b\\u202c"
                        + "\\u202d\\u202e\\u2066\\u2067\\u2068\\u2069/end");
    }

    public void testEmitsRepresentativeUnicodeAndSupplementaryScalarsDirectly() {
        assertEncodedPath("café/東京/😀.json", "café/東京/😀.json");
    }

    public void testDoesNotNormalizeUnicode() {
        String decomposed = "dir/e\u0301/é.json";
        assertEncodedPath(decomposed, decomposed);
    }

    public void testAcceptsOnlyNonemptySlashSeparatedRelativeCoordinates() {
        assertOmitted("");
        assertOmitted("/");
        assertOmitted("/entry");
        assertOmitted("entry/");
        assertOmitted("dir//entry");
        assertOmitted(".");
        assertOmitted("..");
        assertOmitted("./entry");
        assertOmitted("../entry");
        assertOmitted("dir/./entry");
        assertOmitted("dir/../entry");
        assertOmitted("dir/.");
        assertOmitted("dir/..");
    }

    public void testDoesNotRepairInvalidCoordinates() {
        assertOmitted("dir//entry");
        assertOmitted("dir/./entry");
        assertOmitted("dir/../entry");
    }

    public void testRejectsEveryMalformedSurrogateShape() {
        assertOmitted("dir/\ud800/end");
        assertOmitted("dir/\udbff/end");
        assertOmitted("dir/\udc00/end");
        assertOmitted("dir/\udfff/end");
        assertOmitted("dir/\ud800\ud800/end");
        assertOmitted("dir/\udc00\udc00/end");
        assertOmitted("dir/\udc00\ud800/end");
        assertOmitted("dir/\ud800");
    }

    public void testMissingTrustedCoordinateIsOmitted() {
        DiagnosticV1 diagnostic = DiagnosticV1Mapper.map(
                FixtureSelectionError.MISSING_CONTROL_INPUT, Optional.empty());
        CliTestSupport.assertTrue(
                diagnostic.path().isEmpty(), "missing safe coordinate must be omitted");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=unavailable-input\n",
                DiagnosticV1Renderer.render(diagnostic),
                "missing path must use category-only form");
    }

    private static void assertEncodedPath(String input, String expectedEncoded) {
        DiagnosticV1 diagnostic = DiagnosticV1Mapper.map(
                FixtureSelectionError.MISSING_CONTROL_INPUT, Optional.of(input));
        CliTestSupport.assertEquals(
                Optional.of(input),
                diagnostic.path(),
                "valid coordinate must be preserved exactly");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=unavailable-input"
                        + " path=\"" + expectedEncoded + "\"\n",
                DiagnosticV1Renderer.render(diagnostic),
                "encoded path bytes differ");
    }

    private static void assertOmitted(String invalidCoordinate) {
        DiagnosticV1 diagnostic = DiagnosticV1Mapper.map(
                FixtureSelectionError.MISSING_CONTROL_INPUT,
                Optional.of(invalidCoordinate));
        CliTestSupport.assertTrue(
                diagnostic.path().isEmpty(), "invalid coordinate must be omitted");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=unavailable-input\n",
                DiagnosticV1Renderer.render(diagnostic),
                "invalid coordinate must not be repaired or rendered");
    }
}
