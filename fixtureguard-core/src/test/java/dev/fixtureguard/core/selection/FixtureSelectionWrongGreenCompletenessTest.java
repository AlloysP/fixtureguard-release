package dev.fixtureguard.core.selection;

import static dev.fixtureguard.core.selection.FixtureSelectionError.DIRECT_CONTROL_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ESCAPING_CONTROL_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ESCAPING_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_IO;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONFIGURATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_ENCODING;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_LOCATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_YAML;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_REPOSITORY_ROOT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_WAIVER;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.NONREGULAR_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNREADABLE_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNREADABLE_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_CONTROL_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ZERO_SELECTED_FILES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.WRITE;
import static java.util.Map.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.fixtureguard.core.detector.ExplicitFixtureBatchOrchestrator;
import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.report.CanonicalReportV1;
import dev.fixtureguard.core.report.CanonicalReportV1JsonRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1SarifRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1TextRenderer;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiverEvaluator;
import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.AccessMode;
import java.nio.file.AccessDeniedException;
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
import java.nio.file.SecureDirectoryStream;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.FileAttributeView;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.UserPrincipalLookupService;
import java.nio.file.spi.FileSystemProvider;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class FixtureSelectionWrongGreenCompletenessTest {
    private static final int OVERSIZED_CONTROL_BYTES = 1_048_577;
    private static final long OVERSIZED_FIXTURE_LAST_BYTE = 8_388_608L;
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2030-01-01");
    private static final String SAFE_FINGERPRINT = "fgfp1:" + "4".repeat(64);

    @TempDir
    Path temporaryDirectory;

    private DeterministicFileSystem deterministicFileSystem;

    @Test
    void vectorKeysExactlyEqualClosedFixtureSelectionErrorInventory() {
        Map<FixtureSelectionError, WrongGreenVector> vectors = vectors();

        assertEquals(23, FixtureSelectionError.values().length);
        assertEquals(23, vectors.size());
        assertEquals(EnumSet.allOf(FixtureSelectionError.class), vectors.keySet());
    }

    @Test
    void everyProductionVectorFailsBeforeAnyCompleteOrDownstreamResult()
            throws Exception {
        Map<FixtureSelectionError, WrongGreenVector> vectors = vectors();

        for (FixtureSelectionError error : FixtureSelectionError.values()) {
            WrongGreenVector vector = vectors.get(error);
            AtomicReference<ResolvedFixtureSelection> selection = new AtomicReference<>();
            AtomicReference<CanonicalReportV1> report = new AtomicReference<>();
            AtomicReference<byte[]> textBytes = new AtomicReference<>();
            AtomicReference<byte[]> jsonBytes = new AtomicReference<>();
            AtomicReference<byte[]> sarifBytes = new AtomicReference<>();
            AtomicInteger detectorCalls = new AtomicInteger();
            AtomicInteger waiverCalls = new AtomicInteger();
            AtomicInteger reportCalls = new AtomicInteger();
            AtomicInteger rendererCalls = new AtomicInteger();

            FixtureSelectionException failure = assertThrows(
                    FixtureSelectionException.class,
                    () -> {
                        ResolvedFixtureSelection resolved = vector.selection().select();
                        selection.set(resolved);

                        detectorCalls.incrementAndGet();
                        List<SafeFinding> findings =
                                ExplicitFixtureBatchOrchestrator.createFindings(
                                        resolved.fixtures(), resolved.detectorIds());
                        waiverCalls.incrementAndGet();
                        List<EvaluatedFinding> evaluated =
                                ExactFingerprintWaiverEvaluator.evaluate(
                                        findings, resolved.waivers(), REFERENCE_DATE);
                        reportCalls.incrementAndGet();
                        CanonicalReportV1 completeReport =
                                CanonicalReportV1.create(evaluated);
                        report.set(completeReport);

                        rendererCalls.incrementAndGet();
                        textBytes.set(CanonicalReportV1TextRenderer.render(completeReport));
                        rendererCalls.incrementAndGet();
                        jsonBytes.set(CanonicalReportV1JsonRenderer.render(completeReport));
                        rendererCalls.incrementAndGet();
                        sarifBytes.set(CanonicalReportV1SarifRenderer.render(completeReport));
                    },
                    error.name());

            assertEquals(error, failure.error(), error.name());
            assertEquals(vector.expectedPath(), failure.relativePath(), error.name());
            assertEquals(
                    expectedMessage(error, vector.expectedPath()),
                    failure.getMessage(),
                    error.name());
            assertNull(failure.getCause(), error.name());
            assertEquals(0, failure.getSuppressed().length, error.name());
            assertNull(selection.get(), error.name());
            assertNull(report.get(), error.name());
            assertNull(textBytes.get(), error.name());
            assertNull(jsonBytes.get(), error.name());
            assertNull(sarifBytes.get(), error.name());
            assertEquals(0, detectorCalls.get(), error.name());
            assertEquals(0, waiverCalls.get(), error.name());
            assertEquals(0, reportCalls.get(), error.name());
            assertEquals(0, rendererCalls.get(), error.name());
        }
    }

    private Map<FixtureSelectionError, WrongGreenVector> vectors() {
        return Map.ofEntries(
                entry(
                        INVALID_CONTROL_LOCATION,
                        vector(null, () -> ResolvedFixtureSelector.resolveAndLoad(null))),
                entry(
                        MISSING_CONTROL_INPUT,
                        vector("missing.yml", this::missingControlInput)),
                entry(
                        UNREADABLE_CONTROL_INPUT,
                        vector("fixtureguard.yml", this::unreadableControlInput)),
                entry(
                        NONREGULAR_CONTROL_INPUT,
                        vector("fixtureguard.yml", this::nonregularControlInput)),
                entry(
                        UNSUPPORTED_CONTROL_SYMLINK,
                        vector("fixtureguard.yml", this::unsupportedControlSymlink)),
                entry(
                        ESCAPING_CONTROL_SYMLINK,
                        vector("fixtureguard.yml", this::escapingControlSymlink)),
                entry(
                        UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                        vector("fixtureguard.yml", this::oversizedControlInput)),
                entry(
                        INVALID_CONTROL_ENCODING,
                        vector(null, this::invalidControlEncoding)),
                entry(INVALID_CONTROL_YAML, vector(null, this::invalidControlYaml)),
                entry(INVALID_CONFIGURATION, vector(null, this::invalidConfiguration)),
                entry(INVALID_WAIVER, vector(null, this::invalidWaiver)),
                entry(
                        INCOMPLETE_CONTROL_INPUT,
                        vector("fixtureguard.yml", this::incompleteControlInput)),
                entry(
                        DIRECT_CONTROL_NOMINATION,
                        vector("fixtureguard.yml", this::directControlNomination)),
                entry(
                        INVALID_REPOSITORY_ROOT,
                        vector(null, () -> explicitSelection(null, List.of()))),
                entry(
                        INVALID_NOMINATION,
                        vector("fixture.txt/child.json", this::invalidNomination)),
                entry(
                        MISSING_NOMINATION,
                        vector("missing.txt", this::missingNomination)),
                entry(
                        UNREADABLE_INPUT,
                        vector("fixture.txt", this::unreadableInput)),
                entry(
                        UNSUPPORTED_SYMLINK,
                        vector("linked.txt", this::unsupportedSymlink)),
                entry(
                        ESCAPING_SYMLINK,
                        vector("linked.txt", this::escapingSymlink)),
                entry(INVALID_UTF8, vector("fixture.txt", this::invalidUtf8)),
                entry(
                        UNSUPPORTED_OVERSIZED_INPUT,
                        vector("fixture.txt", this::oversizedInput)),
                entry(ZERO_SELECTED_FILES, vector(null, this::zeroSelectedFiles)),
                entry(INCOMPLETE_IO, vector("fixture.txt", this::incompleteIo)));
    }

    private ResolvedFixtureSelection missingControlInput() throws Exception {
        Path root = repository("missing-control");
        return resolve(root.resolve("missing.yml"), root, Fault.NONE);
    }

    private ResolvedFixtureSelection unreadableControlInput() throws Exception {
        Path root = repository("unreadable-control");
        Path configuration = writeConfiguration(root, "fixture.txt", null);
        write(root, "fixture.txt", "synthetic fixture");
        return resolve(configuration, root, Fault.CONTROL_ACCESS_DENIED);
    }

    private ResolvedFixtureSelection nonregularControlInput() throws Exception {
        Path root = repository("nonregular-control");
        Path configuration = Files.createDirectory(root.resolve("fixtureguard.yml"));
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection unsupportedControlSymlink() throws Exception {
        Path root = repository("unsupported-control-symlink");
        write(root, "real.yml", configuration("fixture.txt", null));
        write(root, "fixture.txt", "synthetic fixture");
        Path configuration = root.resolve("fixtureguard.yml");
        createVirtualSymbolicLink(configuration, Path.of("real.yml"));
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection escapingControlSymlink() throws Exception {
        Path outside = write(
                deterministicWorkspace(),
                "outside-control.yml",
                configuration("fixture.txt", null));
        Path root = repository("escaping-control-symlink");
        Path configuration = root.resolve("fixtureguard.yml");
        createVirtualSymbolicLink(configuration, outside);
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection oversizedControlInput() throws Exception {
        Path root = repository("oversized-control");
        Path configuration = Files.write(
                root.resolve("fixtureguard.yml"), new byte[OVERSIZED_CONTROL_BYTES]);
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection invalidControlEncoding() throws Exception {
        Path root = repository("invalid-control-encoding");
        Path configuration = Files.write(
                root.resolve("fixtureguard.yml"), new byte[] {(byte) 0xc3});
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection invalidControlYaml() throws Exception {
        Path root = repository("invalid-control-yaml");
        Path configuration = write(root, "fixtureguard.yml", "schema: [");
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection invalidConfiguration() throws Exception {
        Path root = repository("invalid-configuration");
        Path configuration = write(
                root,
                "fixtureguard.yml",
                """
                schema: fixtureguard.config.v1
                paths: ["fixture.txt"]
                detectors: ["unsupported"]
                """);
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection invalidWaiver() throws Exception {
        Path root = repository("invalid-waiver");
        Path configuration = writeConfiguration(root, "fixture.txt", "waiver.yml");
        write(root, "fixture.txt", "synthetic fixture");
        write(
                root,
                "waiver.yml",
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "   "
                    expiry: "2030-12-31"
                """.formatted(SAFE_FINGERPRINT));
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection incompleteControlInput() throws Exception {
        Path root = repository("incomplete-control");
        Path configuration = writeConfiguration(root, "fixture.txt", null);
        write(root, "fixture.txt", "synthetic fixture");
        return resolve(configuration, root, Fault.CONTROL_OPEN_NULL);
    }

    private ResolvedFixtureSelection directControlNomination() throws Exception {
        Path root = repository("direct-control-nomination");
        Path configuration = writeConfiguration(root, "fixtureguard.yml", null);
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection invalidNomination() throws Exception {
        Path root = repository("invalid-nomination");
        Path configuration =
                writeConfiguration(root, "fixture.txt/child.json", null);
        write(root, "fixture.txt", "synthetic fixture");
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection missingNomination() throws Exception {
        Path root = repository("missing-nomination");
        Path configuration = writeConfiguration(root, "missing.txt", null);
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection unreadableInput() throws Exception {
        Path root = repository("unreadable-input");
        Path configuration = writeConfiguration(root, "fixture.txt", null);
        write(root, "fixture.txt", "synthetic fixture");
        return resolve(configuration, root, Fault.FIXTURE_ACCESS_DENIED);
    }

    private ResolvedFixtureSelection unsupportedSymlink() throws Exception {
        Path root = repository("unsupported-symlink");
        Path configuration = writeConfiguration(root, "linked.txt", null);
        write(root, "target.txt", "synthetic fixture");
        createVirtualSymbolicLink(root.resolve("linked.txt"), Path.of("target.txt"));
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection escapingSymlink() throws Exception {
        Path outside = write(
                deterministicWorkspace(),
                "outside-fixture.txt",
                "synthetic outside fixture");
        Path root = repository("escaping-symlink");
        Path configuration = writeConfiguration(root, "linked.txt", null);
        createVirtualSymbolicLink(root.resolve("linked.txt"), outside);
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection invalidUtf8() throws Exception {
        Path root = repository("invalid-utf8");
        Path configuration = writeConfiguration(root, "fixture.txt", null);
        Files.write(root.resolve("fixture.txt"), new byte[] {(byte) 0xc3});
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection oversizedInput() throws Exception {
        Path root = repository("oversized-input");
        Path configuration = writeConfiguration(root, "fixture.txt", null);
        try (SeekableByteChannel channel = Files.newByteChannel(
                root.resolve("fixture.txt"), Set.of(CREATE_NEW, WRITE))) {
            channel.position(OVERSIZED_FIXTURE_LAST_BYTE);
            channel.write(ByteBuffer.wrap(new byte[] {'x'}));
        }
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection zeroSelectedFiles() throws Exception {
        Path root = repository("zero-selected-files");
        Path configuration = writeConfiguration(root, ".", null);
        return resolve(configuration, root, Fault.NONE);
    }

    private ResolvedFixtureSelection incompleteIo() throws Exception {
        Path root = repository("incomplete-io");
        Path configuration = writeConfiguration(root, "fixture.txt", null);
        write(root, "fixture.txt", "synthetic fixture");
        return resolve(configuration, root, Fault.FIXTURE_OBSERVATION_NULL);
    }

    private ResolvedFixtureSelection resolve(
            Path configuration, Path root, Fault fault) throws Exception {
        return ResolvedFixtureSelector.resolveAndLoad(
                configuration, new DeterministicResolutionHook(root, fault));
    }

    private static ResolvedFixtureSelection explicitSelection(
            Path root, List<Path> nominations) throws FixtureSelectionException {
        return new ResolvedFixtureSelection(
                Set.of("email"),
                List.of(),
                FixtureSelector.selectAndLoad(root, nominations));
    }

    private Path repository(String name) throws IOException {
        Path created = Files.createDirectory(temporaryDirectory.resolve(name));
        return deterministicFileSystem().wrap(created);
    }

    private Path deterministicWorkspace() {
        return deterministicFileSystem().wrap(temporaryDirectory);
    }

    private DeterministicFileSystem deterministicFileSystem() {
        if (deterministicFileSystem == null) {
            deterministicFileSystem = new DeterministicFileSystem(temporaryDirectory.getFileSystem());
        }
        return deterministicFileSystem;
    }

    private static Path writeConfiguration(
            Path root, String nomination, String waiverFile) throws IOException {
        return write(root, "fixtureguard.yml", configuration(nomination, waiverFile));
    }

    private static String configuration(String nomination, String waiverFile) {
        return """
                schema: fixtureguard.config.v1
                paths: ["%s"]
                %s
                """.formatted(
                        nomination,
                        waiverFile == null ? "" : "waiverFile: \"" + waiverFile + "\"");
    }

    private static Path write(Path root, String relative, String content)
            throws IOException {
        Path path = root.resolve(relative);
        Files.createDirectories(path.getParent());
        return Files.writeString(path, content, UTF_8);
    }

    private static void createVirtualSymbolicLink(Path link, Path target)
            throws IOException {
        FileSystemProvider provider = link.getFileSystem().provider();
        if (!(provider instanceof DeterministicFileSystemProvider deterministicProvider)) {
            throw new AssertionError("mandatory vector did not use the deterministic provider");
        }
        deterministicProvider.createSymbolicLink(link, target);
    }

    private static WrongGreenVector vector(
            String expectedPath, SelectionOperation operation) {
        return new WrongGreenVector(Optional.ofNullable(expectedPath), operation);
    }

    private static String expectedMessage(
            FixtureSelectionError error, Optional<String> expectedPath) {
        return expectedPath.map(path -> error.name() + " at " + path)
                .orElseGet(error::name);
    }

    private record WrongGreenVector(
            Optional<String> expectedPath, SelectionOperation selection) {}

    @FunctionalInterface
    private interface SelectionOperation {
        ResolvedFixtureSelection select() throws Exception;
    }

    private enum Fault {
        NONE,
        CONTROL_ACCESS_DENIED,
        CONTROL_OPEN_NULL,
        FIXTURE_ACCESS_DENIED,
        FIXTURE_OBSERVATION_NULL
    }

    private static final class DeterministicResolutionHook implements ResolutionHook {
        private final Path root;
        private final Fault fault;

        private DeterministicResolutionHook(Path root, Fault fault) {
            this.root = root.toAbsolutePath().normalize();
            this.fault = fault;
        }

        @Override
        public DirectoryStream<Path> openRoot(Path openedRoot) throws IOException {
            if (!root.equals(openedRoot)) {
                throw new AssertionError("unexpected synthetic root");
            }
            Path denied = fault == Fault.FIXTURE_ACCESS_DENIED
                    ? root.resolve("fixture.txt")
                    : null;
            return new DeterministicSecureDirectoryStream(root, denied);
        }

        @Override
        public SeekableByteChannel openControl(
                SecureDirectoryStream<Path> directory,
                Path name,
                Set<? extends OpenOption> options)
                throws IOException {
            if (fault == Fault.CONTROL_ACCESS_DENIED) {
                throw new AccessDeniedException("synthetic-control");
            }
            if (fault == Fault.CONTROL_OPEN_NULL) {
                return null;
            }
            return directory.newByteChannel(name, options);
        }

        @Override
        public BasicFileAttributes observed(
                ResolutionCheckpoint checkpoint,
                String safePath,
                BasicFileAttributes attributes) {
            if (fault == Fault.FIXTURE_OBSERVATION_NULL
                    && checkpoint
                            == ResolutionCheckpoint.SELECTION_BEFORE_DIRECT_CLASSIFICATION
                    && "fixture.txt".equals(safePath)) {
                return null;
            }
            return attributes;
        }
    }

    /**
     * Wraps ordinary temporary storage with deterministic identities and virtual symbolic links.
     * Mandatory wrong-green evidence therefore exercises the production {@link Files} calls
     * without depending on the host provider's file-key, secure-stream, or symlink support.
     */
    private static final class DeterministicFileSystem extends FileSystem {
        private final FileSystem delegate;
        private final DeterministicFileSystemProvider provider;
        private boolean open = true;

        private DeterministicFileSystem(FileSystem delegate) {
            this.delegate = delegate;
            this.provider = new DeterministicFileSystemProvider(this, delegate.provider());
        }

        private Path wrap(Path path) {
            if (path instanceof DeterministicPath deterministicPath) {
                if (deterministicPath.fileSystem != this) {
                    throw new ProviderMismatchException();
                }
                return deterministicPath;
            }
            if (path.getFileSystem() != delegate) {
                throw new ProviderMismatchException();
            }
            return new DeterministicPath(this, path);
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
            return path -> matcher.matches(DeterministicPath.unwrap(this, path));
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

    private static final class DeterministicFileSystemProvider extends FileSystemProvider {
        private final DeterministicFileSystem fileSystem;
        private final FileSystemProvider delegate;
        private final Map<Path, VirtualSymbolicLink> symbolicLinks = new HashMap<>();
        private final Map<Path, SyntheticIdentity> identities = new HashMap<>();

        private DeterministicFileSystemProvider(
                DeterministicFileSystem fileSystem, FileSystemProvider delegate) {
            this.fileSystem = fileSystem;
            this.delegate = delegate;
        }

        @Override
        public String getScheme() {
            return "fixtureguard-wrong-green";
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
            return delegate.newByteChannel(unwrap(path), options, attributes);
        }

        @Override
        public DirectoryStream<Path> newDirectoryStream(
                Path directory, DirectoryStream.Filter<? super Path> filter)
                throws IOException {
            List<Path> accepted = new ArrayList<>();
            try (DirectoryStream<Path> opened = delegate.newDirectoryStream(
                    unwrap(directory), ignored -> true)) {
                for (Path entry : opened) {
                    Path candidate = fileSystem.wrap(entry);
                    if (filter.accept(candidate)) {
                        accepted.add(candidate);
                    }
                }
            }
            return new DirectoryStream<>() {
                @Override
                public Iterator<Path> iterator() {
                    return accepted.iterator();
                }

                @Override
                public void close() {
                    // The backing stream was fully materialized and closed above.
                }
            };
        }

        @Override
        public void createDirectory(Path directory, FileAttribute<?>... attributes)
                throws IOException {
            delegate.createDirectory(unwrap(directory), attributes);
        }

        @Override
        public void delete(Path path) throws IOException {
            Path unwrapped = unwrap(path);
            delegate.delete(unwrapped);
            symbolicLinks.remove(key(unwrapped));
            identities.remove(key(unwrapped));
        }

        @Override
        public void copy(Path source, Path target, CopyOption... options)
                throws IOException {
            delegate.copy(unwrap(source), unwrap(target), options);
        }

        @Override
        public void move(Path source, Path target, CopyOption... options)
                throws IOException {
            Path unwrappedSource = unwrap(source);
            Path unwrappedTarget = unwrap(target);
            delegate.move(unwrappedSource, unwrappedTarget, options);
            VirtualSymbolicLink link = symbolicLinks.remove(key(unwrappedSource));
            if (link != null) {
                symbolicLinks.put(key(unwrappedTarget), link);
            }
            SyntheticIdentity identity = identities.remove(key(unwrappedSource));
            if (identity != null) {
                identities.put(key(unwrappedTarget), identity);
            }
        }

        @Override
        public boolean isSameFile(Path first, Path second) throws IOException {
            return delegate.isSameFile(unwrap(first), unwrap(second));
        }

        @Override
        public boolean isHidden(Path path) throws IOException {
            return delegate.isHidden(unwrap(path));
        }

        @Override
        public FileStore getFileStore(Path path) throws IOException {
            return delegate.getFileStore(unwrap(path));
        }

        @Override
        public void checkAccess(Path path, AccessMode... modes) throws IOException {
            delegate.checkAccess(unwrap(path), modes);
        }

        @Override
        public <V extends FileAttributeView> V getFileAttributeView(
                Path path, Class<V> type, LinkOption... options) {
            if (type == BasicFileAttributeView.class) {
                return type.cast(new DeterministicBasicFileAttributeView(
                        this, path, options.clone()));
            }
            return delegate.getFileAttributeView(unwrap(path), type, options);
        }

        @Override
        public <A extends BasicFileAttributes> A readAttributes(
                Path path, Class<A> type, LinkOption... options) throws IOException {
            if (type != BasicFileAttributes.class) {
                return delegate.readAttributes(unwrap(path), type, options);
            }
            return type.cast(readBasicAttributes(path, options));
        }

        @Override
        public Map<String, Object> readAttributes(
                Path path, String attributes, LinkOption... options) throws IOException {
            return delegate.readAttributes(unwrap(path), attributes, options);
        }

        @Override
        public void setAttribute(
                Path path, String attribute, Object value, LinkOption... options)
                throws IOException {
            delegate.setAttribute(unwrap(path), attribute, value, options);
        }

        @Override
        public void createSymbolicLink(
                Path link, Path target, FileAttribute<?>... attributes) throws IOException {
            Path unwrappedLink = unwrap(link);
            try (SeekableByteChannel ignored = delegate.newByteChannel(
                    unwrappedLink, Set.of(CREATE_NEW, WRITE), attributes)) {
                // The backing entry only gives ordinary providers a stable directory member.
            }
            DeterministicPath deterministicTarget = target instanceof DeterministicPath path
                    ? requireSameFileSystem(path)
                    : (DeterministicPath) fileSystem.getPath(target.toString());
            symbolicLinks.put(
                    key(unwrappedLink), new VirtualSymbolicLink(deterministicTarget));
        }

        @Override
        public Path readSymbolicLink(Path link) throws IOException {
            VirtualSymbolicLink symbolicLink = symbolicLinks.get(key(unwrap(link)));
            if (symbolicLink != null) {
                return symbolicLink.target();
            }
            return fileSystem.wrap(delegate.readSymbolicLink(unwrap(link)));
        }

        private BasicFileAttributes readBasicAttributes(
                Path path, LinkOption... options) throws IOException {
            Path unwrapped = unwrap(path);
            VirtualSymbolicLink symbolicLink = symbolicLinks.get(key(unwrapped));
            if (symbolicLink != null && !noFollow(options)) {
                return readBasicAttributes(resolveTarget(path, symbolicLink), options);
            }
            BasicFileAttributes attributes = delegate.readAttributes(
                    unwrapped, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            SyntheticIdentity identity = identities.computeIfAbsent(
                    key(unwrapped), ignored -> new SyntheticIdentity());
            return new DeterministicBasicFileAttributes(
                    attributes,
                    identity,
                    symbolicLink != null,
                    symbolicLink == null
                            ? attributes.size()
                            : symbolicLink.target().toString().getBytes(UTF_8).length);
        }

        private Path toRealPath(DeterministicPath path, LinkOption... options)
                throws IOException {
            VirtualSymbolicLink symbolicLink = symbolicLinks.get(key(path.delegate));
            if (symbolicLink != null && !noFollow(options)) {
                return resolveTarget(path, symbolicLink).toRealPath(options);
            }
            return fileSystem.wrap(path.delegate.toRealPath(options));
        }

        private Path resolveTarget(Path link, VirtualSymbolicLink symbolicLink) {
            Path target = symbolicLink.target();
            return target.isAbsolute()
                    ? target.normalize()
                    : link.getParent().resolve(target).normalize();
        }

        private DeterministicPath requireSameFileSystem(DeterministicPath path) {
            if (path.fileSystem != fileSystem) {
                throw new ProviderMismatchException();
            }
            return path;
        }

        private Path unwrap(Path path) {
            return DeterministicPath.unwrap(fileSystem, path);
        }

        private static Path key(Path path) {
            return path.toAbsolutePath().normalize();
        }

        private static boolean noFollow(LinkOption... options) {
            return List.of(options).contains(LinkOption.NOFOLLOW_LINKS);
        }
    }

    private static final class DeterministicPath implements Path {
        private final DeterministicFileSystem fileSystem;
        private final Path delegate;

        private DeterministicPath(DeterministicFileSystem fileSystem, Path delegate) {
            this.fileSystem = fileSystem;
            this.delegate = delegate;
        }

        private static Path unwrap(DeterministicFileSystem fileSystem, Path path) {
            if (!(path instanceof DeterministicPath deterministicPath)
                    || deterministicPath.fileSystem != fileSystem) {
                throw new ProviderMismatchException();
            }
            return deterministicPath.delegate;
        }

        private Path compatible(Path path) {
            if (path instanceof DeterministicPath deterministicPath) {
                return unwrap(fileSystem, deterministicPath);
            }
            return fileSystem.delegate.getPath(path.toString());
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
            return fileSystem.provider.toRealPath(this, options);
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
            return other instanceof DeterministicPath deterministicPath
                    && deterministicPath.fileSystem == fileSystem
                    && delegate.equals(deterministicPath.delegate);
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

    private static final class DeterministicBasicFileAttributeView
            implements BasicFileAttributeView {
        private final DeterministicFileSystemProvider provider;
        private final Path path;
        private final LinkOption[] options;

        private DeterministicBasicFileAttributeView(
                DeterministicFileSystemProvider provider,
                Path path,
                LinkOption[] options) {
            this.provider = provider;
            this.path = path;
            this.options = options;
        }

        @Override
        public String name() {
            return "basic";
        }

        @Override
        public BasicFileAttributes readAttributes() throws IOException {
            return provider.readBasicAttributes(path, options);
        }

        @Override
        public void setTimes(
                FileTime lastModifiedTime,
                FileTime lastAccessTime,
                FileTime createTime)
                throws IOException {
            BasicFileAttributeView view = provider.delegate.getFileAttributeView(
                    provider.unwrap(path), BasicFileAttributeView.class, options);
            if (view == null) {
                throw new UnsupportedOperationException();
            }
            view.setTimes(lastModifiedTime, lastAccessTime, createTime);
        }
    }

    private static final class DeterministicBasicFileAttributes
            implements BasicFileAttributes {
        private final BasicFileAttributes delegate;
        private final SyntheticIdentity identity;
        private final boolean symbolicLink;
        private final long size;

        private DeterministicBasicFileAttributes(
                BasicFileAttributes delegate,
                SyntheticIdentity identity,
                boolean symbolicLink,
                long size) {
            this.delegate = delegate;
            this.identity = identity;
            this.symbolicLink = symbolicLink;
            this.size = size;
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
            return !symbolicLink && delegate.isRegularFile();
        }

        @Override
        public boolean isDirectory() {
            return !symbolicLink && delegate.isDirectory();
        }

        @Override
        public boolean isSymbolicLink() {
            return symbolicLink;
        }

        @Override
        public boolean isOther() {
            return !symbolicLink && delegate.isOther();
        }

        @Override
        public long size() {
            return size;
        }

        @Override
        public Object fileKey() {
            return identity;
        }
    }

    private static final class SyntheticIdentity {
        @Override
        public String toString() {
            return "synthetic-identity";
        }
    }

    private record VirtualSymbolicLink(DeterministicPath target) {}

    private static final class DeterministicSecureDirectoryStream
            implements SecureDirectoryStream<Path> {
        private final Path directory;
        private final Path accessDeniedFile;
        private final DirectoryStream<Path> entries;

        private DeterministicSecureDirectoryStream(
                Path directory, Path accessDeniedFile) throws IOException {
            this.directory = directory.toAbsolutePath().normalize();
            this.accessDeniedFile = accessDeniedFile == null
                    ? null
                    : accessDeniedFile.toAbsolutePath().normalize();
            this.entries = Files.newDirectoryStream(this.directory);
        }

        @Override
        public Iterator<Path> iterator() {
            return entries.iterator();
        }

        @Override
        public void close() throws IOException {
            entries.close();
        }

        @Override
        public SeekableByteChannel newByteChannel(
                Path path,
                Set<? extends OpenOption> options,
                FileAttribute<?>... attributes)
                throws IOException {
            Path target = resolve(path);
            if (target.equals(accessDeniedFile)) {
                throw new AccessDeniedException("synthetic-fixture");
            }
            return Files.newByteChannel(target, options, attributes);
        }

        @Override
        public SecureDirectoryStream<Path> newDirectoryStream(
                Path path, LinkOption... options) throws IOException {
            return new DeterministicSecureDirectoryStream(resolve(path), accessDeniedFile);
        }

        @Override
        public void deleteFile(Path path) throws IOException {
            Files.delete(resolve(path));
        }

        @Override
        public void deleteDirectory(Path path) throws IOException {
            Files.delete(resolve(path));
        }

        @Override
        public void move(
                Path source,
                SecureDirectoryStream<Path> targetDirectory,
                Path target)
                throws IOException {
            if (!(targetDirectory instanceof DeterministicSecureDirectoryStream stream)) {
                throw new ProviderMismatchException();
            }
            Files.move(resolve(source), stream.resolve(target));
        }

        @Override
        public <V extends FileAttributeView> V getFileAttributeView(
                Class<V> type) {
            return Files.getFileAttributeView(directory, type);
        }

        @Override
        public <V extends FileAttributeView> V getFileAttributeView(
                Path path, Class<V> type, LinkOption... options) {
            return Files.getFileAttributeView(resolve(path), type, options);
        }

        private Path resolve(Path path) {
            return directory.resolve(path).normalize();
        }
    }
}
