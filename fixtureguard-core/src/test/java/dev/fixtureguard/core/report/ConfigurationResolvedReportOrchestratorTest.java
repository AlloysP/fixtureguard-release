package dev.fixtureguard.core.report;

import static dev.fixtureguard.core.selection.FixtureSelectionError.DIRECT_CONTROL_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONFIGURATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_LOCATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_YAML;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_WAIVER;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNREADABLE_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNREADABLE_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_CONTROL_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ZERO_SELECTED_FILES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.fixtureguard.core.detector.ExplicitFixtureBatchOrchestrator;
import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.selection.ResolvedFixtureSelection;
import dev.fixtureguard.core.selection.ResolvedFixtureSelector;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiverEvaluator;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.DirectoryStream;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigurationResolvedReportOrchestratorTest {
    private static final int OVERSIZED_CONTROL_BYTES = 1_048_577;
    private static final long OVERSIZED_FIXTURE_LAST_BYTE = 8_388_608L;
    private static final String UNMATCHED_FINGERPRINT = "fgfp1:" + "0".repeat(64);
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void equalsManualFourStageCompositionForRepresentativeResolvedInput()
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
        CanonicalReportV1 source = manualReport(configuration, REFERENCE_DATE);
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

        CanonicalReportV1 expected = manualReport(configuration, REFERENCE_DATE);
        CanonicalReportV1 actual =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);

        assertReportsEqual(expected, actual);
        assertEquals(
                List.of(
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.EXPIRED,
                        EvaluatedFinding.WaiverState.UNWAIVED),
                actual.findings().stream()
                        .map(EvaluatedFinding::waiverState)
                        .toList());
        assertFalse(actual.isClean());
        assertTrue(isCanonical(actual.findings()));
    }

    @Test
    void appliesDefaultDetectorsAndExplicitFullReplacementIncludingOptIns()
            throws Exception {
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

        CanonicalReportV1 defaults =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);

        assertEquals(
                List.of("email", "payment_card", "iban"),
                defaults.findings().stream().map(EvaluatedFinding::detectorId).toList());

        configuration = writeConfiguration(
                root,
                List.of("fixtures/all.txt"),
                List.of("fr_phone", "public_ipv4"),
                null);
        CanonicalReportV1 replacement =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);

        assertEquals(
                List.of("public_ipv4", "fr_phone"),
                replacement.findings().stream()
                        .map(EvaluatedFinding::detectorId)
                        .toList());
        assertTrue(replacement.findings().stream()
                .noneMatch(finding -> Set.of("email", "payment_card", "iban")
                        .contains(finding.detectorId())));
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
        Path configuration = writeConfiguration(
                root,
                List.of(
                        "fixtures",
                        "fixtures/z-last.txt",
                        "fixtures/a-first.txt",
                        "fixtures"),
                List.of("public_ipv4", "email"),
                null);

        CanonicalReportV1 overlapping =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);

        configuration = writeConfiguration(
                root,
                List.of("fixtures/z-last.txt", "fixtures/a-first.txt"),
                List.of("email", "public_ipv4"),
                null);
        CanonicalReportV1 explicit =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);

        assertReportsEqual(explicit, overlapping);
        assertEquals(3, overlapping.findings().size());
        assertEquals(
                List.of(
                        "fixtures/a-first.txt",
                        "fixtures/a-first.txt",
                        "fixtures/z-last.txt"),
                overlapping.findings().stream()
                        .map(EvaluatedFinding::repositoryRelativePath)
                        .toList());
        assertEquals(
                2L,
                overlapping.findings().stream()
                        .filter(finding -> "email".equals(finding.detectorId()))
                        .count());
        assertTrue(isCanonical(overlapping.findings()));
        assertSame(overlapping.findings(), overlapping.findings());
        assertThrows(
                UnsupportedOperationException.class,
                () -> overlapping.findings().add(overlapping.findings().getFirst()));

        EvaluatedFinding repeated = overlapping.findings().getFirst();
        CanonicalReportV1 repeatedEqual =
                CanonicalReportV1.create(List.of(repeated, repeated));
        assertEquals(2, repeatedEqual.findings().size());
        assertSame(repeated, repeatedEqual.findings().get(0));
        assertSame(repeated, repeatedEqual.findings().get(1));
    }

    @Test
    void createsEveryWaiverReportStateAndKeepsUnmatchedWaiversInert()
            throws Exception {
        Path emptyRoot = repository();
        write(emptyRoot, "fixtures/none.txt", "placeholder only");
        Path emptyConfiguration = writeConfiguration(
                emptyRoot, List.of("fixtures/none.txt"), List.of("email"), null);
        CanonicalReportV1 empty =
                ConfigurationResolvedReportOrchestrator.createReport(
                        emptyConfiguration, REFERENCE_DATE);
        assertTrue(empty.findings().isEmpty());
        assertTrue(empty.isClean());

        Path root = repository();
        write(
                root,
                "fixtures/findings.txt",
                "alpha@fixture.dev\nbravo@fixture.dev\ncharlie@fixture.dev");
        Path configuration = writeConfiguration(
                root, List.of("fixtures/findings.txt"), List.of("email"), null);
        CanonicalReportV1 unwaived =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        assertEquals(3, unwaived.findings().size());
        assertFalse(unwaived.isClean());
        assertTrue(unwaived.findings().stream()
                .allMatch(finding ->
                        finding.waiverState() == EvaluatedFinding.WaiverState.UNWAIVED));
        assertTrue(unwaived.findings().stream()
                .noneMatch(finding -> UNMATCHED_FINGERPRINT.equals(finding.fingerprint())));

        writeWaivers(
                root,
                unwaived.findings().stream()
                        .map(finding -> waiver(finding.fingerprint(), "2026-04-30"))
                        .toList());
        configuration = writeConfiguration(
                root,
                List.of("fixtures/findings.txt"),
                List.of("email"),
                "policy/waivers.yml");
        CanonicalReportV1 active =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        assertTrue(active.isClean());
        assertTrue(active.findings().stream()
                .allMatch(finding ->
                        finding.waiverState() == EvaluatedFinding.WaiverState.ACTIVE));

        writeWaivers(
                root,
                unwaived.findings().stream()
                        .map(finding -> waiver(finding.fingerprint(), "2026-04-29"))
                        .toList());
        CanonicalReportV1 expired =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        assertFalse(expired.isClean());
        assertTrue(expired.findings().stream()
                .allMatch(finding ->
                        finding.waiverState() == EvaluatedFinding.WaiverState.EXPIRED));

        writeWaivers(
                root,
                List.of(
                        waiver(unwaived.findings().get(0).fingerprint(), "2026-04-30"),
                        waiver(unwaived.findings().get(1).fingerprint(), "2026-04-29"),
                        waiver(UNMATCHED_FINGERPRINT, "2026-05-01")));
        CanonicalReportV1 mixed =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        assertEquals(
                List.of(
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.EXPIRED,
                        EvaluatedFinding.WaiverState.UNWAIVED),
                mixed.findings().stream()
                        .map(EvaluatedFinding::waiverState)
                        .toList());
        assertFalse(mixed.isClean());

        writeWaivers(
                root, List.of(waiver(UNMATCHED_FINGERPRINT, "2026-04-30")));
        CanonicalReportV1 unmatched =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        assertReportsEqual(unwaived, unmatched);
    }

    @Test
    void malformedAndDuplicateWaiverDocumentsFailDuringResolution()
            throws Exception {
        Path root = repository();
        write(root, "fixtures/item.txt", "safe@fixture.dev");
        Path configuration = writeConfiguration(
                root,
                List.of("fixtures/item.txt"),
                List.of("email"),
                "policy/waivers.yml");
        write(root, "policy/waivers.yml", "schema: [");

        FixtureSelectionException directMalformed =
                assertThrows(
                        FixtureSelectionException.class,
                        () -> ResolvedFixtureSelector.resolveAndLoad(configuration));
        FixtureSelectionException facadeMalformed =
                assertSelectionFailure(
                        INVALID_CONTROL_YAML, null, configuration, null);
        assertSelectionFailuresEqual(directMalformed, facadeMalformed);

        writeWaivers(
                root,
                List.of(
                        waiver(UNMATCHED_FINGERPRINT, "2026-04-30"),
                        waiver(UNMATCHED_FINGERPRINT, "2027-04-30")));
        FixtureSelectionException directDuplicate =
                assertThrows(
                        FixtureSelectionException.class,
                        () -> ResolvedFixtureSelector.resolveAndLoad(configuration));
        FixtureSelectionException facadeDuplicate =
                assertSelectionFailure(INVALID_WAIVER, null, configuration, null);
        assertSelectionFailuresEqual(directDuplicate, facadeDuplicate);
    }

    @Test
    void nullReferenceDateFailsAfterValidFindingAndZeroFindingRuns()
            throws Exception {
        Path findingRoot = repository();
        write(findingRoot, "fixtures/item.txt", "safe@fixture.dev");
        Path findingConfiguration = writeConfiguration(
                findingRoot, List.of("fixtures/item.txt"), List.of("email"), null);
        CanonicalReportV1 findingReport =
                ConfigurationResolvedReportOrchestrator.createReport(
                        findingConfiguration, REFERENCE_DATE);
        assertEquals(1, findingReport.findings().size());
        assertReferenceDateFailure(findingConfiguration);

        Path emptyRoot = repository();
        write(emptyRoot, "fixtures/item.txt", "placeholder only");
        Path emptyConfiguration = writeConfiguration(
                emptyRoot, List.of("fixtures/item.txt"), List.of("email"), null);
        CanonicalReportV1 emptyReport =
                ConfigurationResolvedReportOrchestrator.createReport(
                        emptyConfiguration, REFERENCE_DATE);
        assertTrue(emptyReport.findings().isEmpty());
        assertReferenceDateFailure(emptyConfiguration);

        Path missingRoot = repository();
        assertSelectionFailure(
                MISSING_CONTROL_INPUT,
                "missing.yml",
                missingRoot.resolve("missing.yml"),
                null);
    }

    @Test
    void propagatesRepresentativeControlAndConfigurationFailuresWithoutReports()
            throws Exception {
        assertSelectionFailure(INVALID_CONTROL_LOCATION, null, null, REFERENCE_DATE);

        Path missingRoot = repository();
        assertSelectionFailure(
                MISSING_CONTROL_INPUT,
                "missing.yml",
                missingRoot.resolve("missing.yml"),
                REFERENCE_DATE);

        Path malformedRoot = repository();
        Path malformed = write(malformedRoot, "fixtureguard.yml", "schema: [");
        assertSelectionFailure(
                INVALID_CONTROL_YAML, null, malformed, REFERENCE_DATE);

        Path invalidDetectorRoot = repository();
        write(invalidDetectorRoot, "fixture.txt", "placeholder only");
        Path invalidDetector = write(
                invalidDetectorRoot,
                "fixtureguard.yml",
                """
                schema: fixtureguard.config.v1
                paths: ["fixture.txt"]
                detectors: ["unsupported"]
                """);
        assertSelectionFailure(
                INVALID_CONFIGURATION, null, invalidDetector, REFERENCE_DATE);

        Path oversizedRoot = repository();
        Path oversized = oversizedRoot.resolve("fixtureguard.yml");
        Files.write(oversized, new byte[OVERSIZED_CONTROL_BYTES]);
        assertSelectionFailure(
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
        assertSelectionFailure(
                UNSUPPORTED_CONTROL_SYMLINK,
                "alias.yml",
                symlink,
                REFERENCE_DATE);

        Path directRoot = repository();
        Path direct = writeConfiguration(
                directRoot, List.of("fixtureguard.yml"), List.of("email"), null);
        assertSelectionFailure(
                DIRECT_CONTROL_NOMINATION,
                "fixtureguard.yml",
                direct,
                REFERENCE_DATE);

        Path zeroRoot = repository();
        Path zero = writeConfiguration(
                zeroRoot, List.of("."), List.of("email"), null);
        assertSelectionFailure(ZERO_SELECTED_FILES, null, zero, REFERENCE_DATE);
    }

    @Test
    void propagatesRepresentativeFixtureFailuresWithoutReports()
            throws Exception {
        Path missingRoot = repository();
        Path missing = writeConfiguration(
                missingRoot, List.of("missing.txt"), List.of("email"), null);
        assertSelectionFailure(
                MISSING_NOMINATION, "missing.txt", missing, REFERENCE_DATE);

        Path encodingRoot = repository();
        Path encoding = writeConfiguration(
                encodingRoot, List.of("invalid.txt"), List.of("email"), null);
        Files.write(
                encodingRoot.resolve("invalid.txt"),
                new byte[] {(byte) 0xc3, (byte) 0x28});
        assertSelectionFailure(
                INVALID_UTF8, "invalid.txt", encoding, REFERENCE_DATE);

        Path oversizedRoot = repository();
        Path oversized = writeConfiguration(
                oversizedRoot, List.of("oversized.txt"), List.of("email"), null);
        writeOversizedFixture(oversizedRoot.resolve("oversized.txt"));
        assertSelectionFailure(
                UNSUPPORTED_OVERSIZED_INPUT,
                "oversized.txt",
                oversized,
                REFERENCE_DATE);

        Path symlinkRoot = repository();
        write(symlinkRoot, "target.txt", "placeholder only");
        createSymlink(symlinkRoot.resolve("linked.txt"), Path.of("target.txt"));
        Path symlinked = writeConfiguration(
                symlinkRoot, List.of("linked.txt"), List.of("email"), null);
        assertSelectionFailure(
                UNSUPPORTED_SYMLINK, "linked.txt", symlinked, REFERENCE_DATE);
    }

    @Test
    void propagatesUnreadableConfigurationFailureWherePosixPermissionsAreEnforced()
            throws Exception {
        Path root = repository();
        write(root, "fixture.txt", "placeholder only");
        Path configuration = writeConfiguration(
                root, List.of("fixture.txt"), List.of("email"), null);
        FileStore store = Files.getFileStore(configuration);
        if (!store.supportsFileAttributeView(PosixFileAttributeView.class)) {
            assumeTrue(false);
        }
        Set<PosixFilePermission> original =
                Files.getPosixFilePermissions(configuration);
        try {
            try {
                Files.setPosixFilePermissions(configuration, Set.of());
            } catch (UnsupportedOperationException | IOException | SecurityException exception) {
                assumeTrue(false);
            }
            assumeFalse(Files.isReadable(configuration));
            assertSelectionFailure(
                    UNREADABLE_CONTROL_INPUT,
                    "fixtureguard.yml",
                    configuration,
                    REFERENCE_DATE);
        } finally {
            Files.setPosixFilePermissions(configuration, original);
        }
    }

    @Test
    void propagatesUnreadableFixtureFailureWherePosixPermissionsAreEnforced()
            throws Exception {
        Path root = repository();
        Path unreadable = write(root, "private.txt", "placeholder only");
        Path configuration = writeConfiguration(
                root, List.of("private.txt"), List.of("email"), null);
        FileStore store = Files.getFileStore(unreadable);
        if (!store.supportsFileAttributeView(PosixFileAttributeView.class)) {
            assumeTrue(false);
        }
        Set<PosixFilePermission> original = Files.getPosixFilePermissions(unreadable);
        try {
            try {
                Files.setPosixFilePermissions(unreadable, Set.of());
            } catch (UnsupportedOperationException | IOException | SecurityException exception) {
                assumeTrue(false);
            }
            assumeFalse(Files.isReadable(unreadable));
            assertSelectionFailure(
                    UNREADABLE_INPUT, "private.txt", configuration, REFERENCE_DATE);
        } finally {
            Files.setPosixFilePermissions(unreadable, original);
        }
    }

    @Test
    void repeatedSuccessAndFailureRemainDeterministic() throws Exception {
        Path root = repository();
        write(root, "fixtures/item.txt", "safe@fixture.dev");
        Path configuration = writeConfiguration(
                root, List.of("fixtures/item.txt"), List.of("email"), null);

        CanonicalReportV1 first =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        CanonicalReportV1 second =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        assertReportsEqual(first, second);

        Path missing = root.resolve("missing.yml");
        FixtureSelectionException firstFailure =
                assertSelectionFailure(
                        MISSING_CONTROL_INPUT,
                        "missing.yml",
                        missing,
                        REFERENCE_DATE);
        FixtureSelectionException secondFailure =
                assertSelectionFailure(
                        MISSING_CONTROL_INPUT,
                        "missing.yml",
                        missing,
                        REFERENCE_DATE);
        assertSelectionFailuresEqual(firstFailure, secondFailure);
    }

    private Path repository() throws IOException {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        assumeSecureCapabilities(root);
        return root;
    }

    private static CanonicalReportV1 manualReport(
            Path configuration, LocalDate referenceDate)
            throws FixtureSelectionException {
        ResolvedFixtureSelection resolved =
                ResolvedFixtureSelector.resolveAndLoad(configuration);
        List<SafeFinding> findings =
                ExplicitFixtureBatchOrchestrator.createFindings(
                        resolved.fixtures(), resolved.detectorIds());
        List<EvaluatedFinding> evaluated =
                ExactFingerprintWaiverEvaluator.evaluate(
                        findings, resolved.waivers(), referenceDate);
        return CanonicalReportV1.create(evaluated);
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
            yaml.append("  - \"").append(nomination).append("\"\n");
        }
        if (detectorIds != null) {
            yaml.append("detectors:\n");
            for (String detectorId : detectorIds) {
                yaml.append("  - \"").append(detectorId).append("\"\n");
            }
        }
        if (waiverFile != null) {
            yaml.append("waiverFile: \"").append(waiverFile).append("\"\n");
        }
        return write(root, "fixtureguard.yml", yaml.toString());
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

    private static void assertReportsEqual(
            CanonicalReportV1 expected, CanonicalReportV1 actual) {
        assertEquals(expected.schema(), actual.schema());
        assertEquals(expected.findings(), actual.findings());
        assertEquals(expected.isClean(), actual.isClean());
    }

    private static boolean isCanonical(List<EvaluatedFinding> findings) {
        for (int index = 1; index < findings.size(); index++) {
            if (findings.get(index - 1).compareTo(findings.get(index)) > 0) {
                return false;
            }
        }
        return true;
    }

    private static void assertReferenceDateFailure(Path configuration) {
        NullPointerException failure =
                assertThrows(
                        NullPointerException.class,
                        () -> ConfigurationResolvedReportOrchestrator.createReport(
                                configuration, null));
        assertEquals("reference date is required", failure.getMessage());
        assertNull(failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }

    private static FixtureSelectionException assertSelectionFailure(
            FixtureSelectionError expectedError,
            String expectedPath,
            Path configuration,
            LocalDate referenceDate) {
        FixtureSelectionException failure =
                assertThrows(
                        FixtureSelectionException.class,
                        () -> ConfigurationResolvedReportOrchestrator.createReport(
                                configuration, referenceDate));
        assertEquals(expectedError, failure.error());
        assertEquals(expectedPath, failure.relativePath().orElse(null));
        assertNull(failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
        return failure;
    }

    private static void assertSelectionFailuresEqual(
            FixtureSelectionException expected, FixtureSelectionException actual) {
        assertEquals(expected.error(), actual.error());
        assertEquals(expected.relativePath(), actual.relativePath());
        assertEquals(expected.getMessage(), actual.getMessage());
        assertEquals(expected.getCause(), actual.getCause());
        assertEquals(expected.getSuppressed().length, actual.getSuppressed().length);
    }

    private record WaiverEntry(String fingerprint, String expiry) {}
}
