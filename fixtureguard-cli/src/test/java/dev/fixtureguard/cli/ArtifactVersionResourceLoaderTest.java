package dev.fixtureguard.cli;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

public final class ArtifactVersionResourceLoaderTest {
    public void testLoadsTheExactFilteredProjectVersion() throws Exception {
        String version = ArtifactVersionResourceLoader.load();

        CliTestSupport.assertEquals(
                "0.1.0-SNAPSHOT",
                version,
                "filtered artifact-version token changed");
        CliTestSupport.assertBytes(
                "fixtureguard.version.v1 artifactVersion=0.1.0-SNAPSHOT\n",
                VersionOutputV1Renderer.render(version),
                "filtered version rendering changed");
    }

    public void testValidResourceIsEnumeratedOpenedReadAndClosedOnce()
            throws Exception {
        TrackingInputStream stream =
                new TrackingInputStream(bytes("7.8.9-rc.1\n"));
        URL resource = resourceUrl(() -> stream);
        CountingClassLoader loader =
                new CountingClassLoader(List.of(resource));

        String version = ArtifactVersionResourceLoader.loadForTest(loader);

        CliTestSupport.assertEquals(
                "7.8.9-rc.1", version, "valid resource token changed");
        CliTestSupport.assertEquals(
                1, loader.lookupCalls(), "resource lookup count changed");
        CliTestSupport.assertEquals(
                1, stream.readCalls(), "complete resource read count changed");
        CliTestSupport.assertEquals(
                1, stream.closeCalls(), "resource close count changed");
    }

    public void testMissingDuplicateUnreadableAndLookupFailureAreInvalid()
            throws Exception {
        assertInvalidResource(new CountingClassLoader(List.of()));

        TrackingInputStream first =
                new TrackingInputStream(bytes("1.2.3\n"));
        TrackingInputStream second =
                new TrackingInputStream(bytes("4.5.6\n"));
        assertInvalidResource(
                new CountingClassLoader(
                        List.of(
                                resourceUrl(() -> first),
                                resourceUrl(() -> second))));
        CliTestSupport.assertEquals(
                0, first.readCalls(), "duplicate resource was opened");
        CliTestSupport.assertEquals(
                0, second.readCalls(), "duplicate resource was opened");

        assertInvalidResource(
                new CountingClassLoader(
                        List.of(
                                resourceUrl(
                                        () -> {
                                            throw new IOException(
                                                    "synthetic read failure");
                                        }))));
        assertInvalidResource(new FailingLookupClassLoader());
    }

    public void testStrictUtf8AndExactOneLineGrammarRejectEveryMalformedForm()
            throws Exception {
        for (byte[] encoded : invalidResourceBytes()) {
            assertInvalidResource(
                    new CountingClassLoader(
                            List.of(
                                    resourceUrl(
                                            () ->
                                                    new TrackingInputStream(
                                                            encoded)))));
        }
    }

    public void testFramingDoesNotDuplicateVersionSyntaxValidation()
            throws Exception {
        CountingClassLoader loader =
                new CountingClassLoader(
                        List.of(
                                resourceUrl(
                                        () ->
                                                new TrackingInputStream(
                                                        bytes(
                                                                "synthetic-token\n")))));

        String token = ArtifactVersionResourceLoader.loadForTest(loader);

        CliTestSupport.assertEquals(
                "synthetic-token",
                token,
                "framed token was rewritten");
        CliTestSupport.assertThrows(
                InvalidArtifactVersionException.class,
                () -> VersionOutputV1Renderer.render(token),
                "renderer stopped owning version-token syntax");

        CountingClassLoader internalWhitespaceLoader =
                new CountingClassLoader(
                        List.of(
                                resourceUrl(
                                        () ->
                                                new TrackingInputStream(
                                                        bytes(
                                                                "synthetic token\n")))));
        String internalWhitespace =
                ArtifactVersionResourceLoader.loadForTest(
                        internalWhitespaceLoader);
        CliTestSupport.assertEquals(
                "synthetic token",
                internalWhitespace,
                "framing loader claimed internal token syntax");
        CliTestSupport.assertThrows(
                InvalidArtifactVersionException.class,
                () -> VersionOutputV1Renderer.render(internalWhitespace),
                "renderer stopped rejecting internal token whitespace");
    }

