package dev.fixtureguard.cli;

import dev.fixtureguard.core.selection.FixtureSelectionError;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public final class DiagnosticV1RendererTest {
    public void testCategoryInventoryIsExactlyTheNineAdoptedTokens() {
        DiagnosticCategoryV1[] categories = DiagnosticCategoryV1.values();
        String[] tokens = {
            "malformed-usage",
            "invalid-configuration",
            "invalid-waiver",
            "unavailable-input",
            "invalid-input",
            "unsupported-input",
            "incomplete-input",
            "no-supported-input",
            "tool-failure"
        };

        CliTestSupport.assertEquals(9, categories.length, "category cardinality changed");
        Set<String> distinct = new HashSet<>();
        for (int index = 0; index < categories.length; index++) {
            CliTestSupport.assertEquals(
                    tokens[index], categories[index].token(), "category token changed");
            CliTestSupport.assertTrue(
                    distinct.add(categories[index].token()), "category token must be unique");
        }
    }

    public void testRendersEveryCategoryOnlyFormExactly() {
        for (DiagnosticCategoryV1 category : DiagnosticCategoryV1.values()) {
            CliTestSupport.assertBytes(
                    "fixtureguard.diagnostic.v1 category=" + category.token() + "\n",
                    DiagnosticV1Renderer.render(DiagnosticV1.categoryOnly(category)),
                    "category-only diagnostic bytes differ");
        }
    }

    public void testFactoriesAreExactCategoryOnlyValues() {
        assertCategoryOnly(
                DiagnosticV1.malformedUsage(), DiagnosticCategoryV1.MALFORMED_USAGE);
        assertCategoryOnly(
                DiagnosticV1.missingOrInvalidArtifactVersion(),
                DiagnosticCategoryV1.TOOL_FAILURE);
        assertCategoryOnly(
                DiagnosticV1.stdoutTransportFailure(), DiagnosticCategoryV1.TOOL_FAILURE);
        assertCategoryOnly(
                DiagnosticV1.diagnosticTransportFailure(), DiagnosticCategoryV1.TOOL_FAILURE);
        assertCategoryOnly(
                DiagnosticV1.unexpectedToolFailure(), DiagnosticCategoryV1.TOOL_FAILURE);
    }

    public void testRendersExactCategoryPlusPathForm() {
        DiagnosticV1 diagnostic = eligiblePath("fixtures/example.json");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=invalid-input"
                        + " path=\"fixtures/example.json\"\n",
                DiagnosticV1Renderer.render(diagnostic),
                "path diagnostic bytes differ");
    }

    public void testReturnsFreshIndependentByteArrays() {
        DiagnosticV1 diagnostic = eligiblePath("fixtures/example.json");
        byte[] first = DiagnosticV1Renderer.render(diagnostic);
        byte[] second = DiagnosticV1Renderer.render(diagnostic);

        CliTestSupport.assertNotSame(first, second, "diagnostic render must return a fresh array");
        CliTestSupport.assertArrayEquals(first, second, "fresh diagnostic bytes must be identical");
        first[0] = 0;
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=invalid-input"
                        + " path=\"fixtures/example.json\"\n",
                DiagnosticV1Renderer.render(diagnostic),
                "mutating prior result must not affect later render");
    }

    public void testOutputIsUtf8WithoutBomAndHasOneFinalLf() {
        byte[] bytes = DiagnosticV1Renderer.render(eligiblePath("café/東京/😀.json"));
        String expected =
                "fixtureguard.diagnostic.v1 category=invalid-input"
                        + " path=\"café/東京/😀.json\"\n";
        CliTestSupport.assertArrayEquals(
                expected.getBytes(StandardCharsets.UTF_8), bytes, "diagnostic must be exact UTF-8");
        CliTestSupport.assertFalse(
                bytes.length >= 3
                        && (bytes[0] & 0xff) == 0xef
                        && (bytes[1] & 0xff) == 0xbb
                        && (bytes[2] & 0xff) == 0xbf,
                "diagnostic must have no UTF-8 BOM");
        CliTestSupport.assertEquals(
                (byte) '\n', bytes[bytes.length - 1], "diagnostic must end with LF");
        for (int index = 0; index < bytes.length - 1; index++) {
            CliTestSupport.assertFalse(
                    bytes[index] == '\n' || bytes[index] == '\r',
                    "diagnostic must contain no interior newline or CR byte");
        }
    }

    public void testRejectsNullDomainWithoutRenderingArbitraryContent() {
        NullPointerException failure = CliTestSupport.assertThrows(
                NullPointerException.class,
                () -> DiagnosticV1Renderer.render(null),
                "null diagnostic must fail");
        CliTestSupport.assertEquals(
                "diagnostic is required", failure.getMessage(), "null failure must be fixed safe");
        CliTestSupport.assertEquals(null, failure.getCause(), "null failure must have no cause");
    }

    private static DiagnosticV1 eligiblePath(String path) {
        DiagnosticV1 diagnostic = DiagnosticV1Mapper.map(
                FixtureSelectionError.INVALID_UTF8, Optional.of(path));
        CliTestSupport.assertTrue(diagnostic.path().isPresent(), "test path must be eligible");
        return diagnostic;
    }

    private static void assertCategoryOnly(
            DiagnosticV1 diagnostic, DiagnosticCategoryV1 expectedCategory) {
        CliTestSupport.assertSame(
                expectedCategory, diagnostic.category(), "factory category differs");
        CliTestSupport.assertTrue(diagnostic.path().isEmpty(), "factory must omit path");
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=" + expectedCategory.token() + "\n",
                DiagnosticV1Renderer.render(diagnostic),
                "factory diagnostic bytes differ");
    }
}
