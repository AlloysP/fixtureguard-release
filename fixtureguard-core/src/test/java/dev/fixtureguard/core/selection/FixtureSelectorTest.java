package dev.fixtureguard.core.selection;

import static dev.fixtureguard.core.selection.FixtureSelectionError.ESCAPING_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_IO;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_REPOSITORY_ROOT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNREADABLE_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ZERO_SELECTED_FILES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.AccessMode;
import java.nio.file.CopyOption;
import java.nio.file.DirectoryStream;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.ProviderMismatchException;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.FileAttributeView;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.UserPrincipalLookupService;
import java.nio.file.spi.FileSystemProvider;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FixtureSelectorTest {
    private static final long IMMEDIATELY_BELOW_LIMIT = 8_388_607L;
    private static final long INCLUSIVE_LIMIT = 8_388_608L;
    private static final long IMMEDIATELY_ABOVE_LIMIT = 8_388_609L;

    private static final List<String> SUPPORTED_EXTENSIONS = List.of(
            ".json",
            ".yaml",
            ".yml",
            ".xml",
            ".properties",
            ".csv",
            ".txt",
            ".http",
            ".sql");

    @TempDir
    Path temporaryDirectory;

    @Test
    void loadsEverySupportedExtensionRecursivelyWithValidUnicode() throws Exception {
        Path root = repository();
        Path nested = Files.createDirectories(root.resolve("fixtures/nested"));
        List<String> expectedPaths = new ArrayList<>();

        for (int index = 0; index < SUPPORTED_EXTENSIONS.size(); index++) {
            String name = "fixture-" + index + SUPPORTED_EXTENSIONS.get(index);
            String relativePath = "fixtures/nested/" + name;
            Files.writeString(nested.resolve(name), "café 漢字 " + index, UTF_8);
            expectedPaths.add(relativePath);
        }
        Collections.sort(expectedPaths);

        List<LoadedFixture> loaded = FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures")));

        assertIterableEquals(expectedPaths, paths(loaded));
        assertEquals(SUPPORTED_EXTENSIONS.size(), loaded.size());
        assertTrue(loaded.stream().allMatch(fixture -> fixture.content().startsWith("café 漢字")));
    }

    @Test
    void ignoresUnsupportedAndUppercaseExtensions() throws Exception {
        Path root = repository();
        Path fixtures = Files.createDirectories(root.resolve("fixtures"));
        Files.writeString(fixtures.resolve("kept.txt"), "kept", UTF_8);
        Files.writeString(fixtures.resolve("ignored.TXT"), "ignored", UTF_8);
        Files.writeString(fixtures.resolve("ignored.JSON"), "ignored", UTF_8);
        Files.writeString(fixtures.resolve("ignored.md"), "ignored", UTF_8);

        List<LoadedFixture> loaded = FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures")));

        assertIterableEquals(List.of("fixtures/kept.txt"), paths(loaded));
    }

    @Test
    void deduplicatesRepeatedAndOverlappingNominations() throws Exception {
        Path root = repository();
        Path file = root.resolve("fixtures/nested/item.sql");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "select 1", UTF_8);

        List<LoadedFixture> loaded = FixtureSelector.selectAndLoad(
                root,
                List.of(
                        Path.of("fixtures"),
                        Path.of("fixtures/nested"),
                        Path.of("fixtures/nested/item.sql"),
                        Path.of("fixtures/nested/item.sql")));

        assertIterableEquals(List.of("fixtures/nested/item.sql"), paths(loaded));
    }

    @Test
    void ordersNormalizedPathsIndependentlyOfNominationOrder() throws Exception {
        Path root = repository();
        write(root, "z-last.json", "z");
        write(root, "a-first.yaml", "a");
        write(root, "middle/nested.txt", "m");

        List<Path> nominations = List.of(
                Path.of("z-last.json"), Path.of("middle"), Path.of("a-first.yaml"));
        List<LoadedFixture> forward = FixtureSelector.selectAndLoad(root, nominations);
        List<Path> reversedNominations = new ArrayList<>(nominations);
        Collections.reverse(reversedNominations);
        List<LoadedFixture> reversed = FixtureSelector.selectAndLoad(root, reversedNominations);

        List<String> expected = List.of("a-first.yaml", "middle/nested.txt", "z-last.json");
        assertIterableEquals(expected, paths(forward));
        assertIterableEquals(expected, paths(reversed));
        assertTrue(paths(forward).stream().noneMatch(path -> path.contains("\\")));
    }

    @Test
    void acceptsInternalNormalizationWithoutEscaping() throws Exception {
        Path root = repository();
        write(root, "fixtures/item.json", "ok");

        List<LoadedFixture> loaded = FixtureSelector.selectAndLoad(
                root, List.of(Path.of("fixtures/../fixtures/item.json")));

        assertIterableEquals(List.of("fixtures/item.json"), paths(loaded));
    }

    @Test
    void loadsDeterministicallyWithoutSecureDirectoryStreamsOrFileKeys() throws Exception {
        Path archive = temporaryDirectory.resolve("fallback-provider.zip");
        try (FileSystem fileSystem = FileSystems.newFileSystem(
                archive, Map.of("create", "true"))) {
            Path root = fileSystem.getPath("/");
            assertFallbackCapabilities(root);
            write(root, "fixtures/z-last.txt", "z");
            write(root, "fixtures/nested/a-first.json", "café");
            Files.write(
                    root.resolve("fixtures/ignored.TXT"),
                    new byte[] {(byte) 0xc3, (byte) 0x28});
            Path outsideNomination = root.resolve("outside/bad.txt");
            Files.createDirectories(outsideNomination.getParent());
            Files.write(outsideNomination, new byte[] {(byte) 0xc3, (byte) 0x28});

            List<LoadedFixture> loaded = FixtureSelector.selectAndLoad(
                    root,
                    List.of(
                            fileSystem.getPath("fixtures"),
                            fileSystem.getPath("fixtures/nested/a-first.json")));

            assertIterableEquals(
                    List.of("fixtures/nested/a-first.json", "fixtures/z-last.txt"),
                    paths(loaded));
            assertTrue("café".equals(loaded.getFirst().content()));
            assertTrue("z".equals(loaded.getLast().content()));
        }
    }

    @Test
    void rejectsMalformedUtf8WithoutSecureDirectoryStreamsOrFileKeys() throws Exception {
        Path archive = temporaryDirectory.resolve("fallback-invalid-utf8.zip");
        try (FileSystem fileSystem = FileSystems.newFileSystem(
                archive, Map.of("create", "true"))) {
            Path root = fileSystem.getPath("/");
            assertFallbackCapabilities(root);
            Files.write(root.resolve("bad.txt"), new byte[] {(byte) 0xc3, (byte) 0x28});

            FixtureSelectionException exception = assertThrows(
                    FixtureSelectionException.class,
                    () -> FixtureSelector.selectAndLoad(
                            root, List.of(fileSystem.getPath("bad.txt"))));

            assertEquals(INVALID_UTF8, exception.error());
            assertTrue(exception.relativePath().filter("bad.txt"::equals).isPresent());
        }
    }

    @Test
    void loadsAsciiImmediatelyBelowBoundaryThroughSecureRoute() throws Exception {
        Path root = repository();
        assumeSecureCapabilities(root);
        Path file = root.resolve("fixtures/below.txt");
        writeAsciiBytes(file, IMMEDIATELY_BELOW_LIMIT);

        List<LoadedFixture> loaded =
                FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures/below.txt")));

        assertEquals(1, loaded.size());
        assertEquals((int) IMMEDIATELY_BELOW_LIMIT, loaded.getFirst().content().length());
    }

    @Test
    void loadsAsciiAtInclusiveBoundaryThroughSecureRoute() throws Exception {
        Path root = repository();
        assumeSecureCapabilities(root);
        Path file = root.resolve("fixtures/boundary.txt");
        writeAsciiBytes(file, INCLUSIVE_LIMIT);

        List<LoadedFixture> loaded =
                FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures/boundary.txt")));

        assertEquals(1, loaded.size());
        assertEquals((int) INCLUSIVE_LIMIT, loaded.getFirst().content().length());
    }

    @Test
    void loadsMultibyteUtf8AtInclusiveBoundaryThroughSecureRoute() throws Exception {
        Path root = repository();
        assumeSecureCapabilities(root);
        Path file = root.resolve("fixtures/multibyte.txt");
        writeMultibyteBytes(file, INCLUSIVE_LIMIT);

        List<LoadedFixture> loaded =
                FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures/multibyte.txt")));

        assertEquals(1, loaded.size());
        assertEquals(
                (int) (INCLUSIVE_LIMIT / 3L + INCLUSIVE_LIMIT % 3L),
                loaded.getFirst().content().length());
    }

    @Test
    void rejectsStableInputImmediatelyAboveBoundaryThroughSecureRoute() throws Exception {
        Path root = repository();
        assumeSecureCapabilities(root);
        Path file = root.resolve("fixtures/above.txt");
        writeAsciiBytes(file, IMMEDIATELY_ABOVE_LIMIT);

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(
                        root, List.of(Path.of("fixtures/above.txt"))));

        assertEquals(UNSUPPORTED_OVERSIZED_INPUT, exception.error());
        assertTrue(exception.relativePath().filter("fixtures/above.txt"::equals).isPresent());
    }

    @Test
    void classifiesStableOversizedMalformedInputBeforeDecoding() throws Exception {
        Path root = repository();
        assumeSecureCapabilities(root);
        Path file = root.resolve("fixtures/malformed.txt");
        writeAsciiBytes(file, IMMEDIATELY_ABOVE_LIMIT);
        try (var channel = Files.newByteChannel(file, Set.of(java.nio.file.StandardOpenOption.WRITE))) {
            channel.position(IMMEDIATELY_ABOVE_LIMIT - 2L);
            channel.write(java.nio.ByteBuffer.wrap(new byte[] {(byte) 0xc3, (byte) 0x28}));
        }

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(
                        root, List.of(Path.of("fixtures/malformed.txt"))));

        assertEquals(UNSUPPORTED_OVERSIZED_INPUT, exception.error());
    }

    @Test
    void oversizedInputFailsDirectDirectoryOverlapAndWholeSelection() throws Exception {
        Path root = repository();
        assumeSecureCapabilities(root);
        write(root, "fixtures/a-valid.txt", "valid");
        writeAsciiBytes(root.resolve("fixtures/z-above.txt"), IMMEDIATELY_ABOVE_LIMIT);

        for (List<Path> nominations : List.of(
                List.of(Path.of("fixtures/z-above.txt")),
                List.of(Path.of("fixtures")),
                List.of(
                        Path.of("fixtures"),
                        Path.of("fixtures/z-above.txt"),
                        Path.of("fixtures/z-above.txt")))) {
            FixtureSelectionException exception = assertThrows(
                    FixtureSelectionException.class,
                    () -> FixtureSelector.selectAndLoad(root, nominations));
            assertEquals(UNSUPPORTED_OVERSIZED_INPUT, exception.error());
        }
    }

    @Test
    void enforcesInclusiveBoundaryThroughFallbackRoute() throws Exception {
        Path archive = temporaryDirectory.resolve("fallback-size-boundary.zip");
        try (FileSystem fileSystem = FileSystems.newFileSystem(
                archive, Map.of("create", "true"))) {
            Path root = fileSystem.getPath("/");
            assertFallbackCapabilities(root);
            writeAsciiBytes(root.resolve("below.txt"), IMMEDIATELY_BELOW_LIMIT);
            writeAsciiBytes(root.resolve("boundary.txt"), INCLUSIVE_LIMIT);
            writeAsciiBytes(root.resolve("above.txt"), IMMEDIATELY_ABOVE_LIMIT);

            assertEquals(
                    (int) IMMEDIATELY_BELOW_LIMIT,
                    FixtureSelector.selectAndLoad(
                                    root, List.of(fileSystem.getPath("below.txt")))
                            .getFirst()
                            .content()
                            .length());
            assertEquals(
                    (int) INCLUSIVE_LIMIT,
                    FixtureSelector.selectAndLoad(
                                    root, List.of(fileSystem.getPath("boundary.txt")))
                            .getFirst()
                            .content()
                            .length());

            FixtureSelectionException exception = assertThrows(
                    FixtureSelectionException.class,
                    () -> FixtureSelector.selectAndLoad(
                            root, List.of(fileSystem.getPath("above.txt"))));
            assertEquals(UNSUPPORTED_OVERSIZED_INPUT, exception.error());
        }
    }

    @Test
    void rejectsDeterministicGrowthShrinkageAndIdentityChange() throws Exception {
        for (RaceScenario scenario : List.of(
                RaceScenario.GROW,
                RaceScenario.SHRINK,
                RaceScenario.IDENTITY_CHANGE)) {
            assertRaceFails(scenario);
        }
    }

    @Test
    void rejectsInconsistentOpenedChannelSize() throws Exception {
        assertRaceFails(RaceScenario.CHANNEL_SIZE_MISMATCH);
    }

    @Test
    void rejectsIndeterminateEncodedSize() throws Exception {
        assertRaceFails(RaceScenario.INDETERMINATE_SIZE);
    }

    @Test
    void neverInspectsOutsideNominatedSubtrees() throws Exception {
        Path root = repository();
        write(root, "selected/ok.json", "ok");
        Path ignored = root.resolve("not-selected/bad.json");
        Files.createDirectories(ignored.getParent());
        Files.write(ignored, new byte[] {(byte) 0xc3, (byte) 0x28});
        createSymlink(root.resolve("not-selected/broken.txt"), Path.of("absent.txt"));

        List<LoadedFixture> loaded = FixtureSelector.selectAndLoad(root, List.of(Path.of("selected")));

        assertIterableEquals(List.of("selected/ok.json"), paths(loaded));
    }

    @Test
    void validatesRepositoryRootBeforeNominations() throws Exception {
        Path missingRoot = temporaryDirectory.resolve("missing-root");

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(missingRoot, List.of(Path.of("also-missing.txt"))));

        assertEquals(INVALID_REPOSITORY_ROOT, exception.error());
        assertTrue(exception.relativePath().isEmpty());
    }

    @Test
    void rejectsNullAndNonDirectoryRepositoryRoots() throws Exception {
        FixtureSelectionException nullRoot = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(null, List.of()));
        assertEquals(INVALID_REPOSITORY_ROOT, nullRoot.error());

        Path regularFile = temporaryDirectory.resolve("root.txt");
        Files.writeString(regularFile, "not a directory", UTF_8);
        FixtureSelectionException fileRoot = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(regularFile, List.of()));
        assertEquals(INVALID_REPOSITORY_ROOT, fileRoot.error());
    }

    @Test
    void rejectsSymbolicLinkRepositoryRoot() throws Exception {
        Path actualRoot = repository();
        Path linkedRoot = temporaryDirectory.resolve("linked-root");
        createSymlink(linkedRoot, actualRoot);

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(linkedRoot, List.of(Path.of("fixture.txt"))));

        assertEquals(INVALID_REPOSITORY_ROOT, exception.error());
    }

    @Test
    void rejectsNullAbsoluteAndEscapingNominations() throws Exception {
        Path root = repository();

        FixtureSelectionException nullList = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, null));
        assertEquals(INVALID_NOMINATION, nullList.error());

        FixtureSelectionException nullElement = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, Arrays.asList((Path) null)));
        assertEquals(INVALID_NOMINATION, nullElement.error());

        FixtureSelectionException absolute = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, List.of(root.resolve("fixture.txt"))));
        assertEquals(INVALID_NOMINATION, absolute.error());
        assertTrue(absolute.relativePath().isEmpty());

        FixtureSelectionException escaping = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, List.of(Path.of("..", "outside.txt"))));
        assertEquals(INVALID_NOMINATION, escaping.error());
        assertTrue(escaping.relativePath().isEmpty());
    }

    @Test
    void missingNominationFailsEvenAlongsideValidInput() throws Exception {
        Path root = repository();
        write(root, "valid.txt", "valid");

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(
                        root, List.of(Path.of("valid.txt"), Path.of("missing.txt"))));

        assertEquals(MISSING_NOMINATION, exception.error());
        assertTrue(exception.relativePath().filter("missing.txt"::equals).isPresent());
    }

    @Test
    void rejectsNominationBelowRegularFile() throws Exception {
        Path root = repository();
        write(root, "fixture.txt", "valid");

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, List.of(Path.of("fixture.txt", "child.json"))));

        assertEquals(INVALID_NOMINATION, exception.error());
    }

    @Test
    void failsWhenNoSupportedFileIsSelected() throws Exception {
        Path root = repository();
        write(root, "fixtures/ignored.md", "ignored");
        write(root, "fixtures/ignored.JSON", "ignored");

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures"))));

        assertEquals(ZERO_SELECTED_FILES, exception.error());
        assertTrue(exception.relativePath().isEmpty());
    }

    @Test
    void rejectsMalformedUtf8WithoutReplacement() throws Exception {
        Path root = repository();
        Path malformed = root.resolve("fixtures/bad.txt");
        Files.createDirectories(malformed.getParent());
        Files.write(malformed, new byte[] {(byte) 0xc3, (byte) 0x28});

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures"))));

        assertEquals(INVALID_UTF8, exception.error());
        assertTrue(exception.relativePath().filter("fixtures/bad.txt"::equals).isPresent());
    }

    @Test
    void rejectsUnreadableInputOnPosix() throws Exception {
        Path root = repository();
        Path unreadable = root.resolve("fixtures/private.txt");
        Files.createDirectories(unreadable.getParent());
        Files.writeString(unreadable, "synthetic", UTF_8);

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

            FixtureSelectionException exception = assertThrows(
                    FixtureSelectionException.class,
                    () -> FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures/private.txt"))));
            assertEquals(UNREADABLE_INPUT, exception.error());
        } finally {
            Files.setPosixFilePermissions(unreadable, original);
        }
    }

    @Test
    void rejectsOutwardSymlinkDiscoveredDuringTraversal() throws Exception {
        Path root = repository();
        Path outside = temporaryDirectory.resolve("outside.txt");
        Files.writeString(outside, "outside", UTF_8);
        Path link = root.resolve("fixtures/outside.txt");
        Files.createDirectories(link.getParent());
        createSymlink(link, outside);

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures"))));

        assertEquals(ESCAPING_SYMLINK, exception.error());
        assertTrue(exception.relativePath().filter("fixtures/outside.txt"::equals).isPresent());
    }

    @Test
    void rejectsInRepositorySymlinkWithoutFollowingIt() throws Exception {
        Path root = repository();
        write(root, "target.txt", "target");
        createSymlink(root.resolve("linked.txt"), Path.of("target.txt"));

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, List.of(Path.of("linked.txt"))));

        assertEquals(UNSUPPORTED_SYMLINK, exception.error());
        assertTrue(exception.relativePath().filter("linked.txt"::equals).isPresent());
    }

    @Test
    void rejectsBrokenSymlinkAsIncompleteInput() throws Exception {
        Path root = repository();
        createSymlink(root.resolve("broken.txt"), Path.of("absent.txt"));

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, List.of(Path.of("broken.txt"))));

        assertEquals(INCOMPLETE_IO, exception.error());
        assertTrue(exception.relativePath().filter("broken.txt"::equals).isPresent());
    }

    @Test
    void rejectsSymlinkInNominationPrefix() throws Exception {
        Path root = repository();
        Path outside = Files.createDirectories(temporaryDirectory.resolve("outside-directory"));
        Files.writeString(outside.resolve("item.txt"), "outside", UTF_8);
        createSymlink(root.resolve("linked-directory"), outside);

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(
                        root, List.of(Path.of("linked-directory", "item.txt"))));

        assertEquals(ESCAPING_SYMLINK, exception.error());
        assertTrue(exception.relativePath().filter("linked-directory"::equals).isPresent());
    }

    @Test
    void returnsNoPartialListWhenAnySelectedFileFails() throws Exception {
        Path root = repository();
        write(root, "fixtures/a-valid.txt", "valid");
        Path invalid = root.resolve("fixtures/z-invalid.txt");
        Files.write(invalid, new byte[] {(byte) 0xc3, (byte) 0x28});

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures"))));

        assertEquals(INVALID_UTF8, exception.error());
        assertTrue(exception.relativePath().filter("fixtures/z-invalid.txt"::equals).isPresent());
    }

    private Path repository() throws IOException {
        return Files.createDirectory(temporaryDirectory.resolve("repository"));
    }

    private void assertRaceFails(RaceScenario scenario) throws Exception {
        Path root = Files.createDirectory(
                temporaryDirectory.resolve("provider-" + scenario.ordinal()));
        Path file = write(root, "fixture.txt", "synthetic fixture");
        try (RaceFileSystem fileSystem = new RaceFileSystem(file, scenario)) {
            Path wrappedRoot = fileSystem.wrap(root);
            assertProviderUsesFallback(wrappedRoot);

            FixtureSelectionException exception = assertThrows(
                    FixtureSelectionException.class,
                    () -> FixtureSelector.selectAndLoad(
                            wrappedRoot, List.of(fileSystem.getPath("fixture.txt"))));

            assertEquals(INCOMPLETE_IO, exception.error());
            assertTrue(exception.relativePath().filter("fixture.txt"::equals).isPresent());
        }
    }

    static FixtureSelectionException triggerIdentityRace(Path root) throws Exception {
        Path file = write(root, "fixture.txt", "synthetic fixture");
        try (RaceFileSystem fileSystem =
                new RaceFileSystem(file, RaceScenario.IDENTITY_CHANGE)) {
            try {
                FixtureSelector.selectAndLoad(
                        fileSystem.wrap(root), List.of(fileSystem.getPath("fixture.txt")));
            } catch (FixtureSelectionException exception) {
                return exception;
            }
        }
        throw new AssertionError();
    }

    private static Path write(Path root, String relativePath, String content) throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, UTF_8);
    }

    private static void writeAsciiBytes(Path file, long byteCount) throws IOException {
        Files.createDirectories(file.getParent());
        byte[] buffer = new byte[8192];
        Arrays.fill(buffer, (byte) 'x');
        try (OutputStream output = Files.newOutputStream(file)) {
            writeBounded(output, buffer, byteCount);
        }
    }

    private static void writeMultibyteBytes(Path file, long byteCount) throws IOException {
        Files.createDirectories(file.getParent());
        byte[] buffer = new byte[8190];
        for (int index = 0; index < buffer.length; index += 3) {
            buffer[index] = (byte) 0xe2;
            buffer[index + 1] = (byte) 0x82;
            buffer[index + 2] = (byte) 0xac;
        }
        long multibyteCount = byteCount - byteCount % 3L;
        try (OutputStream output = Files.newOutputStream(file)) {
            writeBounded(output, buffer, multibyteCount);
            for (long remaining = byteCount - multibyteCount; remaining > 0L; remaining--) {
                output.write('x');
            }
        }
    }

    private static void writeBounded(OutputStream output, byte[] buffer, long byteCount)
            throws IOException {
        long remaining = byteCount;
        while (remaining > 0L) {
            int count = (int) Math.min((long) buffer.length, remaining);
            output.write(buffer, 0, count);
            remaining -= count;
        }
    }

    private static List<String> paths(List<LoadedFixture> fixtures) {
        return fixtures.stream().map(LoadedFixture::relativePath).toList();
    }

    private static void assertFallbackCapabilities(Path root) throws IOException {
        BasicFileAttributes attributes = Files.readAttributes(
                root, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        assertTrue(attributes.fileKey() == null);
        try (DirectoryStream<Path> directory = Files.newDirectoryStream(root)) {
            assertFalse(directory instanceof SecureDirectoryStream<?>);
        }
    }

    private static void assumeSecureCapabilities(Path root) throws IOException {
        try (DirectoryStream<Path> directory = Files.newDirectoryStream(root)) {
            assumeTrue(directory instanceof SecureDirectoryStream<?>);
        }
    }

    private static void assertProviderUsesFallback(Path root) throws IOException {
        try (DirectoryStream<Path> directory = Files.newDirectoryStream(root)) {
            assertFalse(directory instanceof SecureDirectoryStream<?>);
        }
    }

    private static void createSymlink(Path link, Path target) {
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }
    }

    private enum RaceScenario {
        GROW,
        SHRINK,
        IDENTITY_CHANGE,
        CHANNEL_SIZE_MISMATCH,
        INDETERMINATE_SIZE
    }

    private record SyntheticIdentity(boolean changed) {}

    private static final class RaceFileSystem extends FileSystem {
        private final FileSystem delegate;
        private final RaceFileSystemProvider provider;
        private boolean open = true;

        private RaceFileSystem(Path target, RaceScenario scenario) {
            delegate = target.getFileSystem();
            provider = new RaceFileSystemProvider(this, target, scenario);
        }

        private Path wrap(Path path) {
            return new RacePath(this, path);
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
            return path -> matcher.matches(RacePath.unwrap(path));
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

    private static final class RaceFileSystemProvider extends FileSystemProvider {
        private final RaceFileSystem fileSystem;
        private final FileSystemProvider delegate;
        private final Path target;
        private final RaceScenario scenario;
        private final AtomicBoolean triggered = new AtomicBoolean();

        private RaceFileSystemProvider(
                RaceFileSystem fileSystem, Path target, RaceScenario scenario) {
            this.fileSystem = fileSystem;
            this.delegate = target.getFileSystem().provider();
            this.target = target.toAbsolutePath().normalize();
            this.scenario = scenario;
        }

        @Override
        public String getScheme() {
            return "fixtureguard-race";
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
            Path unwrapped = RacePath.unwrap(path);
            SeekableByteChannel channel =
                    delegate.newByteChannel(unwrapped, options, attributes);
            if (isTarget(unwrapped)) {
                return new RaceChannel(channel, target, scenario, triggered);
            }
            return channel;
        }

        @Override
        public DirectoryStream<Path> newDirectoryStream(
                Path directory, DirectoryStream.Filter<? super Path> filter)
                throws IOException {
            DirectoryStream<Path> opened = delegate.newDirectoryStream(
                    RacePath.unwrap(directory), entry -> filter.accept(fileSystem.wrap(entry)));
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

                        @Override
                        public void remove() {
                            iterator.remove();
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
            delegate.createDirectory(RacePath.unwrap(directory), attributes);
        }

        @Override
        public void delete(Path path) throws IOException {
            delegate.delete(RacePath.unwrap(path));
        }

        @Override
        public void copy(Path source, Path target, CopyOption... options) throws IOException {
            delegate.copy(RacePath.unwrap(source), RacePath.unwrap(target), options);
        }

        @Override
        public void move(Path source, Path target, CopyOption... options) throws IOException {
            delegate.move(RacePath.unwrap(source), RacePath.unwrap(target), options);
        }

        @Override
        public boolean isSameFile(Path first, Path second) throws IOException {
            return delegate.isSameFile(RacePath.unwrap(first), RacePath.unwrap(second));
        }

        @Override
        public boolean isHidden(Path path) throws IOException {
            return delegate.isHidden(RacePath.unwrap(path));
        }

        @Override
        public FileStore getFileStore(Path path) throws IOException {
            return delegate.getFileStore(RacePath.unwrap(path));
        }

        @Override
        public void checkAccess(Path path, AccessMode... modes) throws IOException {
            delegate.checkAccess(RacePath.unwrap(path), modes);
        }

        @Override
        public <V extends FileAttributeView> V getFileAttributeView(
                Path path, Class<V> type, LinkOption... options) {
            return delegate.getFileAttributeView(RacePath.unwrap(path), type, options);
        }

        @Override
        public <A extends BasicFileAttributes> A readAttributes(
                Path path, Class<A> type, LinkOption... options) throws IOException {
            A attributes = delegate.readAttributes(RacePath.unwrap(path), type, options);
            if (type == BasicFileAttributes.class && isTarget(RacePath.unwrap(path))) {
                BasicFileAttributes controlled = new ControlledBasicFileAttributes(
                        attributes,
                        scenario == RaceScenario.INDETERMINATE_SIZE ? -1L : attributes.size(),
                        scenario == RaceScenario.IDENTITY_CHANGE
                                ? new SyntheticIdentity(triggered.get())
                                : attributes.fileKey());
                return type.cast(controlled);
            }
            return attributes;
        }

        @Override
        public Map<String, Object> readAttributes(
                Path path, String attributes, LinkOption... options) throws IOException {
            return delegate.readAttributes(RacePath.unwrap(path), attributes, options);
        }

        @Override
        public void setAttribute(
                Path path, String attribute, Object value, LinkOption... options)
                throws IOException {
            delegate.setAttribute(RacePath.unwrap(path), attribute, value, options);
        }

        @Override
        public Path readSymbolicLink(Path link) throws IOException {
            return fileSystem.wrap(delegate.readSymbolicLink(RacePath.unwrap(link)));
        }

        private boolean isTarget(Path path) {
            return path.toAbsolutePath().normalize().equals(target);
        }
    }

    private static final class RacePath implements Path {
        private final RaceFileSystem fileSystem;
        private final Path delegate;

        private RacePath(RaceFileSystem fileSystem, Path delegate) {
            this.fileSystem = fileSystem;
            this.delegate = delegate;
        }

        private static Path unwrap(Path path) {
            if (!(path instanceof RacePath racePath)) {
                throw new ProviderMismatchException();
            }
            return racePath.delegate;
        }

        private Path compatible(Path path) {
            if (path instanceof RacePath racePath) {
                if (racePath.fileSystem != fileSystem) {
                    throw new ProviderMismatchException();
                }
                return racePath.delegate;
            }
            return delegate.getFileSystem().getPath(path.toString());
        }

        private Path wrap(Path path) {
            return path == null ? null : fileSystem.wrap(path);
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

                @Override
                public void remove() {
                    iterator.remove();
                }
            };
        }

        @Override
        public int compareTo(Path other) {
            return delegate.compareTo(compatible(other));
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof RacePath racePath
                    && racePath.fileSystem == fileSystem
                    && delegate.equals(racePath.delegate);
        }

        @Override
        public int hashCode() {
            return 31 * System.identityHashCode(fileSystem) + delegate.hashCode();
        }

        @Override
        public String toString() {
            return delegate.toString();
        }
    }

    private static final class RaceChannel implements SeekableByteChannel {
        private final SeekableByteChannel delegate;
        private final Path target;
        private final RaceScenario scenario;
        private final AtomicBoolean triggered;

        private RaceChannel(
                SeekableByteChannel delegate,
                Path target,
                RaceScenario scenario,
                AtomicBoolean triggered) {
            this.delegate = delegate;
            this.target = target;
            this.scenario = scenario;
            this.triggered = triggered;
        }

        @Override
        public int read(ByteBuffer destination) throws IOException {
            trigger();
            return delegate.read(destination);
        }

        @Override
        public int write(ByteBuffer source) throws IOException {
            return delegate.write(source);
        }

        @Override
        public long position() throws IOException {
            return delegate.position();
        }

        @Override
        public SeekableByteChannel position(long newPosition) throws IOException {
            delegate.position(newPosition);
            return this;
        }

        @Override
        public long size() throws IOException {
            long size = delegate.size();
            return scenario == RaceScenario.CHANNEL_SIZE_MISMATCH ? size + 1L : size;
        }

        @Override
        public SeekableByteChannel truncate(long size) throws IOException {
            delegate.truncate(size);
            return this;
        }

        @Override
        public boolean isOpen() {
            return delegate.isOpen();
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }

        private void trigger() throws IOException {
            if (!triggered.compareAndSet(false, true)) {
                return;
            }
            if (scenario == RaceScenario.GROW) {
                Files.write(
                        target,
                        new byte[] {'x'},
                        java.nio.file.StandardOpenOption.APPEND);
            } else if (scenario == RaceScenario.SHRINK) {
                try (SeekableByteChannel mutation = Files.newByteChannel(
                        target, Set.of(java.nio.file.StandardOpenOption.WRITE))) {
                    mutation.truncate(Math.max(0L, mutation.size() - 1L));
                }
            }
        }
    }

    private static final class ControlledBasicFileAttributes
            implements BasicFileAttributes {
        private final BasicFileAttributes delegate;
        private final long size;
        private final Object fileKey;

        private ControlledBasicFileAttributes(
                BasicFileAttributes delegate, long size, Object fileKey) {
            this.delegate = delegate;
            this.size = size;
            this.fileKey = fileKey;
        }

        @Override
        public FileTime lastModifiedTime() {
            return delegate.lastModifiedTime();
        }

        @Override
        public FileTime lastAccessTime() {
            return delegate.lastAccessTime();
        }

        @Override
        public FileTime creationTime() {
            return delegate.creationTime();
        }

        @Override
        public boolean isRegularFile() {
            return delegate.isRegularFile();
        }

        @Override
        public boolean isDirectory() {
            return delegate.isDirectory();
        }

        @Override
        public boolean isSymbolicLink() {
            return delegate.isSymbolicLink();
        }

        @Override
        public boolean isOther() {
            return delegate.isOther();
        }

        @Override
        public long size() {
            return size;
        }

        @Override
        public Object fileKey() {
            return fileKey;
        }
    }
}
