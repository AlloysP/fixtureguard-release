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
import java.io.IOException;
import java.io.PrintStream;
import java.net.URI;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.AccessMode;
import java.nio.file.CopyOption;
import java.nio.file.DirectoryStream;
import java.nio.file.FileStore;
import java.nio.file.FileSystem;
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
import java.nio.file.attribute.UserPrincipalLookupService;
import java.nio.file.spi.FileSystemProvider;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CanonicalReportV1JsonRendererTest {
    private static final LocalDate REFERENCE_DATE = LocalDate.parse("2026-04-30");

    @TempDir
    Path temporaryDirectory;

    @Test
    void rendersExactEmptyAndCanonicalMixedExamples() throws Exception {
        byte[] empty = CanonicalReportV1JsonRenderer.render(CanonicalReportV1.create(List.of()));

        assertArrayEquals(
                "{\"schema\":\"fixtureguard.report.v1\",\"findings\":[]}\n".getBytes(UTF_8),
                empty);

        EvaluatedFinding active = finding(
                "a/b.txt",
                "\nxxplaceholder",
                "public_ipv4",
                3,
                EvaluatedFinding.WaiverState.ACTIVE);
        String activeExpected =
                "{\"schema\":\"fixtureguard.report.v1\",\"findings\":["
                        + "{\"detectorId\":\"public_ipv4\",\"severity\":\"error\","
                        + "\"path\":\"a/b.txt\",\"line\":2,\"column\":3,"
                        + "\"fingerprint\":\"fgfp1:"
                        + "607a67f63bf7dbb428b4cd54c00f78c127bdae09afc6a6ab084806dd677b4403\","
                        + "\"waiverState\":\"active\","
                        + "\"message\":\"Potential public-IPv4 candidate\"}]}\n";
        assertArrayEquals(
                activeExpected.getBytes(UTF_8),
                CanonicalReportV1JsonRenderer.render(
                        CanonicalReportV1.create(List.of(active))));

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
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(active, unwaived, expired));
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

        assertArrayEquals(expected.getBytes(UTF_8), CanonicalReportV1JsonRenderer.render(report));
    }

    @Test
    void preservesOrderIdentityWaiverStatesAndMultiplicity() throws Exception {
        SafeFinding safeFinding = safeFinding(
                "fixtures/equal.txt", "placeholder", "email", 0);
        EvaluatedFinding active =
                evaluate(safeFinding, EvaluatedFinding.WaiverState.ACTIVE);
        EvaluatedFinding unwaived =
                evaluate(safeFinding, EvaluatedFinding.WaiverState.UNWAIVED);
        CanonicalReportV1 report =
                CanonicalReportV1.create(List.of(active, unwaived, unwaived));
        List<EvaluatedFinding> before = report.findings();

        String rendered = new String(CanonicalReportV1JsonRenderer.render(report), UTF_8);

        assertSame(before, report.findings());
        assertSame(active, report.findings().get(0));
        assertSame(unwaived, report.findings().get(1));
        assertSame(unwaived, report.findings().get(2));
        assertEquals(3, occurrences(rendered, "\"detectorId\":\"email\""));
        assertEquals(1, occurrences(rendered, "\"waiverState\":\"active\""));
        assertEquals(2, occurrences(rendered, "\"waiverState\":\"unwaived\""));
        assertTrue(rendered.indexOf("\"waiverState\":\"active\"")
                < rendered.indexOf("\"waiverState\":\"unwaived\""));
    }

    @Test
    void escapesEveryControlClassAndEmitsUnicodeScalarsDirectly() throws Exception {
        StringBuilder displayName = new StringBuilder("controls-");
        for (char character = 0; character <= 0x1f; character++) {
            displayName.append(character);
        }
        displayName.append("-quote\"-reverse\\-solidus/-ascii-nfc-é-nfd-e\u0301-supp-\uD83D\uDE00.txt");
        EvaluatedFinding finding = createDisplayPathFinding(
                temporaryDirectory,
                displayName.toString(),
                EvaluatedFinding.WaiverState.UNWAIVED);
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(finding));
        String expectedPath =
                "controls-"
                        + "\\u0000\\u0001\\u0002\\u0003\\u0004\\u0005\\u0006\\u0007"
                        + "\\b\\t\\n\\u000b\\f\\r"
                        + "\\u000e\\u000f\\u0010\\u0011\\u0012\\u0013\\u0014\\u0015"
                        + "\\u0016\\u0017\\u0018\\u0019\\u001a\\u001b\\u001c\\u001d"
                        + "\\u001e\\u001f"
                        + "-quote\\\"-reverse\\\\-solidus/-ascii-nfc-é-nfd-e\u0301-supp-\uD83D\uDE00.txt";

        byte[] output = CanonicalReportV1JsonRenderer.render(report);
        String rendered = new String(output, UTF_8);

        assertTrue(rendered.contains("\"path\":\"" + expectedPath + "\""));
        assertTrue(rendered.contains("solidus/"));
        assertFalse(rendered.contains("solidus\\/"));
        assertTrue(rendered.contains("nfc-é-nfd-e\u0301-supp-\uD83D\uDE00"));
        assertFalse(rendered.contains("\\u00e9"));
        assertFalse(rendered.contains("\\ud83d"));
        assertEquals('{', output[0]);
        assertEquals('}', output[output.length - 2]);
        assertEquals('\n', output[output.length - 1]);
        assertEquals(1, countByte(output, (byte) '\n'));
        assertEquals(0, countByte(output, (byte) '\r'));
        assertEquals(0, countByte(output, (byte) '\t'));
    }

    @Test
    void isFreshSilentAndIndependentOfAmbientDefaultsAndFilesystem() throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        Path fixture = root.resolve("fixtures/item.txt");
        Files.createDirectories(fixture.getParent());
        Files.writeString(fixture, "placeholder", UTF_8);
        LoadedFixture loaded =
                FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures/item.txt")))
                        .getFirst();
        SafeFinding safeFinding = SafeFindingFactory.create(loaded, "email", 0);
        EvaluatedFinding finding =
                evaluate(safeFinding, EvaluatedFinding.WaiverState.ACTIVE);
        CanonicalReportV1 report = CanonicalReportV1.create(List.of(finding));
        byte[] baseline = CanonicalReportV1JsonRenderer.render(report);
        List<EvaluatedFinding> retained = report.findings();

        Files.delete(fixture);
        Files.delete(fixture.getParent());
        Files.delete(root);

        Locale originalLocale = Locale.getDefault();
        TimeZone originalTimeZone = TimeZone.getDefault();
        String originalLineSeparator = System.getProperty("line.separator");
        String originalFileEncoding = System.getProperty("file.encoding");
        String propertyName = "fixtureguard.renderer.synthetic";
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
            changedDefaults = CanonicalReportV1JsonRenderer.render(report);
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
        byte[] afterMutation = CanonicalReportV1JsonRenderer.render(report);
        assertArrayEquals(baseline, afterMutation);
        assertNotSame(baseline, afterMutation);
        assertSame(retained, report.findings());
        assertSame(finding, report.findings().getFirst());
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void rejectsNullAndMalformedUnicodeAtomicallyWithFixedDiagnostics() throws Exception {
        NullPointerException nullFailure = assertThrows(
                NullPointerException.class,
                () -> CanonicalReportV1JsonRenderer.render(null));
        assertFailure(nullFailure, "report is required");

        EvaluatedFinding valid = finding(
                "a-valid.txt",
                "placeholder",
                "email",
                0,
                EvaluatedFinding.WaiverState.UNWAIVED);
        for (String displayName :
                List.of("z-\uD800.txt", "z-\uDC00.txt", "z-\uD800x\uDC00.txt")) {
            EvaluatedFinding invalid = createDisplayPathFinding(
                    temporaryDirectory,
                    displayName,
                    EvaluatedFinding.WaiverState.UNWAIVED);
            CanonicalReportV1 report = CanonicalReportV1.create(List.of(valid, invalid));

            IllegalArgumentException failure = assertThrows(
                    IllegalArgumentException.class,
                    () -> CanonicalReportV1JsonRenderer.render(report));

            assertFailure(failure, "report contains invalid Unicode");
            assertSame(valid, report.findings().getFirst());
            assertSame(invalid, report.findings().getLast());
        }
    }

    static EvaluatedFinding createDisplayPathFinding(
            Path temporaryDirectory,
            String displayName,
            EvaluatedFinding.WaiverState state)
            throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "display-repository-");
        String actualName = "fixture.txt";
        Files.writeString(root.resolve(actualName), "placeholder", UTF_8);
        try (DisplayFileSystem fileSystem =
                new DisplayFileSystem(root, actualName, displayName)) {
            LoadedFixture fixture = FixtureSelector.selectAndLoad(
                            fileSystem.wrap(root),
                            List.of(fileSystem.getPath(actualName)))
                    .getFirst();
            SafeFinding safeFinding = SafeFindingFactory.create(fixture, "email", 0);
            return evaluate(safeFinding, state);
        }
    }

    private EvaluatedFinding finding(
            String relativePath,
            String content,
            String detectorId,
            int candidateStartUtf16Offset,
            EvaluatedFinding.WaiverState state)
            throws Exception {
        return evaluate(
                safeFinding(
                        relativePath,
                        content,
                        detectorId,
                        candidateStartUtf16Offset),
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
            return "fixtureguard-display";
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
            DirectoryStream<Path> opened = delegate.newDirectoryStream(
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
        public void copy(Path source, Path target, CopyOption... options) throws IOException {
            delegate.copy(DisplayPath.unwrap(source), DisplayPath.unwrap(target), options);
        }

        @Override
        public void move(Path source, Path target, CopyOption... options) throws IOException {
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
                Path path, String attribute, Object value, LinkOption... options)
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