    public void testEveryInvalidResourceBecomesOneCategoryOnlyToolFailure()
            throws Exception {
        List<ClassLoader> invalidLoaders = new ArrayList<>();
        invalidLoaders.add(new CountingClassLoader(List.of()));
        URL duplicate = resourceUrl(
                () -> new TrackingInputStream(bytes("1.2.3\n")));
        invalidLoaders.add(
                new CountingClassLoader(List.of(duplicate, duplicate)));
        invalidLoaders.add(
                new CountingClassLoader(
                        List.of(
                                resourceUrl(
                                        () -> {
                                            throw new IOException(
                                                    "synthetic read failure");
                                        }))));
        for (byte[] encoded : invalidResourceBytes()) {
            invalidLoaders.add(
                    new CountingClassLoader(
                            List.of(
                                    resourceUrl(
                                            () ->
                                                    new TrackingInputStream(
                                                            encoded)))));
        }

        for (ClassLoader loader : invalidLoaders) {
            RecordingChannel stdout = new RecordingChannel();
            RecordingChannel stderr = new RecordingChannel();
            int exit =
                    CallerSuppliedInvocationCoordinator
                            .coordinateWithSourcesForTest(
                                    new String[] {"version"},
                                    () ->
                                            ArtifactVersionResourceLoader
                                                    .loadForTest(loader),
                                    () -> {
                                        throw new AssertionError(
                                                "version acquired working directory");
                                    },
                                    () -> {
                                        throw new AssertionError(
                                                "version acquired clock");
                                    },
                                    stdout,
                                    stderr,
                                    operand -> {
                                        throw new AssertionError(
                                                "version parsed a path");
                                    },
                                    VersionOutputV1Renderer::render,
                                    (path, clock, format) -> {
                                        throw new AssertionError(
                                                "version planned a check");
                                    },
                                    RuntimeOutputTransport::transportVersion,
                                    RuntimeOutputTransport::transportCheck);

            CliTestSupport.assertEquals(
                    2, exit, "invalid-resource exit changed");
            CliTestSupport.assertEquals(
                    0,
                    stdout.bytes().length,
                    "invalid resource produced stdout");
            CliTestSupport.assertBytes(
                    "fixtureguard.diagnostic.v1 category=tool-failure\n",
                    stderr.bytes(),
                    "invalid-resource diagnostic changed");
        }
    }

    public void testFatalLookupOpenReadAndCloseErrorsPropagateUnchanged()
            throws Exception {
        AssertionError lookupFatal =
                new AssertionError("synthetic fatal resource lookup");
        assertSameFatal(
                lookupFatal,
                () ->
                        ArtifactVersionResourceLoader.loadForTest(
                                new FatalLookupClassLoader(lookupFatal)));

        AssertionError openFatal =
                new AssertionError("synthetic fatal resource open");
        assertSameFatal(
                openFatal,
                () ->
                        ArtifactVersionResourceLoader.loadForTest(
                                new CountingClassLoader(
                                        List.of(
                                                resourceUrl(
                                                        () -> {
                                                            throw openFatal;
                                                        })))));

        AssertionError readFatal =
                new AssertionError("synthetic fatal resource read");
        assertSameFatal(
                readFatal,
                () ->
                        ArtifactVersionResourceLoader.loadForTest(
                                new CountingClassLoader(
                                        List.of(
                                                resourceUrl(
                                                        () ->
                                                                new FatalInputStream(
                                                                        readFatal,
                                                                        null))))));

        AssertionError closeFatal =
                new AssertionError("synthetic fatal resource close");
        assertSameFatal(
                closeFatal,
                () ->
                        ArtifactVersionResourceLoader.loadForTest(
                                new CountingClassLoader(
                                        List.of(
                                                resourceUrl(
                                                        () ->
                                                                new FatalInputStream(
                                                                        null,
                                                                        closeFatal))))));
    }

    private static void assertInvalidResource(ClassLoader loader) {
        InvalidArtifactVersionException failure =
                CliTestSupport.assertThrows(
                        InvalidArtifactVersionException.class,
                        () -> ArtifactVersionResourceLoader.loadForTest(loader),
                        "invalid resource was accepted");
        CliTestSupport.assertEquals(
                "fixtureguard-cli artifact version is missing or invalid",
                failure.getMessage(),
                "invalid resource failure message changed");
        CliTestSupport.assertEquals(
                null,
                failure.getCause(),
                "invalid resource failure retained a cause");
        CliTestSupport.assertEquals(
                0,
                failure.getSuppressed().length,
                "invalid resource failure retained a suppressed failure");
    }

