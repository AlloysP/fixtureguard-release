package dev.fixtureguard.core.report;

import static dev.fixtureguard.core.selection.FixtureSelectionError.DIRECT_CONTROL_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONFIGURATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_LOCATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_YAML;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_WAIVER;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_CONTROL_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ZERO_SELECTED_FILES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationResolvedTextReportOrchestratorTest {
    private static final int OVERSIZED_CONTROL_BYTES = 1_048_577;
    private static final long OVERSIZED_FIXTURE_LAST_BYTE = 8_388_608L;
    private static final String UNMATCHED_FINGERPRINT = "fgfp1:" + "0".repeat(64);
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void equalsManualTwoStageCompositionForRepresentativeResolvedInput()
            throws Exception {
        Path root = repository();
        write(
                root,
                "fixtures/a-first.txt",
                "safe@fixture.dev\n11.22.33.44");
        write(root, "fixtures/z-last.txt", "0124567891");
        Path configuration = writeConfiguration(
                root,
                List.of("fixtures/z-last.txt", "fixtures/a-first.txt"),
                List.of("fr_phone", "email", "public_ipv4"),
                null);
        CanonicalReportV1 source =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        assertEquals(3, source.findings().size());
        writeWaivers(
                root,
                List.of(
                        waiver(source.findings().get(0).fingerprint(), "2026-04-30"),
                        waiver(source.findings().get(1).fingerprint(), "2026-04-29"),
                        waiver(UNMATCHED_FINGERPRINT, "2026-05-01")));
        configuration = writeConfiguration(
                root,
                List.of("fixtures/z-last.txt", "fixtures/a-first.txt"),
                List.of("fr_phone", "email", "public_ipv4"),
                "policy/waivers.yml");

        byte[] expected =
                CanonicalReportV1TextRenderer.render(
                        ConfigurationResolvedReportOrchestrator.createReport(
                                configuration, REFERENCE_DATE));
        byte[] actual =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);

        assertArrayEquals(expected, actual);
        String rendered = new String(actual, UTF_8);
        assertTrue(rendered.indexOf("path=\"fixtures/a-first.txt\"")
                < rendered.indexOf("path=\"fixtures/z-last.txt\""));
        assertEquals(1, occurrences(rendered, "waiverState=\"active\""));
        assertEquals(1, occurrences(rendered, "waiverState=\"expired\""));
        assertEquals(1, occurrences(rendered, "waiverState=\"unwaived\""));
    }

    @Test
    void rendersExactD019EmptyAndMixedVectors() throws Exception {
        Path emptyRoot = repository();
        write(emptyRoot, "fixtures/none.txt", "placeholder only");
        Path emptyConfiguration = writeConfiguration(
                emptyRoot, List.of("fixtures/none.txt"), List.of("email"), null);

        assertArrayEquals(
                "fixtureguard.text.v1 outcome=clean\n".getBytes(UTF_8),
                ConfigurationResolvedTextReportOrchestrator.render(
                        emptyConfiguration, REFERENCE_DATE));

        Path root = repository();
        write(root, "a/b.txt", "\n  11.22.33.44");
        write(root, "fixtures/example.json", "alpha@fixture.dev");
        write(
                root,
                "fixtures/échantillon.txt",
                "\n".repeat(16) + " ".repeat(8) + "0124567891");
        writeWaivers(
                root,
                List.of(
                        waiver(
                                "fgfp1:"
                                        + "607a67f63bf7dbb428b4cd54c00f78c1"
                                        + "27bdae09afc6a6ab084806dd677b4403",
                                "2026-04-30"),
                        waiver(
                                "fgfp1:"
                                        + "6379bfa958de63f70315f3c5f1dc0c64"
                                        + "d1c839e0e0a70d390b5b42654be83aed",
                                "2026-04-29")));
        Path configuration = writeConfiguration(
                root,
                List.of(
                        "fixtures/échantillon.txt",
                        "fixtures/example.json",
                        "a/b.txt"),
                List.of("email", "fr_phone", "public_ipv4"),
                "policy/waivers.yml");
        String expected =
                "fixtureguard.text.v1 outcome=failing\n"
                        + "finding detectorId=\"public_ipv4\" severity=\"error\""
                        + " path=\"a/b.txt\" line=2 column=3 fingerprint=\"fgfp1:"
                        + "607a67f63bf7dbb428b4cd54c00f78c127bdae09afc6a6ab084806dd677b4403\""
                        + " waiverState=\"active\""
                        + " message=\"Potential public-IPv4 candidate\"\n"
                        + "finding detectorId=\"email\" severity=\"error\""
                        + " path=\"fixtures/example.json\" line=1 column=1"
                        + " fingerprint=\"fgfp1:"
                        + "b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea\""
                        + " waiverState=\"unwaived\""
                        + " message=\"Potential email candidate\"\n"
                        + "finding detectorId=\"fr_phone\" severity=\"error\""
                        + " path=\"fixtures/échantillon.txt\" line=17 column=9"
                        + " fingerprint=\"fgfp1:"
                        + "6379bfa958de63f70315f3c5f1dc0c64d1c839e0e0a70d390b5b42654be83aed\""
                        + " waiverState=\"expired\""
                        + " message=\"Potential French-phone candidate\"\n";

        byte[] actual =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);

        assertArrayEquals(expected.getBytes(UTF_8), actual);
        assertEquals('f', actual[0]);
        assertEquals('"', actual[actual.length - 2]);
        assertEquals('\n', actual[actual.length - 1]);
        assertEquals(4, countByte(actual, (byte) '\n'));
        assertEquals(0, countByte(actual, (byte) '\r'));
        assertEquals(0, countByte(actual, (byte) '\t'));
        String rendered = new String(actual, UTF_8);
        assertTrue(rendered.contains("fixtures/échantillon.txt"));
        assertFalse(rendered.contains("\\u00e9"));
        assertFalse(rendered.contains("schema="));
        assertFalse(rendered.contains("count="));
        assertFalse(rendered.contains("exit="));
    }

    @Test
    void appliesDefaultsAndExplicitReplacementIncludingOptIns() throws Exception {
        Path root = repository();
        write(
                root,
                "fixtures/all.txt",
                String.join(
                        "\n",
                        "safe@fixture.dev",
                        "8852963074185290",
                        "ZZ89A1B2C3D4E5F6G7H8",
                        "11.22.33.44",
                        "0124567891"));
        Path configuration =
                writeConfiguration(root, List.of("fixtures/all.txt"), null, null);

        String defaults = new String(
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE),
                UTF_8);

        assertEquals(1, occurrences(defaults, "detectorId=\"email\""));
        assertEquals(1, occurrences(defaults, "detectorId=\"payment_card\""));
        assertEquals(1, occurrences(defaults, "detectorId=\"iban\""));
        assertFalse(defaults.contains("detectorId=\"public_ipv4\""));
        assertFalse(defaults.contains("detectorId=\"fr_phone\""));

        configuration = writeConfiguration(
                root,
                List.of("fixtures/all.txt"),
                List.of("fr_phone", "public_ipv4"),
                null);
        String replacement = new String(
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE),
                UTF_8);

        assertEquals(1, occurrences(replacement, "detectorId=\"public_ipv4\""));
        assertEquals(1, occurrences(replacement, "detectorId=\"fr_phone\""));
        assertFalse(replacement.contains("detectorId=\"email\""));
        assertFalse(replacement.contains("detectorId=\"payment_card\""));
        assertFalse(replacement.contains("detectorId=\"iban\""));
    }

    @Test
    void preservesMultipleFixturesOverlapsCanonicalOrderAndMultiplicity()
            throws Exception {
        Path root = repository();
        write(
                root,
                "fixtures/a-first.txt",
                "safe@fixture.dev\nsafe@fixture.dev");
        write(root, "fixtures/z-last.txt", "11.22.33.44");
        Path overlappingConfiguration = writeConfiguration(
                root,
                List.of(
                        "fixtures",
                        "fixtures/z-last.txt",
                        "fixtures/a-first.txt",
                        "fixtures"),
                List.of("public_ipv4", "email"),
                null);
        byte[] overlapping =
                ConfigurationResolvedTextReportOrchestrator.render(
                        overlappingConfiguration, REFERENCE_DATE);

        Path explicitConfiguration = writeConfiguration(
                root,
                List.of("fixtures/z-last.txt", "fixtures/a-first.txt"),
                List.of("email", "public_ipv4"),
                null);
        byte[] explicit =
                ConfigurationResolvedTextReportOrchestrator.render(
                        explicitConfiguration, REFERENCE_DATE);

        assertArrayEquals(explicit, overlapping);
        String rendered = new String(overlapping, UTF_8);
        assertEquals(3, occurrences(rendered, "finding detectorId="));
        assertEquals(2, occurrences(rendered, "detectorId=\"email\""));
        assertEquals(1, occurrences(rendered, "detectorId=\"public_ipv4\""));
        assertTrue(rendered.indexOf("path=\"fixtures/a-first.txt\"")
                < rendered.indexOf("path=\"fixtures/z-last.txt\""));
    }

    @Test
    void rendersEveryWaiverStateAndKeepsUnmatchedWaiversInert()
            throws Exception {
        Path root = repository();
        write(
                root,
                "fixtures/findings.txt",
                "alpha@fixture.dev\nbravo@fixture.dev\ncharlie@fixture.dev");
        Path configuration = writeConfiguration(
                root, List.of("fixtures/findings.txt"), List.of("email"), null);
        CanonicalReportV1 unwaivedReport =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        assertEquals(3, unwaivedReport.findings().size());

        byte[] unwaived =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);
        writeWaivers(
                root,
                unwaivedReport.findings().stream()
                        .map(finding -> waiver(finding.fingerprint(), "2026-04-30"))
                        .toList());
        configuration = writeConfiguration(
                root,
                List.of("fixtures/findings.txt"),
                List.of("email"),
                "policy/waivers.yml");
        byte[] active =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);

        writeWaivers(
                root,
                unwaivedReport.findings().stream()
                        .map(finding -> waiver(finding.fingerprint(), "2026-04-29"))
                        .toList());
        byte[] expired =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);

        writeWaivers(
                root,
                List.of(
                        waiver(
                                unwaivedReport.findings().get(0).fingerprint(),
                                "2026-04-30"),
                        waiver(
                                unwaivedReport.findings().get(1).fingerprint(),
                                "2026-04-29"),
                        waiver(UNMATCHED_FINGERPRINT, "2026-05-01")));
        byte[] mixed =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);

        writeWaivers(
                root, List.of(waiver(UNMATCHED_FINGERPRINT, "2026-04-30")));
        byte[] unmatched =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);

        assertEquals(
                3,
                occurrences(
                        new String(unwaived, UTF_8),
                        "waiverState=\"unwaived\""));
        assertEquals(
                3,
                occurrences(
                        new String(active, UTF_8),
                        "waiverState=\"active\""));
        assertEquals(
                3,
                occurrences(
                        new String(expired, UTF_8),
                        "waiverState=\"expired\""));
        assertEquals(
                1,
                occurrences(
                        new String(mixed, UTF_8),
                        "waiverState=\"active\""));
        assertEquals(
                1,
                occurrences(
                        new String(mixed, UTF_8),
                        "waiverState=\"expired\""));
        assertEquals(
                1,
                occurrences(
                        new String(mixed, UTF_8),
                        "waiverState=\"unwaived\""));
        assertTrue(new String(unwaived, UTF_8)
                .startsWith("fixtureguard.text.v1 outcome=failing\n"));
        assertTrue(new String(active, UTF_8)
                .startsWith("fixtureguard.text.v1 outcome=clean\n"));
        assertTrue(new String(expired, UTF_8)
                .startsWith("fixtureguard.text.v1 outcome=failing\n"));
        assertArrayEquals(unwaived, unmatched);
    }

    @Test
    void preservesD019EscapingUnicodeAndFreshArrayContract()
            throws Exception {
        Path root = repository();
        String displayPath =
                "fixtures/quote\"-nfc-é-nfd-e\u0301-supp-\uD83D\uDE00.txt";
        String controlledPath =
                "fixtures/controls-" + listedBidirectionalControls() + ".txt";
        write(root, displayPath, "alpha@fixture.dev");
        write(root, controlledPath, "bravo@fixture.dev");
        Path configuration = writeConfiguration(
                root, List.of("fixtures"), List.of("email"), null);
        byte[] expected =
                CanonicalReportV1TextRenderer.render(
                        ConfigurationResolvedReportOrchestrator.createReport(
                                configuration, REFERENCE_DATE));

        byte[] first =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);
        byte[] second =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);

        assertArrayEquals(expected, first);
        assertArrayEquals(first, second);
        assertNotSame(first, second);
        String rendered = new String(first, UTF_8);
        assertTrue(rendered.contains(
                "path=\"fixtures/quote\\\"-nfc-é-nfd-e\u0301-supp-\uD83D\uDE00.txt\""));
        assertFalse(rendered.contains("fixtures\\/"));
        assertFalse(rendered.contains("\\u00e9"));
        assertFalse(rendered.contains("\\ud83d"));
        for (int codePoint :
                new int[] {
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
                }) {
            assertTrue(rendered.contains(unicodeEscape(codePoint)));
            assertFalse(contains(first, scalarBytes(codePoint)));
        }

        byte[] baseline = second.clone();
        first[0] = '!';
        second[second.length - 1] = '!';
        byte[] third =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);
        assertArrayEquals(baseline, third);
        assertNotSame(first, third);
        assertNotSame(second, third);
    }

    @Test
    void propagatesControlConfigurationAndWaiverFailuresWithoutBytes()
            throws Exception {
        assertSelectionFailureEquivalent(
                INVALID_CONTROL_LOCATION, null, null, REFERENCE_DATE);

        Path missingRoot = repository();
        assertSelectionFailureEquivalent(
                MISSING_CONTROL_INPUT,
                "missing.yml",
                missingRoot.resolve("missing.yml"),
                REFERENCE_DATE);

        Path malformedRoot = repository();
        Path malformed = write(malformedRoot, "fixtureguard.yml", "schema: [");
        assertSelectionFailureEquivalent(
                INVALID_CONTROL_YAML, null, malformed, REFERENCE_DATE);

        Path invalidRoot = repository();
        write(invalidRoot, "fixture.txt", "placeholder only");
        Path invalid = write(
                invalidRoot,
                "fixtureguard.yml",
                """
                schema: fixtureguard.config.v1
                paths: ["fixture.txt"]
                detectors: ["unsupported"]
                """);
        assertSelectionFailureEquivalent(
                INVALID_CONFIGURATION, null, invalid, REFERENCE_DATE);

        Path oversizedRoot = repository();
        Path oversized = oversizedRoot.resolve("fixtureguard.yml");
        Files.write(oversized, new byte[OVERSIZED_CONTROL_BYTES]);
        assertSelectionFailureEquivalent(
                UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                "fixtureguard.yml",
                oversized,
                REFERENCE_DATE);

        Path symlinkRoot = repository();
        write(symlinkRoot, "fixture.txt", "placeholder only");
        write(
                symlinkRoot,
                "real.yml",
                """
                schema: fixtureguard.config.v1
                paths: ["fixture.txt"]
                """);
        Path symlink = symlinkRoot.resolve("alias.yml");
        createSymlink(symlink, Path.of("real.yml"));
        assertSelectionFailureEquivalent(
                UNSUPPORTED_CONTROL_SYMLINK,
                "alias.yml",
                symlink,
                REFERENCE_DATE);

        Path directRoot = repository();
        Path direct = writeConfiguration(
                directRoot, List.of("fixtureguard.yml"), List.of("email"), null);
        assertSelectionFailureEquivalent(
                DIRECT_CONTROL_NOMINATION,
                "fixtureguard.yml",
                direct,
                REFERENCE_DATE);

        Path zeroRoot = repository();
        Path zero = writeConfiguration(
                zeroRoot, List.of("."), List.of("email"), null);
        assertSelectionFailureEquivalent(
                ZERO_SELECTED_FILES, null, zero, REFERENCE_DATE);

        Path waiverRoot = repository();
        write(waiverRoot, "fixtures/item.txt", "safe@fixture.dev");
        Path waiverConfiguration = writeConfiguration(
                waiverRoot,
                List.of("fixtures/item.txt"),
                List.of("email"),
                "policy/waivers.yml");
        write(waiverRoot, "policy/waivers.yml", "schema: [");
        assertSelectionFailureEquivalent(
                INVALID_CONTROL_YAML, null, waiverConfiguration, REFERENCE_DATE);

        writeWaivers(
                waiverRoot,
                List.of(
                        waiver(UNMATCHED_FINGERPRINT, "2026-04-30"),
                        waiver(UNMATCHED_FINGERPRINT, "2027-04-30")));
        assertSelectionFailureEquivalent(
                INVALID_WAIVER, null, waiverConfiguration, REFERENCE_DATE);
    }

    @Test
    void propagatesNominationSelectionLoadingAndEncodingFailuresWithoutBytes()
            throws Exception {
        Path missingRoot = repository();
        Path missing = writeConfiguration(
                missingRoot, List.of("missing.txt"), List.of("email"), null);
        assertSelectionFailureEquivalent(
                MISSING_NOMINATION, "missing.txt", missing, REFERENCE_DATE);

        Path encodingRoot = repository();
        Path encoding = writeConfiguration(
                encodingRoot, List.of("invalid.txt"), List.of("email"), null);
        Files.write(
                encodingRoot.resolve("invalid.txt"),
                new byte[] {(byte) 0xc3, (byte) 0x28});
        assertSelectionFailureEquivalent(
                INVALID_UTF8, "invalid.txt", encoding, REFERENCE_DATE);

        Path oversizedRoot = repository();
        Path oversized = writeConfiguration(
                oversizedRoot, List.of("oversized.txt"), List.of("email"), null);
        writeOversizedFixture(oversizedRoot.resolve("oversized.txt"));
        assertSelectionFailureEquivalent(
                UNSUPPORTED_OVERSIZED_INPUT,
                "oversized.txt",
                oversized,
                REFERENCE_DATE);

        Path symlinkRoot = repository();
        write(symlinkRoot, "target.txt", "placeholder only");
        createSymlink(symlinkRoot.resolve("linked.txt"), Path.of("target.txt"));
        Path symlinked = writeConfiguration(
                symlinkRoot, List.of("linked.txt"), List.of("email"), null);
        assertSelectionFailureEquivalent(
                UNSUPPORTED_SYMLINK, "linked.txt", symlinked, REFERENCE_DATE);
    }

    @Test
    void nullReferenceDateFailsAfterFindingAndZeroFindingRuns()
            throws Exception {
        Path findingRoot = repository();
        write(findingRoot, "fixtures/item.txt", "safe@fixture.dev");
        Path findingConfiguration = writeConfiguration(
                findingRoot, List.of("fixtures/item.txt"), List.of("email"), null);
        assertEquals(
                1,
                ConfigurationResolvedReportOrchestrator.createReport(
                                findingConfiguration, REFERENCE_DATE)
                        .findings()
                        .size());
        assertReferenceDateFailureEquivalent(findingConfiguration);

        Path emptyRoot = repository();
        write(emptyRoot, "fixtures/item.txt", "placeholder only");
        Path emptyConfiguration = writeConfiguration(
                emptyRoot, List.of("fixtures/item.txt"), List.of("email"), null);
        assertTrue(
                ConfigurationResolvedReportOrchestrator.createReport(
                                emptyConfiguration, REFERENCE_DATE)
                        .findings()
                        .isEmpty());
        assertReferenceDateFailureEquivalent(emptyConfiguration);

        Path missingRoot = repository();
        assertSelectionFailureEquivalent(
                MISSING_CONTROL_INPUT,
                "missing.yml",
                missingRoot.resolve("missing.yml"),
                null);
    }

    @Test
    void repeatedSuccessAndFailureRemainDeterministic() throws Exception {
        Path root = repository();
        write(root, "fixtures/item.txt", "safe@fixture.dev");
        Path configuration = writeConfiguration(
                root, List.of("fixtures/item.txt"), List.of("email"), null);

        byte[] jsonBefore =
                CanonicalReportV1JsonRenderer.render(
                        ConfigurationResolvedReportOrchestrator.createReport(
                                configuration, REFERENCE_DATE));
        byte[] first =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);
        byte[] second =
                ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, REFERENCE_DATE);
        assertArrayEquals(first, second);
        assertNotSame(first, second);
        byte[] jsonAfter =
                CanonicalReportV1JsonRenderer.render(
                        ConfigurationResolvedReportOrchestrator.createReport(
                                configuration, REFERENCE_DATE));
        assertArrayEquals(jsonBefore, jsonAfter);

        Path missing = root.resolve("missing.yml");
        FixtureSelectionException firstFailure =
                facadeSelectionFailure(missing, REFERENCE_DATE);
        FixtureSelectionException secondFailure =
                facadeSelectionFailure(missing, REFERENCE_DATE);
        assertSelectionFailuresEqual(firstFailure, secondFailure);
    }

    private Path repository() throws IOException {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        assumeSecureCapabilities(root);
        return root;
    }

    private static Path writeConfiguration(
            Path root,
            List<String> nominations,
            List<String> detectorIds,
            String waiverFile)
            throws IOException {
        StringBuilder yaml =
                new StringBuilder("schema: fixtureguard.config.v1\npaths:\n");
        for (String nomination : nominations) {
            yaml.append("  - ")
                    .append(yamlString(nomination))
                    .append('\n');
        }
        if (detectorIds != null) {
            yaml.append("detectors:\n");
            for (String detectorId : detectorIds) {
                yaml.append("  - ")
                        .append(yamlString(detectorId))
                        .append('\n');
            }
        }
        if (waiverFile != null) {
            yaml.append("waiverFile: ")
                    .append(yamlString(waiverFile))
                    .append('\n');
        }
        return write(root, "fixtureguard.yml", yaml.toString());
    }

    private static String yamlString(String value) {
        return "\""
                + value.replace("\\", "\\\\").replace("\"", "\\\"")
                + "\"";
    }

    private static void writeWaivers(Path root, List<WaiverEntry> entries)
            throws IOException {
        StringBuilder yaml =
                new StringBuilder("schema: fixtureguard.waivers.v1\nwaivers:\n");
        if (entries.isEmpty()) {
            yaml.append("  []\n");
        } else {
            for (WaiverEntry entry : entries) {
                yaml.append("  - fingerprint: \"")
                        .append(entry.fingerprint())
                        .append("\"\n")
                        .append("    reason: \"reviewed synthetic placeholder\"\n")
                        .append("    expiry: \"")
                        .append(entry.expiry())
                        .append("\"\n");
            }
        }
        write(root, "policy/waivers.yml", yaml.toString());
    }

    private static WaiverEntry waiver(String fingerprint, String expiry) {
        return new WaiverEntry(fingerprint, expiry);
    }

    private static Path write(Path root, String relativePath, String content)
            throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, UTF_8);
    }

    private static void writeOversizedFixture(Path file) throws IOException {
        try (SeekableByteChannel channel = Files.newByteChannel(
                file,
                Set.of(StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE))) {
            channel.position(OVERSIZED_FIXTURE_LAST_BYTE);
            channel.write(ByteBuffer.wrap(new byte[] {'x'}));
        }
    }

    private static void createSymlink(Path link, Path target) {
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }
    }

    private static void assumeSecureCapabilities(Path root) throws IOException {
        BasicFileAttributes attributes = Files.readAttributes(
                root, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        assumeTrue(attributes.fileKey() != null);
        try (DirectoryStream<Path> directory = Files.newDirectoryStream(root)) {
            assumeTrue(directory instanceof SecureDirectoryStream<?>);
        }
    }

    private static FixtureSelectionException assertSelectionFailureEquivalent(
            FixtureSelectionError expectedError,
            String expectedPath,
            Path configuration,
            LocalDate referenceDate) {
        FixtureSelectionException expected =
                assertThrows(
                        FixtureSelectionException.class,
                        () -> ConfigurationResolvedReportOrchestrator.createReport(
                                configuration, referenceDate));
        FixtureSelectionException actual =
                assertThrows(
                        FixtureSelectionException.class,
                        () -> ConfigurationResolvedTextReportOrchestrator.render(
                                configuration, referenceDate));
        assertEquals(expectedError, actual.error());
        assertEquals(expectedPath, actual.relativePath().orElse(null));
        assertSelectionFailuresEqual(expected, actual);
        return actual;
    }

    private static FixtureSelectionException facadeSelectionFailure(
            Path configuration, LocalDate referenceDate) {
        return assertThrows(
                FixtureSelectionException.class,
                () -> ConfigurationResolvedTextReportOrchestrator.render(
                        configuration, referenceDate));
    }

    private static void assertReferenceDateFailureEquivalent(Path configuration) {
        NullPointerException expected =
                assertThrows(
                        NullPointerException.class,
                        () -> ConfigurationResolvedReportOrchestrator.createReport(
                                configuration, null));
        NullPointerException actual =
                assertThrows(
                        NullPointerException.class,
                        () -> ConfigurationResolvedTextReportOrchestrator.render(
                                configuration, null));
        assertEquals("reference date is required", actual.getMessage());
        assertThrowableEquivalent(expected, actual);
    }

    private static void assertSelectionFailuresEqual(
            FixtureSelectionException expected, FixtureSelectionException actual) {
        assertEquals(expected.error(), actual.error());
        assertEquals(expected.relativePath(), actual.relativePath());
        assertThrowableEquivalent(expected, actual);
    }

    private static void assertThrowableEquivalent(
            Throwable expected, Throwable actual) {
        assertEquals(expected.getClass(), actual.getClass());
        assertEquals(expected.getMessage(), actual.getMessage());
        assertEquals(expected.getCause(), actual.getCause());
        assertEquals(expected.getSuppressed().length, actual.getSuppressed().length);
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

    private static String listedBidirectionalControls() {
        StringBuilder controls = new StringBuilder();
        for (int codePoint :
                new int[] {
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
                }) {
            controls.appendCodePoint(codePoint);
        }
        return controls.toString();
    }

    private static String unicodeEscape(int codePoint) {
        return "\\u%04x".formatted(codePoint);
    }

    private static byte[] scalarBytes(int codePoint) {
        return new String(Character.toChars(codePoint)).getBytes(UTF_8);
    }

    private static boolean contains(byte[] source, byte[] target) {
        for (int sourceIndex = 0;
                sourceIndex <= source.length - target.length;
                sourceIndex++) {
            boolean equal = true;
            for (int targetIndex = 0; targetIndex < target.length; targetIndex++) {
                if (source[sourceIndex + targetIndex] != target[targetIndex]) {
                    equal = false;
                    break;
                }
            }
            if (equal) {
                return true;
            }
        }
        return false;
    }

    private record WaiverEntry(String fingerprint, String expiry) {}
}
