package dev.fixtureguard.core.selection;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.config.ConfigurationV1;
import dev.fixtureguard.core.config.ControlDocumentError;
import dev.fixtureguard.core.config.ControlDocumentException;
import dev.fixtureguard.core.config.ControlDocumentParser;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryStream;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.FileAttributeView;
import java.nio.file.attribute.FileTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ControlFileAcquirerMatrixTest {
    private static final int CONTROL_LIMIT = 1_048_576;
    private static final String SAFE_FINGERPRINT = "fgfp1:" + "5".repeat(64);
    private static final String FAILURE_CANARY = "controlled-acquisition-marker";
    private static final Path SYNTHETIC_ROOT = Path.of("/synthetic-repository");

    @Test
    void invalidConfigurationLocatorsReachNeitherAcquisitionNorParsing() {
        Path[] invalidLocators = {
            null,
            Path.of("configuration.yml"),
            Path.of("/synthetic-repository/configuration.yaml"),
            Path.of("/synthetic-repository/configuration.YML"),
            Path.of("/")
        };
        for (Path invalidLocator : invalidLocators) {
            AtomicInteger rootOpenCalls = new AtomicInteger();
            AtomicInteger checkpoints = new AtomicInteger();
            ResolutionHook hook = new ResolutionHook() {
                @Override
                public DirectoryStream<Path> openRoot(Path root) throws IOException {
                    rootOpenCalls.incrementAndGet();
                    return ResolutionHook.super.openRoot(root);
                }

                @Override
                public void reached(ResolutionCheckpoint checkpoint, String safePath) {
                    checkpoints.incrementAndGet();
                }
            };

            FixtureSelectionException failure = assertThrows(
                    FixtureSelectionException.class,
                    () -> ResolvedFixtureSelector.resolveAndLoad(invalidLocator, hook));

            assertEquals(FixtureSelectionError.INVALID_CONTROL_LOCATION, failure.error());
            assertTrue(failure.relativePath().isEmpty());
            assertEquals(FixtureSelectionError.INVALID_CONTROL_LOCATION.name(), failure.getMessage());
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
            assertEquals(0, rootOpenCalls.get());
            assertEquals(0, checkpoints.get());
        }
    }

    @Test
    void acquiresStableConfigurationAndWaiverThroughTheirRealParsers() throws Exception {
        for (ControlKind kind : ControlKind.values()) {
            ScriptedSecureDirectoryStream directory =
                    ScriptedSecureDirectoryStream.stable(kind.validEncoded());
            AtomicInteger parserCalls = new AtomicInteger();

            ControlFileAcquirer.ParsedControl<Object> parsed = acquire(
                    kind,
                    directory,
                    ResolutionHook.NONE,
                    parserCalls,
                    ignored -> {});

            assertEquals(1, parserCalls.get());
            assertEquals(kind.relativePath(), parsed.reservation().relativePath());
            assertEquals(8, directory.attributeReads());
            assertTrue(directory.channel().closed());
            kind.assertValidValue(parsed.value());
        }
    }

    @Test
    void enforcesIndependentZeroExactAndOversizedBoundariesBeforeBothParsers()
            throws Exception {
        for (ControlKind kind : ControlKind.values()) {
            ScriptedSecureDirectoryStream empty =
                    ScriptedSecureDirectoryStream.stable(new byte[0]);
            AtomicInteger emptyParserCalls = new AtomicInteger();
            AtomicReference<ControlFileAcquirer.ParsedControl<Object>> emptyPublished =
                    new AtomicReference<>();

            ControlDocumentException emptyFailure = assertThrows(
                    ControlDocumentException.class,
                    () -> emptyPublished.set(acquire(
                            kind,
                            empty,
                            ResolutionHook.NONE,
                            emptyParserCalls,
                            ignored -> {})));

            assertControlFailure(ControlDocumentError.INVALID_CONTROL_YAML, emptyFailure);
            assertEquals(1, emptyParserCalls.get());
            assertNull(emptyPublished.get());
            assertEquals(8, empty.attributeReads());
            assertTrue(empty.channel().closed());

            byte[] exactBytes = padded(kind.validEncoded(), CONTROL_LIMIT);
            ScriptedSecureDirectoryStream exact =
                    ScriptedSecureDirectoryStream.stable(exactBytes);
            AtomicInteger exactParserCalls = new AtomicInteger();

            ControlFileAcquirer.ParsedControl<Object> exactResult = acquire(
                    kind,
                    exact,
                    ResolutionHook.NONE,
                    exactParserCalls,
                    ignored -> {});

            assertEquals(CONTROL_LIMIT, exactBytes.length);
            assertEquals(1, exactParserCalls.get());
            assertEquals(8, exact.attributeReads());
            assertTrue(exact.channel().closed());
            kind.assertValidValue(exactResult.value());

            byte[] oversizedBytes = padded(kind.validEncoded(), CONTROL_LIMIT + 1);
            ScriptedSecureDirectoryStream oversized =
                    ScriptedSecureDirectoryStream.stable(oversizedBytes);
            AtomicInteger oversizedParserCalls = new AtomicInteger();
            AtomicReference<ControlFileAcquirer.ParsedControl<Object>> oversizedPublished =
                    new AtomicReference<>();

            FixtureSelectionException oversizedFailure = assertThrows(
                    FixtureSelectionException.class,
                    () -> oversizedPublished.set(acquire(
                            kind,
                            oversized,
                            ResolutionHook.NONE,
                            oversizedParserCalls,
                            ignored -> {})));

            assertEquals(CONTROL_LIMIT + 1, oversizedBytes.length);
            assertSelectionFailure(
                    FixtureSelectionError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                    kind.fileName(),
                    oversizedFailure);
            assertEquals(0, oversizedParserCalls.get());
            assertNull(oversizedPublished.get());
            assertEquals(4, oversized.attributeReads());
            assertTrue(oversized.channel().closed());
        }
    }

    @Test
    void stableMalformedAndDomainFailuresPublishNeitherControlValue() {
        for (ControlKind kind : ControlKind.values()) {
            List<ParserFailureVector> vectors = List.of(
                    new ParserFailureVector(
                            "malformed", kind.malformedEncoded(), ControlDocumentError.INVALID_CONTROL_YAML),
                    new ParserFailureVector(
                            "domain", kind.invalidDomainEncoded(), kind.domainError()));
            for (ParserFailureVector vector : vectors) {
                ScriptedSecureDirectoryStream directory =
                        ScriptedSecureDirectoryStream.stable(vector.encoded());
                AtomicInteger parserCalls = new AtomicInteger();
                AtomicReference<ControlFileAcquirer.ParsedControl<Object>> published =
                        new AtomicReference<>();

                ControlDocumentException failure = assertThrows(
                        ControlDocumentException.class,
                        () -> published.set(acquire(
                                kind,
                                directory,
                                ResolutionHook.NONE,
                                parserCalls,
                                ignored -> {})),
                        vector.label());

                assertControlFailure(vector.expected(), failure);
                assertEquals(1, parserCalls.get(), vector.label());
                assertNull(published.get(), vector.label());
                assertEquals(8, directory.attributeReads(), vector.label());
                assertTrue(directory.channel().closed(), vector.label());
            }
        }
    }

    @Test
    void acquisitionFailuresPrecedeBothParsersAndPublishNothing() {
        for (ControlKind kind : ControlKind.values()) {
            for (AcquisitionFault fault : AcquisitionFault.values()) {
                ScriptedSecureDirectoryStream directory =
                        new ScriptedSecureDirectoryStream(kind.validEncoded(), fault);
                AtomicInteger parserCalls = new AtomicInteger();
                AtomicReference<ControlFileAcquirer.ParsedControl<Object>> published =
                        new AtomicReference<>();

                FixtureSelectionException failure = assertThrows(
                        FixtureSelectionException.class,
                        () -> published.set(acquire(
                                kind,
                                directory,
                                ResolutionHook.NONE,
                                parserCalls,
                                ignored -> {})),
                        fault.name());

                assertSelectionFailure(fault.expected(), kind.fileName(), failure);
                assertEquals(0, parserCalls.get(), fault.name());
                assertNull(published.get(), fault.name());
                assertEquals(1, directory.faultActivations(), fault.name());
                assertEquals(fault.boundary(), directory.activatedBoundary(), fault.name());
                assertEquals(fault.createsChannel(), directory.channelCreated(), fault.name());
                if (fault.createsChannel()) {
                    assertTrue(directory.channel().closed(), fault.name());
                }
            }
        }
    }

    @Test
    void reservationAndPostParseFailuresPublishNothingAtTheirExactBoundary() {
        for (ControlKind kind : ControlKind.values()) {
            ScriptedSecureDirectoryStream reservationDirectory =
                    ScriptedSecureDirectoryStream.stable(kind.validEncoded());
            AtomicInteger reservationParserCalls = new AtomicInteger();
            AtomicReference<ControlFileAcquirer.ParsedControl<Object>> reservationPublished =
                    new AtomicReference<>();

            FixtureSelectionException reservationFailure = assertThrows(
                    FixtureSelectionException.class,
                    () -> reservationPublished.set(acquire(
                            kind,
                            reservationDirectory,
                            ResolutionHook.NONE,
                            reservationParserCalls,
                            ignored -> {
                                throw new FixtureSelectionException(
                                        FixtureSelectionError.INVALID_CONFIGURATION,
                                        kind.fileName());
                            })));

            assertSelectionFailure(
                    FixtureSelectionError.INVALID_CONFIGURATION,
                    kind.fileName(),
                    reservationFailure);
            assertEquals(0, reservationParserCalls.get());
            assertNull(reservationPublished.get());
            assertEquals(7, reservationDirectory.attributeReads());
            assertTrue(reservationDirectory.channel().closed());

            ScriptedSecureDirectoryStream postParseDirectory =
                    ScriptedSecureDirectoryStream.stable(kind.validEncoded());
            AtomicInteger postParseParserCalls = new AtomicInteger();
            AtomicInteger postParseCheckpoints = new AtomicInteger();
            AtomicReference<ControlFileAcquirer.ParsedControl<Object>> postParsePublished =
                    new AtomicReference<>();
            ResolutionHook postParseMutation = new ResolutionHook() {
                @Override
                public void reached(ResolutionCheckpoint checkpoint, String safePath) {
                    if (checkpoint == ResolutionCheckpoint.CONTROL_AFTER_PARSE) {
                        assertEquals(kind.fileName(), safePath);
                        postParseCheckpoints.incrementAndGet();
                        postParseDirectory.mutateIdentity();
                    }
                }
            };

            FixtureSelectionException postParseFailure = assertThrows(
                    FixtureSelectionException.class,
                    () -> postParsePublished.set(acquire(
                            kind,
                            postParseDirectory,
                            postParseMutation,
                            postParseParserCalls,
                            ignored -> {})));

            assertSelectionFailure(
                    FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                    kind.fileName(),
                    postParseFailure);
            assertEquals(1, postParseParserCalls.get());
            assertEquals(1, postParseCheckpoints.get());
            assertNull(postParsePublished.get());
            assertEquals(8, postParseDirectory.attributeReads());
            assertTrue(postParseDirectory.channel().closed());
        }
    }

    private static ControlFileAcquirer.ParsedControl<Object> acquire(
            ControlKind kind,
            ScriptedSecureDirectoryStream directory,
            ResolutionHook hook,
            AtomicInteger parserCalls,
            ControlFileAcquirer.ReservationValidator reservationValidator)
            throws FixtureSelectionException, ControlDocumentException {
        ControlFileAcquirer acquirer =
                new ControlFileAcquirer(SYNTHETIC_ROOT, directory, hook);
        return acquirer.acquireAndParse(
                kind.relativePath(),
                encoded -> {
                    parserCalls.incrementAndGet();
                    return kind.parse(encoded);
                },
                reservationValidator);
    }

    private static byte[] padded(byte[] validPrefix, int size) {
        byte[] commentPrefix = Arrays.copyOf(validPrefix, validPrefix.length + 1);
        commentPrefix[commentPrefix.length - 1] = '#';
        assertTrue(commentPrefix.length <= size);
        byte[] encoded = Arrays.copyOf(commentPrefix, size);
        Arrays.fill(encoded, commentPrefix.length, encoded.length, (byte) 'x');
        return encoded;
    }

    private static void assertControlFailure(
            ControlDocumentError expected, ControlDocumentException failure) {
        assertEquals(expected, failure.error());
        assertEquals(expected.name(), failure.getMessage());
        assertNull(failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
        assertFalse(failure.toString().contains(FAILURE_CANARY));
    }

    private static void assertSelectionFailure(
            FixtureSelectionError expected,
            String expectedPath,
            FixtureSelectionException failure) {
        assertEquals(expected, failure.error());
        assertEquals(expectedPath, failure.relativePath().orElseThrow());
        assertEquals(expected.name() + " at " + expectedPath, failure.getMessage());
        assertNull(failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
        assertFalse(failure.toString().contains(FAILURE_CANARY));
    }

    private enum ControlKind {
        CONFIGURATION(
                "configuration.yml",
                """
                schema: fixtureguard.config.v1
                paths: ["fixtures/item.txt"]
                detectors: ["email", "fr_phone"]
                waiverFile: "policy/waivers.yml"
                """,
                """
                schema: fixtureguard.config.v1
                paths: ["fixtures/item.txt"]
                detectors: ["unsupported"]
                """,
                ControlDocumentError.INVALID_CONFIGURATION),
        WAIVER(
                "waiver.yml",
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "reviewed synthetic placeholder"
                    expiry: "2030-04-30"
                """
                        .formatted(SAFE_FINGERPRINT),
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "   "
                    expiry: "2030-04-30"
                """
                        .formatted(SAFE_FINGERPRINT),
                ControlDocumentError.INVALID_WAIVER);

        private final String fileName;
        private final String valid;
        private final String invalidDomain;
        private final ControlDocumentError domainError;

        ControlKind(
                String fileName,
                String valid,
                String invalidDomain,
                ControlDocumentError domainError) {
            this.fileName = fileName;
            this.valid = valid;
            this.invalidDomain = invalidDomain;
            this.domainError = domainError;
        }

        String fileName() {
            return fileName;
        }

        Path relativePath() {
            return Path.of(fileName);
        }

        byte[] validEncoded() {
            return valid.getBytes(UTF_8);
        }

        byte[] malformedEncoded() {
            return "schema: [".getBytes(UTF_8);
        }

        byte[] invalidDomainEncoded() {
            return invalidDomain.getBytes(UTF_8);
        }

        ControlDocumentError domainError() {
            return domainError;
        }

        Object parse(byte[] encoded) throws ControlDocumentException {
            return this == CONFIGURATION
                    ? ControlDocumentParser.parseConfigurationV1(encoded)
                    : ControlDocumentParser.parseWaiverFileV1(encoded);
        }

        void assertValidValue(Object value) {
            if (this == CONFIGURATION) {
                ConfigurationV1 configuration = assertInstanceOf(ConfigurationV1.class, value);
                assertEquals(List.of("fixtures/item.txt"), configuration.paths());
                assertEquals(List.of("email", "fr_phone"), List.copyOf(configuration.detectorIds()));
                assertEquals("policy/waivers.yml", configuration.waiverFile().orElseThrow());
            } else {
                List<?> waivers = assertInstanceOf(List.class, value);
                assertEquals(1, waivers.size());
            }
        }
    }

    private record ParserFailureVector(
            String label, byte[] encoded, ControlDocumentError expected) {}

    private enum AcquisitionFault {
        MISSING(
                FixtureSelectionError.MISSING_CONTROL_INPUT,
                FaultBoundary.INITIAL_ATTRIBUTE_READ,
                false),
        UNREADABLE(
                FixtureSelectionError.UNREADABLE_CONTROL_INPUT,
                FaultBoundary.INITIAL_ATTRIBUTE_READ,
                false),
        NULL_ATTRIBUTE_VIEW(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.INITIAL_ATTRIBUTE_VIEW,
                false),
        DIRECTORY(
                FixtureSelectionError.NONREGULAR_CONTROL_INPUT,
                FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                false),
        OTHER(
                FixtureSelectionError.NONREGULAR_CONTROL_INPUT,
                FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                false),
        NULL_IDENTITY(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                false),
        NEGATIVE_SIZE(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                false),
        NULL_LAST_MODIFIED(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                false),
        NULL_CREATION(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                false),
        OPEN_UNSUPPORTED(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.CHANNEL_OPEN,
                false),
        OPEN_NULL(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.CHANNEL_OPEN,
                false),
        CLOSED_CHANNEL(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.INITIAL_CHANNEL_STATE,
                true),
        POST_OPEN_IDENTITY(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.POST_OPEN_NAMED_STATE,
                true),
        POST_OPEN_TYPE(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.POST_OPEN_NAMED_STATE,
                true),
        POST_OPEN_SIZE(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.POST_OPEN_NAMED_STATE,
                true),
        POST_OPEN_LAST_MODIFIED(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.POST_OPEN_NAMED_STATE,
                true),
        POST_OPEN_CREATION(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.POST_OPEN_NAMED_STATE,
                true),
        INITIAL_CHANNEL_SIZE(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.INITIAL_CHANNEL_STATE,
                true),
        INITIAL_CHANNEL_POSITION(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.INITIAL_CHANNEL_STATE,
                true),
        EARLY_EOF(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.CONTROL_READ,
                true),
        EXTRA_BYTE(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.EXTRA_BYTE_PROBE,
                true),
        POST_READ_CHANNEL_SIZE(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.POST_READ_CHANNEL_STATE,
                true),
        POST_READ_CHANNEL_POSITION(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.POST_READ_CHANNEL_STATE,
                true),
        AFTER_READ_IDENTITY(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.POST_READ_NAMED_STATE,
                true),
        AFTER_CLOSE_SIZE(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.POST_CLOSE_NAMED_STATE,
                true),
        BEFORE_PARSE_LAST_MODIFIED(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.BEFORE_PARSE_NAMED_STATE,
                true),
        CHANNEL_RUNTIME(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                FaultBoundary.INITIAL_CHANNEL_STATE,
                true);

        private final FixtureSelectionError expected;
        private final FaultBoundary boundary;
        private final boolean createsChannel;

        AcquisitionFault(
                FixtureSelectionError expected,
                FaultBoundary boundary,
                boolean createsChannel) {
            this.expected = expected;
            this.boundary = boundary;
            this.createsChannel = createsChannel;
        }

        FixtureSelectionError expected() {
            return expected;
        }

        FaultBoundary boundary() {
            return boundary;
        }

        boolean createsChannel() {
            return createsChannel;
        }
    }

    private enum FaultBoundary {
        INITIAL_ATTRIBUTE_VIEW,
        INITIAL_ATTRIBUTE_READ,
        INITIAL_ATTRIBUTE_OBSERVATION,
        CHANNEL_OPEN,
        INITIAL_CHANNEL_STATE,
        POST_OPEN_NAMED_STATE,
        CONTROL_READ,
        EXTRA_BYTE_PROBE,
        POST_READ_CHANNEL_STATE,
        POST_READ_NAMED_STATE,
        POST_CLOSE_NAMED_STATE,
        BEFORE_PARSE_NAMED_STATE
    }

    private static final class ScriptedSecureDirectoryStream
            implements SecureDirectoryStream<Path> {
        private final byte[] encoded;
        private final AcquisitionFault fault;
        private final ScriptedAttributes stable;
        private final AtomicInteger attributeReads = new AtomicInteger();
        private ScriptedChannel channel;
        private boolean mutatedIdentity;
        private int faultActivations;
        private FaultBoundary activatedBoundary;

        private ScriptedSecureDirectoryStream(byte[] encoded, AcquisitionFault fault) {
            this.encoded = encoded.clone();
            this.fault = fault;
            this.stable = ScriptedAttributes.regular(encoded.length);
        }

        static ScriptedSecureDirectoryStream stable(byte[] encoded) {
            return new ScriptedSecureDirectoryStream(encoded, null);
        }

        int attributeReads() {
            return attributeReads.get();
        }

        ScriptedChannel channel() {
            assertNotNull(channel);
            return channel;
        }

        boolean channelCreated() {
            return channel != null;
        }

        int faultActivations() {
            return faultActivations;
        }

        FaultBoundary activatedBoundary() {
            return activatedBoundary;
        }

        void mutateIdentity() {
            mutatedIdentity = true;
        }

        @Override
        public SeekableByteChannel newByteChannel(
                Path path,
                Set<? extends OpenOption> options,
                FileAttribute<?>... attributes) {
            assertEquals(Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS), options);
            assertEquals(0, attributes.length);
            if (fault == AcquisitionFault.OPEN_UNSUPPORTED) {
                activateFault(FaultBoundary.CHANNEL_OPEN);
                throw new UnsupportedOperationException(FAILURE_CANARY);
            }
            if (fault == AcquisitionFault.OPEN_NULL) {
                activateFault(FaultBoundary.CHANNEL_OPEN);
                return null;
            }
            ChannelFault channelFault = fault == null
                    ? ChannelFault.NONE
                    : switch (fault) {
                        case CLOSED_CHANNEL -> ChannelFault.CLOSED;
                        case INITIAL_CHANNEL_SIZE -> ChannelFault.INITIAL_SIZE;
                        case INITIAL_CHANNEL_POSITION -> ChannelFault.INITIAL_POSITION;
                        case EARLY_EOF -> ChannelFault.EARLY_EOF;
                        case EXTRA_BYTE -> ChannelFault.EXTRA_BYTE;
                        case POST_READ_CHANNEL_SIZE -> ChannelFault.POST_READ_SIZE;
                        case POST_READ_CHANNEL_POSITION -> ChannelFault.POST_READ_POSITION;
                        case CHANNEL_RUNTIME -> ChannelFault.RUNTIME;
                        default -> ChannelFault.NONE;
                    };
            channel = new ScriptedChannel(encoded, channelFault, this);
            return channel;
        }

        @Override
        public <V extends FileAttributeView> V getFileAttributeView(
                Path path, Class<V> type, LinkOption... options) {
            assertEquals(BasicFileAttributeView.class, type);
            assertEquals(List.of(LinkOption.NOFOLLOW_LINKS), List.of(options));
            if (fault == AcquisitionFault.NULL_ATTRIBUTE_VIEW) {
                activateFault(FaultBoundary.INITIAL_ATTRIBUTE_VIEW);
                return null;
            }
            return type.cast(new ScriptedAttributeView(this));
        }

        BasicFileAttributes readAttributes() throws IOException {
            int occurrence = attributeReads.incrementAndGet();
            if (fault == AcquisitionFault.MISSING && occurrence == 1) {
                activateFault(FaultBoundary.INITIAL_ATTRIBUTE_READ);
                throw new NoSuchFileException(FAILURE_CANARY);
            }
            if (fault == AcquisitionFault.UNREADABLE && occurrence == 1) {
                activateFault(FaultBoundary.INITIAL_ATTRIBUTE_READ);
                throw new AccessDeniedException(FAILURE_CANARY);
            }
            if (fault == null) {
                return currentAttributes();
            }
            if (occurrence == 1) {
                return switch (fault) {
                    case DIRECTORY -> activateFault(
                            FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                            stable.withType(EntryType.DIRECTORY));
                    case OTHER -> activateFault(
                            FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                            stable.withType(EntryType.OTHER));
                    case NULL_IDENTITY -> activateFault(
                            FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                            stable.withIdentity(null));
                    case NEGATIVE_SIZE -> activateFault(
                            FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                            stable.withSize(-1L));
                    case NULL_LAST_MODIFIED -> activateFault(
                            FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                            stable.withLastModified(null));
                    case NULL_CREATION -> activateFault(
                            FaultBoundary.INITIAL_ATTRIBUTE_OBSERVATION,
                            stable.withCreation(null));
                    default -> stable;
                };
            }
            if (occurrence == 2) {
                return switch (fault) {
                    case POST_OPEN_IDENTITY -> activateFault(
                            FaultBoundary.POST_OPEN_NAMED_STATE,
                            stable.withIdentity("replacement-identity"));
                    case POST_OPEN_TYPE -> activateFault(
                            FaultBoundary.POST_OPEN_NAMED_STATE,
                            stable.withType(EntryType.DIRECTORY));
                    case POST_OPEN_SIZE -> activateFault(
                            FaultBoundary.POST_OPEN_NAMED_STATE,
                            stable.withSize(stable.size() + 1L));
                    case POST_OPEN_LAST_MODIFIED -> activateFault(
                            FaultBoundary.POST_OPEN_NAMED_STATE,
                            stable.withLastModified(FileTime.fromMillis(31L)));
                    case POST_OPEN_CREATION -> activateFault(
                            FaultBoundary.POST_OPEN_NAMED_STATE,
                            stable.withCreation(FileTime.fromMillis(41L)));
                    default -> currentAttributes();
                };
            }
            if (occurrence == 4 && fault == AcquisitionFault.AFTER_READ_IDENTITY) {
                return activateFault(
                        FaultBoundary.POST_READ_NAMED_STATE,
                        stable.withIdentity("after-read-identity"));
            }
            if (occurrence == 5 && fault == AcquisitionFault.AFTER_CLOSE_SIZE) {
                return activateFault(
                        FaultBoundary.POST_CLOSE_NAMED_STATE,
                        stable.withSize(stable.size() + 1L));
            }
            if (occurrence == 6
                    && fault == AcquisitionFault.BEFORE_PARSE_LAST_MODIFIED) {
                return activateFault(
                        FaultBoundary.BEFORE_PARSE_NAMED_STATE,
                        stable.withLastModified(FileTime.fromMillis(51L)));
            }
            return currentAttributes();
        }

        private void activateFault(FaultBoundary boundary) {
            if (fault == null) {
                throw new AssertionError("stable acquisition activated a fault");
            }
            faultActivations++;
            if (activatedBoundary == null) {
                activatedBoundary = boundary;
            }
        }

        private BasicFileAttributes activateFault(
                FaultBoundary boundary, BasicFileAttributes attributes) {
            activateFault(boundary);
            return attributes;
        }

        private BasicFileAttributes currentAttributes() {
            return mutatedIdentity ? stable.withIdentity("post-parse-identity") : stable;
        }

        @Override
        public SecureDirectoryStream<Path> newDirectoryStream(
                Path path, LinkOption... options) {
            throw new AssertionError("unexpected directory traversal");
        }

        @Override
        public void deleteFile(Path path) {
            throw new AssertionError("unexpected delete");
        }

        @Override
        public void deleteDirectory(Path path) {
            throw new AssertionError("unexpected delete");
        }

        @Override
        public void move(
                Path source,
                SecureDirectoryStream<Path> targetDirectory,
                Path target) {
            throw new AssertionError("unexpected move");
        }

        @Override
        public <V extends FileAttributeView> V getFileAttributeView(Class<V> type) {
            throw new AssertionError("unexpected root attribute access");
        }

        @Override
        public Iterator<Path> iterator() {
            return Collections.emptyIterator();
        }

        @Override
        public void close() {
            // The acquirer owns only control channels, not its caller-supplied root directory.
        }
    }

    private static final class ScriptedAttributeView implements BasicFileAttributeView {
        private final ScriptedSecureDirectoryStream directory;

        private ScriptedAttributeView(ScriptedSecureDirectoryStream directory) {
            this.directory = directory;
        }

        @Override
        public String name() {
            return "basic";
        }

        @Override
        public BasicFileAttributes readAttributes() throws IOException {
            return directory.readAttributes();
        }

        @Override
        public void setTimes(
                FileTime lastModifiedTime,
                FileTime lastAccessTime,
                FileTime createTime) {
            throw new AssertionError("unexpected attribute mutation");
        }
    }

    private enum EntryType {
        REGULAR,
        DIRECTORY,
        OTHER
    }

    private record ScriptedAttributes(
            FileTime lastModifiedTime,
            FileTime lastAccessTime,
            FileTime creationTime,
            EntryType type,
            long size,
            Object fileKey)
            implements BasicFileAttributes {
        static ScriptedAttributes regular(long size) {
            return new ScriptedAttributes(
                    FileTime.fromMillis(11L),
                    FileTime.fromMillis(12L),
                    FileTime.fromMillis(21L),
                    EntryType.REGULAR,
                    size,
                    "stable-control-identity");
        }

        ScriptedAttributes withIdentity(Object identity) {
            return new ScriptedAttributes(
                    lastModifiedTime,
                    lastAccessTime,
                    creationTime,
                    type,
                    size,
                    identity);
        }

        ScriptedAttributes withType(EntryType replacementType) {
            return new ScriptedAttributes(
                    lastModifiedTime,
                    lastAccessTime,
                    creationTime,
                    replacementType,
                    size,
                    fileKey);
        }

        ScriptedAttributes withSize(long replacementSize) {
            return new ScriptedAttributes(
                    lastModifiedTime,
                    lastAccessTime,
                    creationTime,
                    type,
                    replacementSize,
                    fileKey);
        }

        ScriptedAttributes withLastModified(FileTime replacementTime) {
            return new ScriptedAttributes(
                    replacementTime,
                    lastAccessTime,
                    creationTime,
                    type,
                    size,
                    fileKey);
        }

        ScriptedAttributes withCreation(FileTime replacementTime) {
            return new ScriptedAttributes(
                    lastModifiedTime,
                    lastAccessTime,
                    replacementTime,
                    type,
                    size,
                    fileKey);
        }

        @Override
        public boolean isRegularFile() {
            return type == EntryType.REGULAR;
        }

        @Override
        public boolean isDirectory() {
            return type == EntryType.DIRECTORY;
        }

        @Override
        public boolean isSymbolicLink() {
            return false;
        }

        @Override
        public boolean isOther() {
            return type == EntryType.OTHER;
        }
    }

    private enum ChannelFault {
        NONE,
        CLOSED,
        INITIAL_SIZE,
        INITIAL_POSITION,
        EARLY_EOF,
        EXTRA_BYTE,
        POST_READ_SIZE,
        POST_READ_POSITION,
        RUNTIME
    }

    private static final class ScriptedChannel implements SeekableByteChannel {
        private final byte[] encoded;
        private final ChannelFault fault;
        private final ScriptedSecureDirectoryStream directory;
        private int position;
        private boolean open;
        private boolean readAttempted;
        private boolean extraByteReturned;

        private ScriptedChannel(
                byte[] encoded,
                ChannelFault fault,
                ScriptedSecureDirectoryStream directory) {
            this.encoded = encoded.clone();
            this.fault = fault;
            this.directory = directory;
            this.open = fault != ChannelFault.CLOSED;
        }

        boolean closed() {
            return !open;
        }

        @Override
        public int read(ByteBuffer destination) {
            readAttempted = true;
            if (fault == ChannelFault.EARLY_EOF) {
                directory.activateFault(FaultBoundary.CONTROL_READ);
                return -1;
            }
            if (position < encoded.length) {
                int count = Math.min(destination.remaining(), encoded.length - position);
                destination.put(encoded, position, count);
                position += count;
                return count;
            }
            if (fault == ChannelFault.EXTRA_BYTE
                    && !extraByteReturned
                    && destination.hasRemaining()) {
                directory.activateFault(FaultBoundary.EXTRA_BYTE_PROBE);
                destination.put((byte) 'x');
                extraByteReturned = true;
                return 1;
            }
            return -1;
        }

        @Override
        public int write(ByteBuffer source) {
            throw new AssertionError("unexpected write");
        }

        @Override
        public long position() {
            if (fault == ChannelFault.INITIAL_POSITION) {
                directory.activateFault(FaultBoundary.INITIAL_CHANNEL_STATE);
                return position + 1L;
            }
            if (fault == ChannelFault.POST_READ_POSITION && readAttempted) {
                directory.activateFault(FaultBoundary.POST_READ_CHANNEL_STATE);
                return position + 1L;
            }
            return position;
        }

        @Override
        public SeekableByteChannel position(long newPosition) {
            throw new AssertionError("unexpected seek");
        }

        @Override
        public long size() {
            if (fault == ChannelFault.RUNTIME) {
                directory.activateFault(FaultBoundary.INITIAL_CHANNEL_STATE);
                throw new IllegalStateException(FAILURE_CANARY);
            }
            if (fault == ChannelFault.INITIAL_SIZE) {
                directory.activateFault(FaultBoundary.INITIAL_CHANNEL_STATE);
                return encoded.length + 1L;
            }
            if (fault == ChannelFault.POST_READ_SIZE && readAttempted) {
                directory.activateFault(FaultBoundary.POST_READ_CHANNEL_STATE);
                return encoded.length + 1L;
            }
            return encoded.length;
        }

        @Override
        public SeekableByteChannel truncate(long size) {
            throw new AssertionError("unexpected truncate");
        }

        @Override
        public boolean isOpen() {
            if (fault == ChannelFault.CLOSED) {
                directory.activateFault(FaultBoundary.INITIAL_CHANNEL_STATE);
            }
            return open;
        }

        @Override
        public void close() {
            open = false;
        }
    }
}
