package dev.fixtureguard.core.report;

import static dev.fixtureguard.core.selection.FixtureSelectionError.ESCAPING_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_IO;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_REPOSITORY_ROOT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNREADABLE_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ZERO_SELECTED_FILES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.AccessMode;
import java.nio.file.CopyOption;
import java.nio.file.DirectoryStream;
import java.nio.file.FileStore;
import java.nio.file.FileSystem;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.ProviderMismatchException;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.FileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.UserPrincipalLookupService;
import java.nio.file.spi.FileSystemProvider;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExplicitNominatedFixtureJsonReportOrchestratorTest {
    private static final long UNSUPPORTED_ENCODED_BYTES = 8_388_609L;
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void equalsManualCompositionForMultipleFilesDetectorsAndIterationOrders()
            throws Exception {
        Path root = repository();
        write(root, "fixtures/a-first.txt", "alpha@fixture.dev\nbravo@fixture.dev");
        write(root, "fixtures/z-last.txt", "11.22.33.44\n0124567891");
        List<Path> nominations =
                List.of(Path.of("fixtures/z-last.txt"), Path.of("fixtures/a-first.txt"));
        Set<String> detectorIds =
                new LinkedHashSet<>(List.of("fr_phone", "public_ipv4", "email"));
        CanonicalReportV1 unwaived =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, detectorIds, List.of(), REFERENCE_DATE);
        List<ExactFingerprintWaiver> waivers =
                List.of(
                        waiver(unwaived.findings().get(0).fingerprint(), "2026-04-30"),
                        waiver(unwaived.findings().get(1).fingerprint(), "2026-04-29"));
        byte[] expected =
                CanonicalReportV1JsonRenderer.render(
                        ExplicitNominatedFixtureReportOrchestrator.createReport(
                                root, nominations, detectorIds, waivers, REFERENCE_DATE));

        byte[] actual =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root,
                        List.of(
                                Path.of("fixtures/a-first.txt"),
                                Path.of("fixtures/z-last.txt")),
                        new LinkedHashSet<>(List.of("email", "public_ipv4", "fr_phone")),
                        waivers,
                        REFERENCE_DATE);

        assertArrayEquals(expected, actual);
    }

    @Test
    void rendersExactD016EmptyAndMixedVectors() throws Exception {
        Path emptyRoot = repository();
        write(emptyRoot, "fixtures/none.txt", "placeholder only");

        assertArrayEquals(
                "{\"schema\":\"fixtureguard.report.v1\",\"findings\":[]}\n"
                        .getBytes(UTF_8),
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        emptyRoot,
                        List.of(Path.of("fixtures/none.txt")),
                        Set.of("email"),
                        List.of(),
                        REFERENCE_DATE));

        Path root = repository();
        write(root, "a/b.txt", "\n  11.22.33.44");
        write(root, "fixtures/example.json", "alpha@fixture.dev");
        write(
                root,
                "fixtures/échantillon.txt",
                "\n".repeat(16) + " ".repeat(8) + "0124567891");
        List<Path> nominations =
                List.of(
                        Path.of("fixtures/échantillon.txt"),
                        Path.of("fixtures/example.json"),
                        Path.of("a/b.txt"));
        Set<String> detectors = Set.of("email", "fr_phone", "public_ipv4");
        List<ExactFingerprintWaiver> waivers =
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
                                "2026-04-29"));
        String expected =
                "{\"schema\":\"fixtureguard.report.v1\",\"findings\":["
                        + "{\"detectorId\":\"public_ipv4\",\"severity\":\"error\","
                        + "\"path\":\"a/b.txt\",\"line\":2,\"column\":3,"
                        + "\"fingerprint\":\"fgfp1:"
                        + "607a67f63bf7dbb428b4cd54c00f78c127bdae09afc6a6ab084806dd677b4403\","
                        + "\"waiverState\":\"active\","
                        + "\"message\":\"Potential public-IPv4 candidate\"},"
                        + "{\"detectorId\":\"email\",\"severity\":\"error\","
                        + "\"path\":\"fixtures/example.json\",\"line\":1,\"column\":1,"
                        + "\"fingerprint\":\"fgfp1:"
                        + "b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea\","
                        + "\"waiverState\":\"unwaived\","
                        + "\"message\":\"Potential email candidate\"},"
                        + "{\"detectorId\":\"fr_phone\",\"severity\":\"error\","
                        + "\"path\":\"fixtures/échantillon.txt\",\"line\":17,\"column\":9,"
                        + "\"fingerprint\":\"fgfp1:"
                        + "6379bfa958de63f70315f3c5f1dc0c64d1c839e0e0a70d390b5b42654be83aed\","
                        + "\"waiverState\":\"expired\","
                        + "\"message\":\"Potential French-phone candidate\"}]}\n";

        byte[] actual =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root, nominations, detectors, waivers, REFERENCE_DATE);

        assertArrayEquals(expected.getBytes(UTF_8), actual);
        assertEquals('{', actual[0]);
        assertEquals('}', actual[actual.length - 2]);
        assertEquals('\n', actual[actual.length - 1]);
        assertEquals(1, countByte(actual, (byte) '\n'));
        assertEquals(0, countByte(actual, (byte) '\r'));
        assertEquals(0, countByte(actual, (byte) '\t'));
        assertFalse(new String(actual, UTF_8).contains("\"outcome\""));
        assertFalse(new String(actual, UTF_8).contains("\"exit\""));
    }

    @Test
    void supportsDirectFileDirectoryAndRepeatedOverlappingNominations() throws Exception {
        Path root = repository();
        write(root, "fixtures/a-first.txt", "alpha@fixture.dev");
        write(root, "fixtures/z-last.txt", "11.22.33.44");
        Set<String> detectors = Set.of("email", "public_ipv4");
        byte[] direct =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root,
                        List.of(
                                Path.of("fixtures/a-first.txt"),
                                Path.of("fixtures/z-last.txt")),
                        detectors,
                        List.of(),
                        REFERENCE_DATE);
        byte[] reversed =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root,
                        List.of(
                                Path.of("fixtures/z-last.txt"),
                                Path.of("fixtures/a-first.txt")),
                        new LinkedHashSet<>(List.of("public_ipv4", "email")),
                        List.of(),
                        REFERENCE_DATE);
        byte[] directory =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root,
                        List.of(Path.of("fixtures")),
                        detectors,
                        List.of(),
                        REFERENCE_DATE);
        byte[] overlapping =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root,
                        List.of(
                                Path.of("fixtures"),
                                Path.of("fixtures/a-first.txt"),
                                Path.of("fixtures"),
                                Path.of("fixtures/z-last.txt")),
                        detectors,
                        List.of(),
                        REFERENCE_DATE);

        assertArrayEquals(direct, reversed);
        assertArrayEquals(direct, directory);
        assertArrayEquals(direct, overlapping);
        assertEquals(2, occurrences(new String(overlapping, UTF_8), "\"detectorId\":"));
    }

    @Test
    void rendersCleanAndFailingWaiverStatesAndLeavesUnmatchedWaiversInert()
            throws Exception {
        Path root = repository();
        write(
                root,
                "fixtures/findings.txt",
                "alpha@fixture.dev\nbravo@fixture.dev\ncharlie@fixture.dev");
        List<Path> nominations = List.of(Path.of("fixtures/findings.txt"));
        Set<String> detectors = Set.of("email");
        CanonicalReportV1 unwaivedReport =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, detectors, List.of(), REFERENCE_DATE);
        List<ExactFingerprintWaiver> activeWaivers =
                unwaivedReport.findings().stream()
                        .map(finding -> waiver(finding.fingerprint(), "2026-04-30"))
                        .toList();
        List<ExactFingerprintWaiver> expiredWaivers =
                unwaivedReport.findings().stream()
                        .map(finding -> waiver(finding.fingerprint(), "2026-04-29"))
                        .toList();

        byte[] unwaived =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root, nominations, detectors, List.of(), REFERENCE_DATE);
        byte[] active =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root, nominations, detectors, activeWaivers, REFERENCE_DATE);
        byte[] expired =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root, nominations, detectors, expiredWaivers, REFERENCE_DATE);
        byte[] mixed =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root,
                        nominations,
                        detectors,
                        List.of(activeWaivers.get(0), expiredWaivers.get(1)),
                        REFERENCE_DATE);
        byte[] unmatched =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root,
                        nominations,
                        detectors,
                        List.of(waiver("fgfp1:" + "0".repeat(64), "2026-04-30")),
                        REFERENCE_DATE);

        assertEquals(3, occurrences(new String(unwaived, UTF_8), "\"waiverState\":\"unwaived\""));
        assertEquals(3, occurrences(new String(active, UTF_8), "\"waiverState\":\"active\""));
        assertEquals(3, occurrences(new String(expired, UTF_8), "\"waiverState\":\"expired\""));
        assertEquals(1, occurrences(new String(mixed, UTF_8), "\"waiverState\":\"active\""));
        assertEquals(1, occurrences(new String(mixed, UTF_8), "\"waiverState\":\"expired\""));
        assertEquals(1, occurrences(new String(mixed, UTF_8), "\"waiverState\":\"unwaived\""));
        assertArrayEquals(unwaived, unmatched);
        assertTrue(
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                                root, nominations, detectors, activeWaivers, REFERENCE_DATE)
                        .isClean());
        assertFalse(
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                                root, nominations, detectors, List.of(), REFERENCE_DATE)
                        .isClean());
        assertFalse(
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                                root, nominations, detectors, expiredWaivers, REFERENCE_DATE)
                        .isClean());
    }

    @Test
    void preservesCandidateMultiplicityAndRepeatedEqualRendererContract() throws Exception {
        Path root = repository();
        write(root, "fixtures/findings.txt", "alpha@fixture.dev\nalpha@fixture.dev");
        List<Path> nominations = List.of(Path.of("fixtures/findings.txt"));

        byte[] rendered =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);
        CanonicalReportV1 report =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);
        EvaluatedFinding finding = report.findings().getFirst();
        byte[] repeatedEqual =
                CanonicalReportV1JsonRenderer.render(
                        CanonicalReportV1.create(List.of(finding, finding)));

        assertEquals(2, occurrences(new String(rendered, UTF_8), "\"detectorId\":\"email\""));
        assertEquals(
                2,
                occurrences(
                        new String(repeatedEqual, UTF_8),
                        "\"fingerprint\":\"" + finding.fingerprint() + "\""));
    }

    @Test
    void escapesControlsAndPreservesUnicodeThroughSyntheticDisplayPath()
            throws Exception {
        StringBuilder displayName = new StringBuilder("controls-");
        for (char character = 0; character <= 0x1f; character++) {
            displayName.append(character);
        }
        displayName.append("-quote\"-reverse\\-solidus/-nfc-é-nfd-e\u0301-supp-\uD83D\uDE00.txt");
        String expectedPath =
                "controls-"
                        + "\\u0000\\u0001\\u0002\\u0003\\u0004\\u0005\\u0006\\u0007"
                        + "\\b\\t\\n\\u000b\\f\\r"
                        + "\\u000e\\u000f\\u0010\\u0011\\u0012\\u0013\\u0014\\u0015"
                        + "\\u0016\\u0017\\u0018\\u0019\\u001a\\u001b\\u001c\\u001d"
                        + "\\u001e\\u001f"
                        + "-quote\\\"-reverse\\\\-solidus/-nfc-é-nfd-e\u0301-supp-\uD83D\uDE00.txt";

        byte[] output = renderDisplayPath(temporaryDirectory, displayName.toString());
        String rendered = new String(output, UTF_8);

        assertTrue(rendered.contains("\"path\":\"" + expectedPath + "\""));
        assertTrue(rendered.contains("solidus/"));
        assertFalse(rendered.contains("solidus\\/"));
        assertTrue(rendered.contains("nfc-é-nfd-e\u0301-supp-\uD83D\uDE00"));
        assertFalse(rendered.contains("\\u00e9"));
        assertFalse(rendered.contains("\\ud83d"));
        assertEquals(1, countByte(output, (byte) '\n'));
        assertEquals(0, countByte(output, (byte) '\r'));
        assertEquals(0, countByte(output, (byte) '\t'));
    }

    @Test
    void returnsFreshArraysAndCallerMutationCannotAffectLaterCalls() throws Exception {
        Path root = repository();
        write(root, "fixtures/finding.txt", "alpha@fixture.dev");
        List<Path> nominations = List.of(Path.of("fixtures/finding.txt"));

        byte[] first =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);
        byte[] second =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);

        assertArrayEquals(first, second);
        assertNotSame(first, second);
        byte[] baseline = second.clone();
        first[0] = '!';
        second[second.length - 1] = '!';
        byte[] third =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);
        assertArrayEquals(baseline, third);
        assertNotSame(first, third);
        assertNotSame(second, third);
    }

    @Test
    void zeroFindingsStillRejectInvalidDuplicateNullWaiversAndReference()
            throws Exception {
        Path root = repository();
        write(root, "fixtures/none.txt", "placeholder only");
        List<Path> nominations = List.of(Path.of("fixtures/none.txt"));
        ExactFingerprintWaiver duplicate =
                waiver("fgfp1:" + "0".repeat(64), "2026-04-30");
        List<ExactFingerprintWaiver> containingNull = Arrays.asList(duplicate, null);

        NullPointerException missingWaivers =
                assertThrows(
                        NullPointerException.class,
                        () ->
                                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                        root,
                                        nominations,
                                        Set.of("email"),
                                        null,
                                        REFERENCE_DATE));
        NullPointerException missingMember =
                assertThrows(
                        NullPointerException.class,
                        () ->
                                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                        root,
                                        nominations,
                                        Set.of("email"),
                                        containingNull,
                                        REFERENCE_DATE));
        IllegalArgumentException duplicates =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                        root,
                                        nominations,
                                        Set.of("email"),
                                        List.of(duplicate, duplicate),
                                        REFERENCE_DATE));
        NullPointerException missingReference =
                assertThrows(
                        NullPointerException.class,
                        () ->
                                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                        root,
                                        nominations,
                                        Set.of("email"),
                                        List.of(),
                                        null));
        IllegalArgumentException invalidWaiver =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ExactFingerprintWaiver.create("invalid", "reviewed", "2026-04-30"));

        assertFailure(missingWaivers, "waivers are required");
        assertFailure(missingMember, "waiver is required");
        assertFailure(duplicates, "duplicate waiver fingerprint");
        assertFailure(missingReference, "reference date is required");
        assertFailure(invalidWaiver, "invalid waiver fingerprint");
    }

    @Test
    void selectionLoadingFailuresPropagateWithoutBytes() throws Exception {
        Path missingRoot = repository();
        assertSelectionFailure(
                missingRoot,
                List.of(Path.of("fixtures/missing.txt")),
                MISSING_NOMINATION,
                "fixtures/missing.txt");

        Path zeroRoot = repository();
        write(zeroRoot, "fixtures/ignored.bin", "placeholder only");
        assertSelectionFailure(
                zeroRoot, List.of(Path.of("fixtures")), ZERO_SELECTED_FILES, null);

        Path invalidRoot = repository();
        Path invalid = invalidRoot.resolve("fixtures/invalid.txt");
        Files.createDirectories(invalid.getParent());
        Files.write(invalid, new byte[] {(byte) 0xc3, (byte) 0x28});
        assertSelectionFailure(
                invalidRoot,
                List.of(Path.of("fixtures/invalid.txt")),
                INVALID_UTF8,
                "fixtures/invalid.txt");

        Path oversizedRoot = repository();
        writeAsciiBytes(
                oversizedRoot.resolve("fixtures/oversized.txt"),
                UNSUPPORTED_ENCODED_BYTES);
        assertSelectionFailure(
                oversizedRoot,
                List.of(Path.of("fixtures/oversized.txt")),
                UNSUPPORTED_OVERSIZED_INPUT,
                "fixtures/oversized.txt");
    }

    @Test
    void symlinkUnreadableAndIncompleteFailuresPropagateWithoutBytes()
            throws Exception {
        Path escapingRoot = repository();
        Path outside = temporaryDirectory.resolve("outside.txt");
        Files.writeString(outside, "placeholder only", UTF_8);
        Path escapingLink = escapingRoot.resolve("fixtures/outside.txt");
        Files.createDirectories(escapingLink.getParent());
        createSymlink(escapingLink, outside);
        assertSelectionFailure(
                escapingRoot,
                List.of(Path.of("fixtures")),
                ESCAPING_SYMLINK,
                "fixtures/outside.txt");

        Path incompleteRoot = repository();
        Path broken = incompleteRoot.resolve("fixtures/broken.txt");
        Files.createDirectories(broken.getParent());
        createSymlink(broken, Path.of("absent.txt"));
        assertSelectionFailure(
                incompleteRoot,
                List.of(Path.of("fixtures/broken.txt")),
                INCOMPLETE_IO,
                "fixtures/broken.txt");

        Path unreadableRoot = repository();
        Path unreadable = write(unreadableRoot, "fixtures/private.txt", "placeholder only");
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
                    unreadableRoot,
                    List.of(Path.of("fixtures/private.txt")),
                    UNREADABLE_INPUT,
                    "fixtures/private.txt");
        } finally {
            Files.setPosixFilePermissions(unreadable, original);
        }
    }

    @Test
    void selectionAndDetectorFailuresPrecedeWaiverValidation() throws Exception {
        Path root = repository();
        ExactFingerprintWaiver duplicate =
                waiver("fgfp1:" + "0".repeat(64), "2026-04-30");
        List<Path> missing = List.of(Path.of("fixtures/missing.txt"));
        FixtureSelectionException unsupportedAfterMissing =
                assertThrows(
                        FixtureSelectionException.class,
                        () ->
                                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                        root,
                                        missing,
                                        Set.of("unsupported"),
                                        List.of(duplicate, duplicate),
                                        null));
        FixtureSelectionException nullsAfterMissing =
                assertThrows(
                        FixtureSelectionException.class,
                        () ->
                                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                        root, missing, null, null, null));
        assertEquals(MISSING_NOMINATION, unsupportedAfterMissing.error());
        assertEquals(MISSING_NOMINATION, nullsAfterMissing.error());

        write(root, "fixtures/valid.txt", "placeholder only");
        List<Path> valid = List.of(Path.of("fixtures/valid.txt"));
        IllegalArgumentException unsupported =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                        root, valid, Set.of("unsupported"), null, null));
        NullPointerException missingDetectorSet =
                assertThrows(
                        NullPointerException.class,
                        () ->
                                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                        root, valid, null, null, null));
        IllegalArgumentException emptyDetectorSet =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                        root, valid, Set.of(), null, null));
        Set<String> containingNullDetector = new HashSet<>();
        containingNullDetector.add(null);
        NullPointerException missingDetector =
                assertThrows(
                        NullPointerException.class,
                        () ->
                                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                        root, valid, containingNullDetector, null, null));

        assertFailure(unsupported, "unsupported detector ID");
        assertFailure(missingDetectorSet, "detector IDs are required");
        assertFailure(emptyDetectorSet, "at least one detector ID is required");
        assertFailure(missingDetector, "detector ID is required");
    }

    @Test
    void nullDelegatedInputsKeepExactSelectionSemantics() throws Exception {
        Path root = repository();
        write(root, "fixtures/valid.txt", "placeholder only");

        assertSelectionFailure(
                null,
                List.of(Path.of("fixtures/valid.txt")),
                INVALID_REPOSITORY_ROOT,
                null);
        assertSelectionFailure(root, null, INVALID_NOMINATION, null);
        assertSelectionFailure(
                root,
                Arrays.asList(Path.of("fixtures/valid.txt"), null),
                INVALID_NOMINATION,
                null);
    }

    @Test
    void malformedUnicodeRendererFailurePropagatesExactlyAndAtomically()
            throws Exception {
        for (String displayName :
                List.of("z-\uD800.txt", "z-\uDC00.txt", "z-\uD800x\uDC00.txt")) {
            CanonicalReportV1 semanticReport =
                    createDisplayReport(temporaryDirectory, displayName);
            assertEquals(1, semanticReport.findings().size());
            assertTrue(containsUnpairedSurrogate(
                    semanticReport.findings().getFirst().repositoryRelativePath()));

            IllegalArgumentException first =
                    assertThrows(
                            IllegalArgumentException.class,
                            () -> renderDisplayPath(temporaryDirectory, displayName));
            IllegalArgumentException second =
                    assertThrows(
                            IllegalArgumentException.class,
                            () -> renderDisplayPath(temporaryDirectory, displayName));

            assertFailure(first, "report contains invalid Unicode");
            assertThrowableEquivalent(first, second);
        }
    }

    @Test
    void repeatedSuccessAndDelegatedFailuresAreDeterministic() throws Exception {
        Path root = repository();
        write(root, "fixtures/finding.txt", "alpha@fixture.dev");
        List<Path> nominations = List.of(Path.of("fixtures/finding.txt"));
        CanonicalReportV1 baseline =
                ExplicitNominatedFixtureReportOrchestrator.createReport(
                        root, nominations, Set.of("email"), List.of(), REFERENCE_DATE);
        ExactFingerprintWaiver duplicate =
                waiver(baseline.findings().getFirst().fingerprint(), "2026-04-30");

        byte[] first =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root, nominations, Set.of("email"), List.of(duplicate), REFERENCE_DATE);
        byte[] second =
                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                        root, nominations, Set.of("email"), List.of(duplicate), REFERENCE_DATE);
        RuntimeException firstWaiverFailure = duplicateFailure(root, nominations, duplicate);
        RuntimeException secondWaiverFailure = duplicateFailure(root, nominations, duplicate);
        FixtureSelectionException firstSelectionFailure =
                missingFailure(root, Path.of("fixtures/missing.txt"));
        FixtureSelectionException secondSelectionFailure =
                missingFailure(root, Path.of("fixtures/missing.txt"));

        assertArrayEquals(first, second);
        assertNotSame(first, second);
        assertThrowableEquivalent(firstWaiverFailure, secondWaiverFailure);
        assertThrowableEquivalent(firstSelectionFailure, secondSelectionFailure);
    }

    static byte[] renderDisplayPath(Path temporaryDirectory, String displayName)
            throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "display-render-");
        String actualName = "fixture.txt";
        Files.writeString(root.resolve(actualName), "alpha@fixture.dev", UTF_8);
        try (DisplayFileSystem fileSystem =
                new DisplayFileSystem(root, actualName, displayName)) {
            return ExplicitNominatedFixtureJsonReportOrchestrator.render(
                    fileSystem.wrap(root),
                    List.of(fileSystem.getPath(actualName)),
                    Set.of("email"),
                    List.of(),
                    REFERENCE_DATE);
        }
    }

    private static CanonicalReportV1 createDisplayReport(
            Path temporaryDirectory, String displayName) throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "display-report-");
        String actualName = "fixture.txt";
        Files.writeString(root.resolve(actualName), "alpha@fixture.dev", UTF_8);
        try (DisplayFileSystem fileSystem =
                new DisplayFileSystem(root, actualName, displayName)) {
            return ExplicitNominatedFixtureReportOrchestrator.createReport(
                    fileSystem.wrap(root),
                    List.of(fileSystem.getPath(actualName)),
                    Set.of("email"),
                    List.of(),
                    REFERENCE_DATE);
        }
    }

    private Path repository() throws IOException {
        return Files.createTempDirectory(temporaryDirectory, "repository-");
    }

    private static Path write(Path root, String relativePath, String content)
            throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, UTF_8);
    }

    private static void writeAsciiBytes(Path file, long byteCount) throws IOException {
        Files.createDirectories(file.getParent());
        byte[] buffer = new byte[8192];
        Arrays.fill(buffer, (byte) 'x');
        try (OutputStream output = Files.newOutputStream(file)) {
            long remaining = byteCount;
            while (remaining > 0L) {
                int count = (int) Math.min((long) buffer.length, remaining);
                output.write(buffer, 0, count);
                remaining -= count;
            }
        }
    }

    private static void createSymlink(Path link, Path target) {
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }
    }

    private static ExactFingerprintWaiver waiver(String fingerprint, String expiry) {
        return ExactFingerprintWaiver.create(fingerprint, "reviewed", expiry);
    }

    private static RuntimeException duplicateFailure(
            Path root, List<Path> nominations, ExactFingerprintWaiver waiver) {
        return assertThrows(
                IllegalArgumentException.class,
                () ->
                        ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                root,
                                nominations,
                                Set.of("email"),
                                List.of(waiver, waiver),
                                REFERENCE_DATE));
    }

    private static FixtureSelectionException missingFailure(Path root, Path nomination) {
        return assertThrows(
                FixtureSelectionException.class,
                () ->
                        ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                root,
                                List.of(nomination),
                                Set.of("email"),
                                List.of(),
                                REFERENCE_DATE));
    }

    private static void assertThrowableEquivalent(Throwable expected, Throwable actual) {
        assertEquals(expected.getClass(), actual.getClass());
        assertEquals(expected.getMessage(), actual.getMessage());
        assertEquals(expected.getCause(), actual.getCause());
        assertEquals(expected.getSuppressed().length, actual.getSuppressed().length);
        if (expected instanceof FixtureSelectionException expectedSelection
                && actual instanceof FixtureSelectionException actualSelection) {
            assertEquals(expectedSelection.error(), actualSelection.error());
            assertEquals(expectedSelection.relativePath(), actualSelection.relativePath());
        }
    }

    private static void assertFailure(RuntimeException failure, String message) {
        assertEquals(message, failure.getMessage());
        assertNull(failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
    }

    private static void assertSelectionFailure(
            Path root,
            List<Path> nominations,
            FixtureSelectionError expected,
            String expectedPath) {
        FixtureSelectionException failure =
                assertThrows(
                        FixtureSelectionException.class,
                        () ->
                                ExplicitNominatedFixtureJsonReportOrchestrator.render(
                                        root,
                                        nominations,
                                        Set.of("email"),
                                        List.of(),
                                        REFERENCE_DATE));
        assertEquals(expected, failure.error());
        assertEquals(expectedPath, failure.relativePath().orElse(null));
        assertNull(failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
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

    private static boolean containsUnpairedSurrogate(String value) {
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (Character.isHighSurrogate(character)) {
                if (index + 1 >= value.length()
                        || !Character.isLowSurrogate(value.charAt(index + 1))) {
                    return true;
                }
                index++;
            } else if (Character.isLowSurrogate(character)) {
                return true;
            }
        }
        return false;
    }

    private static final class DisplayFileSystem extends FileSystem {
        private final FileSystem delegate;
        private final DisplayFileSystemProvider provider;
        private final String actualName;
        private final String displayName;
        private boolean open = true;

        private DisplayFileSystem(Path root, String actualName, String displayName) {
            delegate = root.getFileSystem();
            this.actualName = actualName;
            this.displayName = displayName;
            provider = new DisplayFileSystemProvider(this, delegate.provider());
        }

        private Path wrap(Path path) {
            return path == null ? null : new DisplayPath(this, path);
        }

        private boolean isDisplayed(Path path) {
            Path fileName = path.getFileName();
            return path.getNameCount() == 1
                    && fileName != null
                    && fileName.toString().equals(actualName);
        }

        @Override
        public FileSystemProvider provider() {
            return provider;
        }

        @Override
        public void close() {
            open = false;
        }

        @Override
        public boolean isOpen() {
            return open;
        }

        @Override
        public boolean isReadOnly() {
            return delegate.isReadOnly();
        }

        @Override
        public String getSeparator() {
            return delegate.getSeparator();
        }

        @Override
        public Iterable<Path> getRootDirectories() {
            List<Path> roots = new ArrayList<>();
            delegate.getRootDirectories().forEach(root -> roots.add(wrap(root)));
            return List.copyOf(roots);
        }

        @Override
        public Iterable<FileStore> getFileStores() {
            return delegate.getFileStores();
        }

        @Override
        public Set<String> supportedFileAttributeViews() {
            return delegate.supportedFileAttributeViews();
        }

        @Override
        public Path getPath(String first, String... more) {
            return wrap(delegate.getPath(first, more));
        }

        @Override
        public PathMatcher getPathMatcher(String syntaxAndPattern) {
            PathMatcher matcher = delegate.getPathMatcher(syntaxAndPattern);
            return path -> matcher.matches(DisplayPath.unwrap(path));
        }

        @Override
        public UserPrincipalLookupService getUserPrincipalLookupService() {
            return delegate.getUserPrincipalLookupService();
        }

        @Override
        public WatchService newWatchService() throws IOException {
            return delegate.newWatchService();
        }
    }

    private static final class DisplayFileSystemProvider extends FileSystemProvider {
        private final DisplayFileSystem fileSystem;
        private final FileSystemProvider delegate;

        private DisplayFileSystemProvider(
                DisplayFileSystem fileSystem, FileSystemProvider delegate) {
            this.fileSystem = fileSystem;
            this.delegate = delegate;
        }

        @Override
        public String getScheme() {
            return "fixtureguard-display-report";
        }

        @Override
        public FileSystem newFileSystem(URI uri, Map<String, ?> environment) {
            throw new UnsupportedOperationException();
        }

        @Override
        public FileSystem getFileSystem(URI uri) {
            return fileSystem;
        }

        @Override
        public Path getPath(URI uri) {
            throw new UnsupportedOperationException();
        }

        @Override
        public SeekableByteChannel newByteChannel(
                Path path,
                Set<? extends OpenOption> options,
                FileAttribute<?>... attributes)
                throws IOException {
            return delegate.newByteChannel(DisplayPath.unwrap(path), options, attributes);
        }

        @Override
        public DirectoryStream<Path> newDirectoryStream(
                Path directory, DirectoryStream.Filter<? super Path> filter)
                throws IOException {
            DirectoryStream<Path> opened =
                    delegate.newDirectoryStream(
                            DisplayPath.unwrap(directory),
                            entry -> filter.accept(fileSystem.wrap(entry)));
            return new DirectoryStream<>() {
                @Override
                public Iterator<Path> iterator() {
                    Iterator<Path> iterator = opened.iterator();
                    return new Iterator<>() {
                        @Override
                        public boolean hasNext() {
                            return iterator.hasNext();
                        }

                        @Override
                        public Path next() {
                            return fileSystem.wrap(iterator.next());
                        }
                    };
                }

                @Override
                public void close() throws IOException {
                    opened.close();
                }
            };
        }

        @Override
        public void createDirectory(Path directory, FileAttribute<?>... attributes)
                throws IOException {
            delegate.createDirectory(DisplayPath.unwrap(directory), attributes);
        }

        @Override
        public void delete(Path path) throws IOException {
            delegate.delete(DisplayPath.unwrap(path));
        }

        @Override
        public void copy(Path source, Path target, CopyOption... options)
                throws IOException {
            delegate.copy(DisplayPath.unwrap(source), DisplayPath.unwrap(target), options);
        }

        @Override
        public void move(Path source, Path target, CopyOption... options)
                throws IOException {
            delegate.move(DisplayPath.unwrap(source), DisplayPath.unwrap(target), options);
        }

        @Override
        public boolean isSameFile(Path first, Path second) throws IOException {
            return delegate.isSameFile(DisplayPath.unwrap(first), DisplayPath.unwrap(second));
        }

        @Override
        public boolean isHidden(Path path) throws IOException {
            return delegate.isHidden(DisplayPath.unwrap(path));
        }

        @Override
        public FileStore getFileStore(Path path) throws IOException {
            return delegate.getFileStore(DisplayPath.unwrap(path));
        }

        @Override
        public void checkAccess(Path path, AccessMode... modes) throws IOException {
            delegate.checkAccess(DisplayPath.unwrap(path), modes);
        }

        @Override
        public <V extends FileAttributeView> V getFileAttributeView(
                Path path, Class<V> type, LinkOption... options) {
            return delegate.getFileAttributeView(DisplayPath.unwrap(path), type, options);
        }

        @Override
        public <A extends BasicFileAttributes> A readAttributes(
                Path path, Class<A> type, LinkOption... options) throws IOException {
            return delegate.readAttributes(DisplayPath.unwrap(path), type, options);
        }

        @Override
        public Map<String, Object> readAttributes(
                Path path, String attributes, LinkOption... options) throws IOException {
            return delegate.readAttributes(DisplayPath.unwrap(path), attributes, options);
        }

        @Override
        public void setAttribute(
                Path path,
                String attribute,
                Object value,
                LinkOption... options)
                throws IOException {
            delegate.setAttribute(DisplayPath.unwrap(path), attribute, value, options);
        }

        @Override
        public Path readSymbolicLink(Path link) throws IOException {
            return fileSystem.wrap(delegate.readSymbolicLink(DisplayPath.unwrap(link)));
        }
    }

    private static final class DisplayPath implements Path {
        private final DisplayFileSystem fileSystem;
        private final Path delegate;

        private DisplayPath(DisplayFileSystem fileSystem, Path delegate) {
            this.fileSystem = fileSystem;
            this.delegate = delegate;
        }

        private static Path unwrap(Path path) {
            if (!(path instanceof DisplayPath displayPath)) {
                throw new ProviderMismatchException();
            }
            return displayPath.delegate;
        }

        private Path compatible(Path path) {
            if (path instanceof DisplayPath displayPath) {
                if (displayPath.fileSystem != fileSystem) {
                    throw new ProviderMismatchException();
                }
                return displayPath.delegate;
            }
            return delegate.getFileSystem().getPath(path.toString());
        }

        private Path wrap(Path path) {
            return fileSystem.wrap(path);
        }

        @Override
        public FileSystem getFileSystem() {
            return fileSystem;
        }

        @Override
        public boolean isAbsolute() {
            return delegate.isAbsolute();
        }

        @Override
        public Path getRoot() {
            return wrap(delegate.getRoot());
        }

        @Override
        public Path getFileName() {
            return wrap(delegate.getFileName());
        }

        @Override
        public Path getParent() {
            return wrap(delegate.getParent());
        }

        @Override
        public int getNameCount() {
            return delegate.getNameCount();
        }

        @Override
        public Path getName(int index) {
            return wrap(delegate.getName(index));
        }

        @Override
        public Path subpath(int beginIndex, int endIndex) {
            return wrap(delegate.subpath(beginIndex, endIndex));
        }

        @Override
        public boolean startsWith(Path other) {
            return delegate.startsWith(compatible(other));
        }

        @Override
        public boolean startsWith(String other) {
            return delegate.startsWith(other);
        }

        @Override
        public boolean endsWith(Path other) {
            return delegate.endsWith(compatible(other));
        }

        @Override
        public boolean endsWith(String other) {
            return delegate.endsWith(other);
        }

        @Override
        public Path normalize() {
            return wrap(delegate.normalize());
        }

        @Override
        public Path resolve(Path other) {
            return wrap(delegate.resolve(compatible(other)));
        }

        @Override
        public Path resolve(String other) {
            return wrap(delegate.resolve(other));
        }

        @Override
        public Path resolveSibling(Path other) {
            return wrap(delegate.resolveSibling(compatible(other)));
        }

        @Override
        public Path resolveSibling(String other) {
            return wrap(delegate.resolveSibling(other));
        }

        @Override
        public Path relativize(Path other) {
            return wrap(delegate.relativize(compatible(other)));
        }

        @Override
        public URI toUri() {
            return delegate.toUri();
        }

        @Override
        public Path toAbsolutePath() {
            return wrap(delegate.toAbsolutePath());
        }

        @Override
        public Path toRealPath(LinkOption... options) throws IOException {
            return wrap(delegate.toRealPath(options));
        }

        @Override
        public java.io.File toFile() {
            return delegate.toFile();
        }

        @Override
        public WatchKey register(
                WatchService watcher,
                WatchEvent.Kind<?>[] events,
                WatchEvent.Modifier... modifiers)
                throws IOException {
            return delegate.register(watcher, events, modifiers);
        }

        @Override
        public Iterator<Path> iterator() {
            Iterator<Path> iterator = delegate.iterator();
            return new Iterator<>() {
                @Override
                public boolean hasNext() {
                    return iterator.hasNext();
                }

                @Override
                public Path next() {
                    return wrap(iterator.next());
                }
            };
        }

        @Override
        public int compareTo(Path other) {
            return delegate.compareTo(compatible(other));
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof DisplayPath displayPath
                    && displayPath.fileSystem == fileSystem
                    && delegate.equals(displayPath.delegate);
        }

        @Override
        public int hashCode() {
            return 31 * System.identityHashCode(fileSystem) + delegate.hashCode();
        }

        @Override
        public String toString() {
            return fileSystem.isDisplayed(delegate)
                    ? fileSystem.displayName
                    : delegate.toString();
        }
    }
}
