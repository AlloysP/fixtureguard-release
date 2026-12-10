package dev.fixtureguard.core.finding;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SafeFindingFactoryTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void mapsContentStartToOneBasedOrigin() throws Exception {
        SafeFinding finding = create("fixtures/start.txt", "x", "email", 0);

        assertEquals(1, finding.line());
        assertEquals(1, finding.column());
    }

    @Test
    void mapsMixedLineBreaks() throws Exception {
        LoadedFixture fixture = load("fixtures/lines.txt", "a\nb\r\nc\rd");

        assertCoordinates(fixture, 2, 2, 1);
        assertCoordinates(fixture, 5, 3, 1);
        assertCoordinates(fixture, 7, 4, 1);
    }

    @Test
    void countsCrLfAsOneBreak() throws Exception {
        SafeFinding finding = create("fixtures/crlf.txt", "a\r\nb", "email", 3);

        assertEquals(2, finding.line());
        assertEquals(1, finding.column());
    }

    @Test
    void countsSupplementaryCodePointAsOneColumn() throws Exception {
        SafeFinding finding = create("fixtures/unicode.txt", "a\uD83D\uDE00b", "email", 3);

        assertEquals(1, finding.line());
        assertEquals(3, finding.column());
    }

    @Test
    void supplementaryCodePointOnEarlierLineDoesNotAffectLaterColumn() throws Exception {
        SafeFinding finding =
                create("fixtures/unicode-lines.txt", "\uD83D\uDE00\r\nabx", "email", 6);

        assertEquals(2, finding.line());
        assertEquals(3, finding.column());
    }

    @Test
    void mapsAllDetectorMessagesAndSoleSeverity() throws Exception {
        Map<String, String> messages = Map.of(
                "email", "Potential email candidate",
                "payment_card", "Potential payment-card candidate",
                "iban", "Potential IBAN candidate",
                "public_ipv4", "Potential public-IPv4 candidate",
                "fr_phone", "Potential French-phone candidate");
        LoadedFixture fixture = load("fixtures/messages.txt", "x");

        for (Map.Entry<String, String> entry : messages.entrySet()) {
            SafeFinding finding = SafeFindingFactory.create(fixture, entry.getKey(), 0);
            assertEquals("error", finding.severity());
            assertEquals(entry.getValue(), finding.message());
        }
    }

    @Test
    void rejectsNullAndUnsupportedDetectorIdsWithFixedDiagnostics() throws Exception {
        LoadedFixture fixture = load("fixtures/detectors.txt", "x");

        NullPointerException missing = assertThrows(
                NullPointerException.class, () -> SafeFindingFactory.create(fixture, null, 0));
        IllegalArgumentException unsupported = assertThrows(
                IllegalArgumentException.class,
                () -> SafeFindingFactory.create(fixture, "unknown", 0));

        assertEquals("detector ID is required", missing.getMessage());
        assertEquals("unsupported detector ID", unsupported.getMessage());
    }

    @Test
    void rejectsInvalidAndSurrogateSplittingOffsets() throws Exception {
        LoadedFixture fixture = load("fixtures/offsets.txt", "a\uD83D\uDE00b");

        assertInvalidOffset(fixture, -1);
        assertInvalidOffset(fixture, fixture.content().length());
        assertInvalidOffset(fixture, fixture.content().length() + 1);
        assertInvalidOffset(fixture, 2);
    }

    @Test
    void matchesIndependentFingerprintVectors() throws Exception {
        SafeFinding first = create("fixtures/example.json", "x", "email", 0);
        SafeFinding second = create("a/b.txt", "a\nbcx", "public_ipv4", 4);
        SafeFinding third = create(
                "fixtures/échantillon.txt",
                "\n".repeat(16) + "abcdefghx",
                "fr_phone",
                24);

        assertEquals(
                "fgfp1:b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea",
                first.fingerprint());
        assertEquals(
                "fgfp1:607a67f63bf7dbb428b4cd54c00f78c127bdae09afc6a6ab084806dd677b4403",
                second.fingerprint());
        assertEquals(
                "fgfp1:6379bfa958de63f70315f3c5f1dc0c64d1c839e0e0a70d390b5b42654be83aed",
                third.fingerprint());
    }

    @Test
    void repeatedConstructionIsValueEqualAndDeterministic() throws Exception {
        LoadedFixture fixture = load("fixtures/repeated.txt", "a\nbcx");

        SafeFinding first = SafeFindingFactory.create(fixture, "email", 4);
        SafeFinding second = SafeFindingFactory.create(fixture, "email", 4);

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
        assertEquals(first.fingerprint(), second.fingerprint());
    }

    @Test
    void eachApprovedIdentityInputChangesFingerprint() throws Exception {
        SafeFinding base = create("fixtures/base.txt", "a\nbcx", "email", 4);
        SafeFinding detector =
                create("fixtures/base.txt", "a\nbcx", "payment_card", 4);
        SafeFinding path = create("fixtures/other.txt", "a\nbcx", "email", 4);
        SafeFinding line = create("fixtures/base.txt", "a\nz\nbcx", "email", 6);
        SafeFinding column = create("fixtures/base.txt", "a\nbxc", "email", 3);

        assertNotEquals(base.fingerprint(), detector.fingerprint());
        assertNotEquals(base.fingerprint(), path.fingerprint());
        assertNotEquals(base.fingerprint(), line.fingerprint());
        assertNotEquals(base.fingerprint(), column.fingerprint());
    }

    @Test
    void sameLocationContentReplacementPreservesFingerprint() throws Exception {
        SafeFinding first = create("fixtures/value.txt", "a\nbcx", "email", 4);
        SafeFinding second = create("fixtures/value.txt", "z\nuvy", "email", 4);

        assertEquals(first.line(), second.line());
        assertEquals(first.column(), second.column());
        assertEquals(first.fingerprint(), second.fingerprint());
    }

    @Test
    void exposesOnlyImmutableSafeValuesThroughAccessorsAndObjectMethods() throws Exception {
        SafeFinding finding = create("fixtures/item.txt", "x", "email", 0);
        SafeFinding copy = create("fixtures/item.txt", "x", "email", 0);

        assertEquals("email", finding.detectorId());
        assertEquals("error", finding.severity());
        assertEquals("fixtures/item.txt", finding.repositoryRelativePath());
        assertEquals(1, finding.line());
        assertEquals(1, finding.column());
        assertEquals("Potential email candidate", finding.message());
        assertEquals(copy, finding);
        assertEquals(copy.hashCode(), finding.hashCode());
        assertTrue(finding.toString().contains("detectorId=email"));
        assertTrue(finding.toString().contains("severity=error"));
        assertTrue(finding.toString().contains("repositoryRelativePath=fixtures/item.txt"));
        assertTrue(finding.toString().contains("line=1"));
        assertTrue(finding.toString().contains("column=1"));
        assertTrue(finding.toString().contains("fingerprint=" + finding.fingerprint()));
        assertTrue(finding.toString().contains("message=Potential email candidate"));
    }

    @Test
    void sortsByTheFiveCanonicalKeys() {
        SafeFinding pathAFirstFingerprint = finding("a.txt", 1, 1, "email", "fgfp1:a");
        SafeFinding pathASecondFingerprint = finding("a.txt", 1, 1, "email", "fgfp1:b");
        SafeFinding detector = finding("a.txt", 1, 1, "payment_card", "fgfp1:a");
        SafeFinding column = finding("a.txt", 1, 2, "email", "fgfp1:a");
        SafeFinding line = finding("a.txt", 2, 1, "email", "fgfp1:a");
        SafeFinding pathB = finding("b.txt", 1, 1, "email", "fgfp1:a");
        List<SafeFinding> findings = new ArrayList<>(List.of(
                pathB,
                column,
                detector,
                pathASecondFingerprint,
                line,
                pathAFirstFingerprint));

        findings.sort(null);

        assertEquals(
                List.of(
                        pathAFirstFingerprint,
                        pathASecondFingerprint,
                        detector,
                        column,
                        line,
                        pathB),
                findings);
    }

    @Test
    void severityAndMessageDoNotAffectOrdering() {
        SafeFinding first = new SafeFinding(
                "email", "error", "a.txt", 1, 1, "fgfp1:a", "first");
        SafeFinding second = new SafeFinding(
                "email", "different", "a.txt", 1, 1, "fgfp1:a", "second");

        assertEquals(0, first.compareTo(second));
        assertNotEquals(first, second);
    }

    private SafeFinding create(String relativePath, String content, String detectorId, int offset)
            throws Exception {
        return SafeFindingFactory.create(load(relativePath, content), detectorId, offset);
    }

    private LoadedFixture load(String relativePath, String content) throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        Path fixture = root.resolve(relativePath);
        Files.createDirectories(fixture.getParent());
        Files.writeString(fixture, content, UTF_8);
        return FixtureSelector.selectAndLoad(root, List.of(Path.of(relativePath))).getFirst();
    }

    private static void assertCoordinates(LoadedFixture fixture, int offset, int line, int column) {
        SafeFinding finding = SafeFindingFactory.create(fixture, "email", offset);
        assertEquals(line, finding.line());
        assertEquals(column, finding.column());
    }

    private static void assertInvalidOffset(LoadedFixture fixture, int offset) {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> SafeFindingFactory.create(fixture, "email", offset));
        assertEquals("invalid candidate start", exception.getMessage());
    }

    private static SafeFinding finding(
            String path, int line, int column, String detectorId, String fingerprint) {
        return new SafeFinding(
                detectorId, "error", path, line, column, fingerprint, "category");
    }
}