    private static void assertSameFatal(
            AssertionError fatal, CliTestSupport.ThrowingRunnable operation) {
        AssertionError observed =
                CliTestSupport.assertThrows(
                        AssertionError.class,
                        operation,
                        "fatal resource failure was converted");
        CliTestSupport.assertSame(
                fatal, observed, "fatal resource failure identity changed");
    }

    private static URL resourceUrl(StreamSupplier supplier) throws Exception {
        return URL.of(
                URI.create("memory:artifact-version"),
                new URLStreamHandler() {
                    @Override
                    protected URLConnection openConnection(URL resource) {
                        return new URLConnection(resource) {
                            @Override
                            public void connect() {}

                            @Override
                            public InputStream getInputStream()
                                    throws IOException {
                                return supplier.open();
                            }
                        };
                    }
                });
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[][] invalidResourceBytes() {
        return new byte[][] {
            {},
            bytes("\n"),
            bytes("1.2.3"),
            bytes("\uFEFF1.2.3\n"),
            bytes("1.2.3\r\n"),
            bytes("1.2\r.3\n"),
            bytes(" 1.2.3\n"),
            bytes("\t1.2.3\n"),
            bytes("1.2.3 \n"),
            bytes("1.2.3\t\n"),
            bytes("1.2.3\n4.5.6\n"),
            bytes("1.2.3\nx"),
            {(byte) 0xc3, (byte) 0x28, (byte) '\n'}
        };
    }

    @FunctionalInterface
    private interface StreamSupplier {
        InputStream open() throws IOException;
    }

    private static class CountingClassLoader extends ClassLoader {
        private final List<URL> resources;
        private int lookupCalls;

        private CountingClassLoader(List<URL> resources) {
            super(null);
            this.resources = resources;
        }

        @Override
        public Enumeration<URL> getResources(String name) {
            lookupCalls++;
            CliTestSupport.assertEquals(
                    "dev/fixtureguard/cli/artifact-version.txt",
                    name,
                    "resource identifier changed");
            return Collections.enumeration(resources);
        }

        int lookupCalls() {
            return lookupCalls;
        }
    }

    private static final class FailingLookupClassLoader
            extends ClassLoader {
        private FailingLookupClassLoader() {
            super(null);
        }

        @Override
        public Enumeration<URL> getResources(String name)
                throws IOException {
            throw new IOException("synthetic lookup failure");
        }
    }

    private static final class FatalLookupClassLoader
            extends ClassLoader {
        private final AssertionError fatal;

        private FatalLookupClassLoader(AssertionError fatal) {
            super(null);
            this.fatal = fatal;
        }

        @Override
        public Enumeration<URL> getResources(String name) {
            throw fatal;
        }
    }

    private static final class TrackingInputStream
            extends ByteArrayInputStream {
        private int readCalls;
        private int closeCalls;

        private TrackingInputStream(byte[] encoded) {
            super(encoded);
        }

        @Override
        public byte[] readAllBytes() {
            readCalls++;
            return super.readAllBytes();
        }

        @Override
        public void close() throws IOException {
            closeCalls++;
            super.close();
        }

        int readCalls() {
            return readCalls;
        }

        int closeCalls() {
            return closeCalls;
        }
    }

    private static final class FatalInputStream extends InputStream {
        private final AssertionError readFatal;
        private final AssertionError closeFatal;

        private FatalInputStream(
                AssertionError readFatal, AssertionError closeFatal) {
            this.readFatal = readFatal;
            this.closeFatal = closeFatal;
        }

        @Override
        public int read() {
            if (readFatal != null) {
                throw readFatal;
            }
            return -1;
        }

        @Override
        public byte[] readAllBytes() {
            if (readFatal != null) {
                throw readFatal;
            }
            return new byte[] {'1', '.', '2', '.', '3', '\n'};
        }

        @Override
        public void close() {
            if (closeFatal != null) {
                throw closeFatal;
            }
        }
    }

    private static final class RecordingChannel
            implements RuntimeOutputTransport.ByteChannel {
        private final ByteArrayOutputStream output =
                new ByteArrayOutputStream();

        @Override
        public void write(byte[] encoded) {
            output.writeBytes(encoded);
        }

        @Override
        public void flush() {}

        byte[] bytes() {
            return output.toByteArray();
        }
    }
}
