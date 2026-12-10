package dev.fixtureguard.core.selection;

import static dev.fixtureguard.core.selection.FixtureSelectionError.DIRECT_CONTROL_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ESCAPING_CONTROL_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_IO;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONFIGURATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_ENCODING;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_LOCATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_YAML;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_UTF8;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_WAIVER;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.NONREGULAR_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNREADABLE_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_CONTROL_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ZERO_SELECTED_FILES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ResolvedFixtureSelectorTest {
    private static final int CONTROL_LIMIT = 1_048_576;
    private static final String SAFE_FINGERPRINT = "fgfp1:" + "4".repeat(64);

    @TempDir
    Path temporaryDirectory;

    @Test
    void resolvesOneImmutableCompleteSelectionWithDefaultsAndNoWaiver() throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(root, List.of("fixtures", "fixtures/a.txt"), null);
        write(root, "fixtures/b.txt", "synthetic-b");
        write(root, "fixtures/a.txt", "synthetic-a");

        ResolvedFixtureSelection result =
                ResolvedFixtureSelector.resolveAndLoad(configuration);

        assertEquals(Set.of("email", "payment_card", "iban"), result.detectorIds());
        assertTrue(result.waivers().isEmpty());
        assertEquals(
                List.of("fixtures/a.txt", "fixtures/b.txt"),
                result.fixtures().stream().map(LoadedFixture::relativePath).toList());
        assertThrows(UnsupportedOperationException.class, () -> result.detectorIds().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.waivers().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.fixtures().clear());
    }

    @Test
    void resolvesValidWaiverAndFullDetectorReplacement() throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(
                root,
                List.of("fixture.txt"),
                "policy/waivers.yml",
                List.of("fr_phone", "public_ipv4"));
        write(root, "fixture.txt", "synthetic");
        write(root, "policy/waivers.yml", validWaiver());

        ResolvedFixtureSelection result =
                ResolvedFixtureSelector.resolveAndLoad(configuration);

        assertEquals(Set.of("public_ipv4", "fr_phone"), result.detectorIds());
        assertEquals(1, result.waivers().size());
        assertEquals(List.of("fixture.txt"), paths(result));
    }

    @Test
    void rejectsNullRelativeWrongSuffixMissingAndDirectoryLocations() throws Exception {
        Path root = repository();

        assertFailure(INVALID_CONTROL_LOCATION, () -> ResolvedFixtureSelector.resolveAndLoad(null));
        assertFailure(
                INVALID_CONTROL_LOCATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(Path.of("fixtureguard.yml")));
        assertFailure(
                INVALID_CONTROL_LOCATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(root.resolve("fixtureguard.yaml")));
        assertFailure(
                MISSING_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(root.resolve("missing.yml")));
        Files.createDirectory(root.resolve("directory.yml"));
        assertFailure(
                NONREGULAR_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(root.resolve("directory.yml")));

        assertFailure(
                INVALID_CONTROL_LOCATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(root.resolve("fixtureguard.YML")));

        String marker = "controlled-provider-path-marker";
        Path hostilePath = (Path) Proxy.newProxyInstance(
                Path.class.getClassLoader(),
                new Class<?>[] {Path.class},
                (proxy, method, arguments) -> {
                    throw new IllegalStateException(marker);
                });
        FixtureSelectionException hostileFailure = assertFailure(
                INVALID_CONTROL_LOCATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(hostilePath));
        assertFalse(hostileFailure.getMessage().contains(marker));
    }

    @Test
    void rejectsUnreadableConfigurationWherePosixPermissionsAreEnforced() throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(root, List.of("fixture.txt"), null);
        write(root, "fixture.txt", "synthetic");
        assumeTrue(Files.getFileStore(configuration).supportsFileAttributeView("posix"));
        Set<PosixFilePermission> original = Files.getPosixFilePermissions(configuration);
        try {
            Files.setPosixFilePermissions(
                    configuration, PosixFilePermissions.fromString("---------"));
            assumeFalse(Files.isReadable(configuration));
            assertFailure(
                    UNREADABLE_CONTROL_INPUT,
                    () -> ResolvedFixtureSelector.resolveAndLoad(configuration));
        } finally {
            Files.setPosixFilePermissions(configuration, original);
        }
    }

    @Test
    void mapsRootOpenRuntimeFailureWithoutCauseOrMarker() throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(root, List.of("fixture.txt"), null);
        write(root, "fixture.txt", "synthetic");
        String marker = "controlled-root-open-runtime-marker";
        AtomicInteger parserCheckpoints = new AtomicInteger();
        ResolutionHook hook = new ResolutionHook() {
            @Override
            public DirectoryStream<Path> openRoot(Path ignored) {
                throw new IllegalStateException(marker);
            }

            @Override
            public void reached(ResolutionCheckpoint checkpoint, String safePath) {
                if (checkpoint == ResolutionCheckpoint.CONTROL_BEFORE_PARSE) {
                    parserCheckpoints.incrementAndGet();
                }
            }
        };

        FixtureSelectionException failure = assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
        assertFalse(failure.getMessage().contains(marker));
        assertFalse(failure.toString().contains(marker));
        assertEquals(0, parserCheckpoints.get());
    }

    @Test
    void rejectsFinalSymlinkButCanonicalizesAnAncestorAlias() throws Exception {
        Path root = repository();
        Path realConfiguration = write(root, "real.yml", minimalConfiguration("fixture.txt"));
        write(root, "fixture.txt", "synthetic");
        Path terminalAlias = root.resolve("alias.yml");
        createSymlink(terminalAlias, Path.of("real.yml"));

        assertFailure(
                UNSUPPORTED_CONTROL_SYMLINK,
                () -> ResolvedFixtureSelector.resolveAndLoad(terminalAlias));

        Path realParent = Files.createDirectory(temporaryDirectory.resolve("aliased-root"));
        assumeSecureCapabilities(realParent);
        Path parentAlias = temporaryDirectory.resolve("root-alias");
        createSymlink(parentAlias, realParent);
        write(realParent, "fixture.txt", "synthetic");
        write(realParent, "fixtureguard.yml", minimalConfiguration("fixture.txt"));

        assertEquals(
                List.of("fixture.txt"),
                paths(ResolvedFixtureSelector.resolveAndLoad(
                        parentAlias.resolve("fixtureguard.yml").toAbsolutePath())));
    }

    @Test
    void failsWhenSecureDirectoryCapabilityIsUnavailable() throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(root, List.of("fixture.txt"), null);
        write(root, "fixture.txt", "synthetic");
        AtomicBoolean gateReached = new AtomicBoolean();
        AtomicInteger parserCheckpoints = new AtomicInteger();
        ResolutionHook hook = new ResolutionHook() {
            @Override
            public boolean secureDirectoryAvailable(
                    DirectoryStream<Path> openedRoot,
                    SecureDirectoryStream<Path> secureRoot) {
                assertTrue(secureRoot != null);
                gateReached.set(true);
                return false;
            }

            @Override
            public void reached(ResolutionCheckpoint checkpoint, String safePath) {
                if (checkpoint == ResolutionCheckpoint.CONTROL_BEFORE_PARSE) {
                    parserCheckpoints.incrementAndGet();
                }
            }
        };

        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
        assertTrue(gateReached.get());
        assertEquals(0, parserCheckpoints.get());
    }

    @Test
    void failsUnsupportedNoFollowOperationsWithoutFallbackOrParserInvocation()
            throws Exception {
        Path controlRoot = repository();
        Path controlConfiguration =
                writeConfiguration(controlRoot, List.of("fixture.txt"), null);
        write(controlRoot, "fixture.txt", "synthetic");
        AtomicInteger controlOpenAttempts = new AtomicInteger();
        AtomicInteger parserCheckpoints = new AtomicInteger();
        ResolutionHook controlHook = new ResolutionHook() {
            @Override
            public SeekableByteChannel openControl(
                    SecureDirectoryStream<Path> directory,
                    Path name,
                    Set<? extends OpenOption> options) {
                assertTrue(options.contains(LinkOption.NOFOLLOW_LINKS));
                controlOpenAttempts.incrementAndGet();
                throw new UnsupportedOperationException("controlled-no-follow-marker");
            }

            @Override
            public void reached(ResolutionCheckpoint checkpoint, String safePath) {
                if (checkpoint == ResolutionCheckpoint.CONTROL_BEFORE_PARSE) {
                    parserCheckpoints.incrementAndGet();
                }
            }
        };
        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        controlConfiguration, controlHook));
        assertEquals(1, controlOpenAttempts.get());
        assertEquals(0, parserCheckpoints.get());

        Path directoryRoot = repository();
        Path directoryConfiguration =
                writeConfiguration(
                        directoryRoot,
                        List.of("fixture.txt"),
                        "policy/waiver.yml");
        write(directoryRoot, "fixture.txt", "synthetic");
        write(directoryRoot, "policy/waiver.yml", emptyWaiver());
        AtomicInteger directoryOpenAttempts = new AtomicInteger();
        ResolutionHook directoryHook = new ResolutionHook() {
            @Override
            public SecureDirectoryStream<Path> openDirectory(
                    SecureDirectoryStream<Path> directory,
                    Path name,
                    LinkOption... options) {
                assertEquals(List.of(LinkOption.NOFOLLOW_LINKS), List.of(options));
                directoryOpenAttempts.incrementAndGet();
                throw new UnsupportedOperationException("controlled-directory-marker");
            }
        };
        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        directoryConfiguration, directoryHook));
        assertEquals(1, directoryOpenAttempts.get());
    }

    @Test
    void failsOnNullRootOrControlIdentityWithoutFallback() throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(root, List.of("fixture.txt"), null);
        write(root, "fixture.txt", "synthetic");

        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        configuration,
                        attributesHook(
                                ResolutionCheckpoint.ROOT_OPENED,
                                null,
                                1,
                                attributes -> new ChangedAttributes(
                                        attributes,
                                        null,
                                        attributes.size(),
                                        attributes.lastModifiedTime(),
                                        attributes.creationTime(),
                                        EntryType.UNCHANGED))));
        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        configuration,
                        attributesHook(
                                ResolutionCheckpoint.CONTROL_OBSERVED,
                                "fixtureguard.yml",
                                1,
                        attributes -> new ChangedAttributes(
                                        attributes,
                                        null,
                                        attributes.size(),
                                        attributes.lastModifiedTime(),
                                        attributes.creationTime(),
                                        EntryType.UNCHANGED))));
    }

    @Test
    void rejectsStableOtherControlBeforeOpenOrParsing() throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(root, List.of("fixture.txt"), null);
        write(root, "fixture.txt", "synthetic");
        AtomicInteger openAttempts = new AtomicInteger();
        AtomicInteger parserCheckpoints = new AtomicInteger();
        ResolutionHook hook = new ResolutionHook() {
            @Override
            public BasicFileAttributes observed(
                    ResolutionCheckpoint checkpoint,
                    String safePath,
                    BasicFileAttributes attributes) {
                if (checkpoint == ResolutionCheckpoint.CONTROL_OBSERVED
                        && "fixtureguard.yml".equals(safePath)) {
                    return new ChangedAttributes(
                            attributes,
                            attributes.fileKey(),
                            attributes.size(),
                            attributes.lastModifiedTime(),
                            attributes.creationTime(),
                            EntryType.OTHER);
                }
                return attributes;
            }

            @Override
            public SeekableByteChannel openControl(
                    SecureDirectoryStream<Path> directory,
                    Path name,
                    Set<? extends OpenOption> options)
                    throws IOException {
                openAttempts.incrementAndGet();
                return ResolutionHook.super.openControl(directory, name, options);
            }

            @Override
            public void reached(ResolutionCheckpoint checkpoint, String safePath) {
                if (checkpoint == ResolutionCheckpoint.CONTROL_BEFORE_PARSE) {
                    parserCheckpoints.incrementAndGet();
                }
            }
        };

        assertFailure(
                NONREGULAR_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
        assertEquals(0, openAttempts.get());
        assertEquals(0, parserCheckpoints.get());
    }

    @Test
    void enforcesEmptyExactAndOversizedConfigurationBoundaries() throws Exception {
        Path emptyRoot = repository();
        Path empty = Files.write(emptyRoot.resolve("empty.yml"), new byte[0]);
        assertFailure(
                INVALID_CONTROL_YAML,
                () -> ResolvedFixtureSelector.resolveAndLoad(empty));

        Path exactRoot = repository();
        write(exactRoot, "fixture.txt", "synthetic");
        Path exact = Files.write(
                exactRoot.resolve("exact.yml"),
                paddedControl(minimalConfiguration("fixture.txt"), CONTROL_LIMIT));
        assertEquals(
                List.of("fixture.txt"),
                paths(ResolvedFixtureSelector.resolveAndLoad(exact)));

        Path oversizedRoot = repository();
        write(oversizedRoot, "fixture.txt", "synthetic");
        Path oversized = Files.write(
                oversizedRoot.resolve("oversized.yml"),
                paddedControl(minimalConfiguration("fixture.txt"), CONTROL_LIMIT + 1));
        AtomicInteger parserCheckpoints = new AtomicInteger();
        assertFailure(
                UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        oversized,
                        parserCheckpointCounter("oversized.yml", parserCheckpoints)));
        assertEquals(0, parserCheckpoints.get());
    }

    @Test
    void enforcesEmptyExactAndOversizedWaiverBoundariesIndependently() throws Exception {
        Path emptyRoot = repository();
        Path emptyConfiguration =
                writeConfiguration(emptyRoot, List.of("fixture.txt"), "waiver.yml");
        write(emptyRoot, "fixture.txt", "synthetic");
        Files.write(emptyRoot.resolve("waiver.yml"), new byte[0]);
        assertFailure(
                INVALID_CONTROL_YAML,
                () -> ResolvedFixtureSelector.resolveAndLoad(emptyConfiguration));

        Path exactRoot = repository();
        Path exactConfiguration =
                writeConfiguration(exactRoot, List.of("fixture.txt"), "waiver.yml");
        write(exactRoot, "fixture.txt", "synthetic");
        Files.write(
                exactRoot.resolve("waiver.yml"),
                paddedControl(validWaiver(), CONTROL_LIMIT));
        assertEquals(
                1,
                ResolvedFixtureSelector.resolveAndLoad(exactConfiguration)
                        .waivers()
                        .size());

        Path oversizedRoot = repository();
        Path oversizedConfiguration =
                writeConfiguration(oversizedRoot, List.of("fixture.txt"), "waiver.yml");
        write(oversizedRoot, "fixture.txt", "synthetic");
        Files.write(
                oversizedRoot.resolve("waiver.yml"),
                paddedControl(validWaiver(), CONTROL_LIMIT + 1));
        AtomicInteger parserCheckpoints = new AtomicInteger();
        assertFailure(
                UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        oversizedConfiguration,
                        parserCheckpointCounter("waiver.yml", parserCheckpoints)));
        assertEquals(0, parserCheckpoints.get());
    }

    @Test
    void rejectsEarlyEofGrowthAndChannelSizeOrPositionMismatch() throws Exception {
        assertControlRace(
                ResolutionCheckpoint.CONTROL_BEFORE_READ,
                configuration -> truncate(configuration, Files.size(configuration) - 1L));
        assertControlRace(
                ResolutionCheckpoint.CONTROL_BEFORE_READ,
                configuration -> Files.write(
                        configuration,
                        new byte[] {'x'},
                        StandardOpenOption.APPEND));
        assertChannelFailure(ChannelFault.SIZE);
        assertChannelFailure(ChannelFault.POSITION);
        assertChannelFailure(ChannelFault.EARLY_EOF);
        assertChannelFailure(ChannelFault.EXTRA_BYTE);
        assertChannelFailure(ChannelFault.POST_READ_SIZE);
        assertChannelFailure(ChannelFault.POST_READ_POSITION);
        FixtureSelectionException runtimeFailure =
                assertChannelFailure(ChannelFault.RUNTIME);
        assertFalse(runtimeFailure.getMessage().contains("controlled-channel-runtime-marker"));
    }

    @Test
    void rejectsObservableIdentityTypeSizeAndChangeStateMismatches() throws Exception {
        for (AttributeFault fault : AttributeFault.values()) {
            Path root = repository();
            Path configuration = writeConfiguration(root, List.of("fixture.txt"), null);
            write(root, "fixture.txt", "synthetic");
            AtomicInteger observations = new AtomicInteger();
            AtomicInteger parserCheckpoints = new AtomicInteger();
            ResolutionHook hook = new ResolutionHook() {
                @Override
                public BasicFileAttributes observed(
                        ResolutionCheckpoint checkpoint,
                        String safePath,
                        BasicFileAttributes attributes) {
                    if (checkpoint != ResolutionCheckpoint.CONTROL_OBSERVED
                            || !"fixtureguard.yml".equals(safePath)
                            || observations.incrementAndGet() != 2) {
                        return attributes;
                    }
                    return fault.apply(attributes);
                }

                @Override
                public void reached(ResolutionCheckpoint checkpoint, String safePath) {
                    if (checkpoint == ResolutionCheckpoint.CONTROL_BEFORE_PARSE
                            && "fixtureguard.yml".equals(safePath)) {
                        parserCheckpoints.incrementAndGet();
                    }
                }
            };

            assertFailure(
                    INCOMPLETE_CONTROL_INPUT,
                    () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
            assertEquals(0, parserCheckpoints.get());
        }
    }

    @Test
    void comparesInitialRootStateAndRevalidatesRootAfterParserFailure()
            throws Exception {
        Path initialRoot = repository();
        Path initialConfiguration =
                writeConfiguration(initialRoot, List.of("fixture.txt"), null);
        write(initialRoot, "fixture.txt", "synthetic");
        Object replacedIdentity = new Object();
        ResolutionHook initialReplacement = new ResolutionHook() {
            @Override
            public BasicFileAttributes observed(
                    ResolutionCheckpoint checkpoint,
                    String safePath,
                    BasicFileAttributes attributes) {
                return checkpoint == ResolutionCheckpoint.ROOT_OPENED
                        ? new ChangedAttributes(
                                attributes,
                                replacedIdentity,
                                attributes.size(),
                                attributes.lastModifiedTime(),
                                attributes.creationTime(),
                                EntryType.UNCHANGED)
                        : attributes;
            }
        };
        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        initialConfiguration, initialReplacement));

        Path parserRoot = repository();
        Path malformed = write(parserRoot, "fixtureguard.yml", "schema: [");
        AtomicInteger rootObservations = new AtomicInteger();
        Object laterIdentity = new Object();
        ResolutionHook parserFailureReplacement = new ResolutionHook() {
            @Override
            public BasicFileAttributes observed(
                    ResolutionCheckpoint checkpoint,
                    String safePath,
                    BasicFileAttributes attributes) {
                if (checkpoint == ResolutionCheckpoint.ROOT_OPENED
                        && rootObservations.incrementAndGet() > 2) {
                    return new ChangedAttributes(
                            attributes,
                            laterIdentity,
                            attributes.size(),
                            attributes.lastModifiedTime(),
                            attributes.creationTime(),
                            EntryType.UNCHANGED);
                }
                return attributes;
            }
        };
        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        malformed, parserFailureReplacement));
        assertTrue(rootObservations.get() > 2);
    }

    @Test
    void rejectsObservableRemovalReplacementAndTypeChange() throws Exception {
        assertControlRace(
                ResolutionCheckpoint.CONTROL_BEFORE_READ,
                Files::delete);
        assertControlRace(
                ResolutionCheckpoint.CONTROL_BEFORE_READ,
                configuration -> {
                    Path original = configuration.resolveSibling("original.tmp");
                    Files.move(configuration, original);
                    Files.writeString(
                            configuration,
                            minimalConfiguration("fixture.txt"),
                            UTF_8);
                });
        assertControlRace(
                ResolutionCheckpoint.CONTROL_BEFORE_READ,
                configuration -> {
                    Files.delete(configuration);
                    Files.createDirectory(configuration);
                });
    }

    @Test
    void observableRacePrecedesMalformedParserOutcome() throws Exception {
        Path root = repository();
        Path configuration = write(root, "fixtureguard.yml", "schema: [");
        ResolutionHook hook = mutateOnce(
                ResolutionCheckpoint.CONTROL_AFTER_READ,
                "fixtureguard.yml",
                () -> Files.write(
                        configuration,
                        new byte[] {'x'},
                        StandardOpenOption.APPEND));

        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
    }

    @Test
    void waiverReplacementPrecedesAliasClassificationAndWaiverPhasesRevalidate()
            throws Exception {
        Path aliasRoot = repository();
        Path aliasConfiguration =
                writeConfiguration(aliasRoot, List.of("fixture.txt"), "waiver.yml");
        write(aliasRoot, "fixture.txt", "synthetic");
        Path alias = aliasRoot.resolve("waiver.yml");
        try {
            Files.createLink(alias, aliasConfiguration);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }
        ResolutionHook replaceAlias = mutateOnce(
                ResolutionCheckpoint.CONTROL_BEFORE_PARSE,
                "waiver.yml",
                () -> {
                    Files.move(
                            alias,
                            aliasRoot.resolve("waiver-original.tmp"),
                            StandardCopyOption.REPLACE_EXISTING);
                    write(aliasRoot, "waiver.yml", emptyWaiver());
                });
        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        aliasConfiguration, replaceAlias));

        for (ResolutionCheckpoint checkpoint : List.of(
                ResolutionCheckpoint.CONTROL_AFTER_PARSE,
                ResolutionCheckpoint.BEFORE_SELECTION,
                ResolutionCheckpoint.AFTER_SELECTION)) {
            Path root = repository();
            Path configuration =
                    writeConfiguration(root, List.of("fixture.txt"), "waiver.yml");
            write(root, "fixture.txt", "synthetic");
            Path waiver = write(root, "waiver.yml", emptyWaiver());
            ResolutionHook hook = mutateOnce(
                    checkpoint,
                    checkpoint == ResolutionCheckpoint.CONTROL_AFTER_PARSE
                            ? "waiver.yml"
                            : null,
                    () -> Files.write(
                            waiver,
                            new byte[] {'x'},
                            StandardOpenOption.APPEND));

            assertFailure(
                    INCOMPLETE_CONTROL_INPUT,
                    () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
        }
    }

    @Test
    void revalidatesAfterParsingAndBeforeAndAfterSelection() throws Exception {
        for (ResolutionCheckpoint checkpoint : List.of(
                ResolutionCheckpoint.CONTROL_AFTER_PARSE,
                ResolutionCheckpoint.BEFORE_SELECTION,
                ResolutionCheckpoint.AFTER_SELECTION)) {
            Path root = repository();
            Path configuration = writeConfiguration(root, List.of("fixture.txt"), null);
            write(root, "fixture.txt", "synthetic");
            ResolutionHook hook = mutateOnce(
                    checkpoint,
                    checkpoint == ResolutionCheckpoint.CONTROL_AFTER_PARSE
                            ? "fixtureguard.yml"
                            : null,
                    () -> Files.write(
                            configuration,
                            new byte[] {'x'},
                            StandardOpenOption.APPEND));

            assertFailure(
                    INCOMPLETE_CONTROL_INPUT,
                    () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
        }
    }

    @Test
    void rejectsInvalidWaiverLinkageContentAndControlAliases() throws Exception {
        Path malformedRoot = repository();
        Path malformedConfiguration =
                writeConfiguration(malformedRoot, List.of("fixture.txt"), "waiver.yml");
        write(malformedRoot, "fixture.txt", "synthetic");
        write(malformedRoot, "waiver.yml", "schema: [");
        assertFailure(
                INVALID_CONTROL_YAML,
                () -> ResolvedFixtureSelector.resolveAndLoad(malformedConfiguration));

        Path samePathRoot = repository();
        Path samePathConfiguration =
                writeConfiguration(samePathRoot, List.of("fixture.txt"), "fixtureguard.yml");
        write(samePathRoot, "fixture.txt", "synthetic");
        assertFailure(
                INVALID_CONFIGURATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(samePathConfiguration));

        Path hardLinkRoot = repository();
        Path hardLinkConfiguration =
                writeConfiguration(hardLinkRoot, List.of("fixture.txt"), "waiver.yml");
        write(hardLinkRoot, "fixture.txt", "synthetic");
        try {
            Files.createLink(hardLinkRoot.resolve("waiver.yml"), hardLinkConfiguration);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }
        assertFailure(
                INVALID_CONFIGURATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(hardLinkConfiguration));
    }

    @Test
    void mapsWaiverEncodingAndDomainFailuresWithoutPartialResults()
            throws Exception {
        Path encodingRoot = repository();
        Path encodingConfiguration =
                writeConfiguration(encodingRoot, List.of("fixture.txt"), "waiver.yml");
        write(encodingRoot, "fixture.txt", "synthetic");
        Files.write(encodingRoot.resolve("waiver.yml"), new byte[] {(byte) 0xc3});
        assertFailure(
                INVALID_CONTROL_ENCODING,
                () -> ResolvedFixtureSelector.resolveAndLoad(encodingConfiguration));

        Path domainRoot = repository();
        Path domainConfiguration =
                writeConfiguration(domainRoot, List.of("fixture.txt"), "waiver.yml");
        write(domainRoot, "fixture.txt", "synthetic");
        write(
                domainRoot,
                "waiver.yml",
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "   "
                    expiry: "2030-12-31"
                """.formatted(SAFE_FINGERPRINT));
        assertFailure(
                INVALID_WAIVER,
                () -> ResolvedFixtureSelector.resolveAndLoad(domainConfiguration));

        Path unreadableRoot = repository();
        Path unreadableConfiguration =
                writeConfiguration(unreadableRoot, List.of("fixture.txt"), "waiver.yml");
        write(unreadableRoot, "fixture.txt", "synthetic");
        write(unreadableRoot, "waiver.yml", emptyWaiver());
        String marker = "controlled-waiver-access-marker";
        ResolutionHook unreadableHook = new ResolutionHook() {
            @Override
            public SeekableByteChannel openControl(
                    SecureDirectoryStream<Path> directory,
                    Path name,
                    Set<? extends OpenOption> options)
                    throws IOException {
                if ("waiver.yml".equals(name.toString())) {
                    throw new AccessDeniedException(marker);
                }
                return ResolutionHook.super.openControl(directory, name, options);
            }
        };
        FixtureSelectionException unreadableFailure = assertFailure(
                UNREADABLE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        unreadableConfiguration, unreadableHook));
        assertFalse(unreadableFailure.getMessage().contains(marker));
    }

    @Test
    void rejectsWrongSuffixEscapingMissingSymlinkedAndNonregularWaiverLinks()
            throws Exception {
        Path suffixRoot = repository();
        Path wrongSuffix =
                writeConfiguration(suffixRoot, List.of("fixture.txt"), "waiver.yaml");
        write(suffixRoot, "fixture.txt", "synthetic");
        assertFailure(
                INVALID_CONFIGURATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(wrongSuffix));

        Path escapingRoot = repository();
        Path escaping =
                writeConfiguration(escapingRoot, List.of("fixture.txt"), "../waiver.yml");
        write(escapingRoot, "fixture.txt", "synthetic");
        assertFailure(
                INVALID_CONFIGURATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(escaping));

        Path missingRoot = repository();
        Path missing =
                writeConfiguration(missingRoot, List.of("fixture.txt"), "missing.yml");
        write(missingRoot, "fixture.txt", "synthetic");
        assertFailure(
                MISSING_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(missing));

        Path symlinkRoot = repository();
        Path symlinked =
                writeConfiguration(symlinkRoot, List.of("fixture.txt"), "waiver.yml");
        write(symlinkRoot, "fixture.txt", "synthetic");
        write(symlinkRoot, "real-waiver.yml", emptyWaiver());
        createSymlink(symlinkRoot.resolve("waiver.yml"), Path.of("real-waiver.yml"));
        assertFailure(
                UNSUPPORTED_CONTROL_SYMLINK,
                () -> ResolvedFixtureSelector.resolveAndLoad(symlinked));

        Path directoryRoot = repository();
        Path directory =
                writeConfiguration(directoryRoot, List.of("fixture.txt"), "waiver.yml");
        write(directoryRoot, "fixture.txt", "synthetic");
        Files.createDirectory(directoryRoot.resolve("waiver.yml"));
        assertFailure(
                NONREGULAR_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(directory));
    }

    @Test
    void classifiesOutwardAndBrokenControlSymlinksWithoutFollowingThem()
            throws Exception {
        Path outside = write(
                temporaryDirectory,
                "outside.yml",
                minimalConfiguration("fixture.txt"));

        Path outwardRoot = repository();
        Path outward = outwardRoot.resolve("outward.yml");
        createSymlink(outward, outside);
        assertFailure(
                ESCAPING_CONTROL_SYMLINK,
                () -> ResolvedFixtureSelector.resolveAndLoad(outward));

        Path brokenRoot = repository();
        Path broken = brokenRoot.resolve("broken.yml");
        createSymlink(broken, Path.of("missing-target.yml"));
        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(broken));

        Path waiverRoot = repository();
        Path waiverConfiguration =
                writeConfiguration(
                        waiverRoot,
                        List.of("fixture.txt"),
                        "policy/waiver.yml");
        write(waiverRoot, "fixture.txt", "synthetic");
        Path outsideDirectory =
                Files.createDirectory(temporaryDirectory.resolve("outside-policy"));
        write(outsideDirectory, "waiver.yml", emptyWaiver());
        createSymlink(waiverRoot.resolve("policy"), outsideDirectory);
        assertFailure(
                ESCAPING_CONTROL_SYMLINK,
                () -> ResolvedFixtureSelector.resolveAndLoad(waiverConfiguration));

        Path brokenWaiverRoot = repository();
        Path brokenWaiverConfiguration =
                writeConfiguration(
                        brokenWaiverRoot,
                        List.of("fixture.txt"),
                        "policy/waiver.yml");
        write(brokenWaiverRoot, "fixture.txt", "synthetic");
        createSymlink(brokenWaiverRoot.resolve("policy"), Path.of("missing-policy"));
        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        brokenWaiverConfiguration));
    }

    @Test
    void rejectsDirectControlNominationsBeforeOverlappingDirectoryCollection() throws Exception {
        Path configRoot = repository();
        Path configuration =
                writeConfiguration(configRoot, List.of(".", "fixtureguard.yml"), null);
        write(configRoot, "fixture.txt", "synthetic");
        assertFailure(
                DIRECT_CONTROL_NOMINATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration));

        Path waiverRoot = repository();
        Path waiverConfiguration =
                writeConfiguration(
                        waiverRoot,
                        List.of(".", "policy/waiver.yml"),
                        "policy/waiver.yml");
        write(waiverRoot, "fixture.txt", "synthetic");
        write(waiverRoot, "policy/waiver.yml", emptyWaiver());
        assertFailure(
                DIRECT_CONTROL_NOMINATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(waiverConfiguration));
    }

    @Test
    void rejectsDirectStableHardLinkAliasNomination() throws Exception {
        Path root = repository();
        Path configuration =
                writeConfiguration(root, List.of("control-alias.yml"), null);
        try {
            Files.createLink(root.resolve("control-alias.yml"), configuration);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }

        assertFailure(
                DIRECT_CONTROL_NOMINATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration));

        Path waiverRoot = repository();
        Path waiverConfiguration =
                writeConfiguration(
                        waiverRoot,
                        List.of("waiver-alias.yml"),
                        "policy/waiver.yml");
        write(waiverRoot, "policy/waiver.yml", emptyWaiver());
        try {
            Files.createLink(
                    waiverRoot.resolve("waiver-alias.yml"),
                    waiverRoot.resolve("policy/waiver.yml"));
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }
        assertFailure(
                DIRECT_CONTROL_NOMINATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(waiverConfiguration));
    }

    @Test
    void rejectsDirectRegularReplacementAfterValidation() throws Exception {
        Path root = repository();
        Path configuration =
                writeConfiguration(root, List.of("candidate.txt"), null);
        Path candidate = write(root, "candidate.txt", "synthetic-a");
        Path replacement = write(root, "replacement.tmp", "synthetic-b");
        AtomicBoolean swapped = new AtomicBoolean();
        ResolutionHook hook = mutateOnce(
                ResolutionCheckpoint.SELECTION_AFTER_DIRECT_VALIDATION,
                null,
                () -> {
                    swapEntriesPreservingParentState(
                            candidate,
                            replacement,
                            root.resolve("swap.tmp"));
                    swapped.set(true);
                });

        assertFailure(
                INCOMPLETE_IO,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
        assertTrue(swapped.get());
    }

    @Test
    void rejectsDirectControlAliasReplacementAfterValidation() throws Exception {
        Path configurationRoot = repository();
        Path configuration = writeConfiguration(
                configurationRoot,
                List.of("candidate.yml", "stable.txt"),
                null);
        Path configurationCandidate =
                write(configurationRoot, "candidate.yml", "synthetic-a");
        write(configurationRoot, "stable.txt", "synthetic");
        Path configurationAlias = configurationRoot.resolve("replacement.tmp");
        try {
            Files.createLink(configurationAlias, configuration);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }
        AtomicBoolean configurationSwapped = new AtomicBoolean();
        ResolutionHook configurationHook = mutateOnce(
                ResolutionCheckpoint.SELECTION_AFTER_DIRECT_VALIDATION,
                null,
                () -> {
                    swapEntriesPreservingParentState(
                            configurationCandidate,
                            configurationAlias,
                            configurationRoot.resolve("swap.tmp"));
                    configurationSwapped.set(true);
                });

        assertFailure(
                INCOMPLETE_IO,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        configuration, configurationHook));
        assertTrue(configurationSwapped.get());

        Path waiverRoot = repository();
        Path waiverConfiguration = writeConfiguration(
                waiverRoot,
                List.of("candidate.yml", "stable.txt"),
                "policy/waiver.yml");
        Path waiver = write(waiverRoot, "policy/waiver.yml", emptyWaiver());
        Path waiverCandidate = write(waiverRoot, "candidate.yml", "synthetic-a");
        write(waiverRoot, "stable.txt", "synthetic");
        Path waiverAlias = waiverRoot.resolve("replacement.tmp");
        try {
            Files.createLink(waiverAlias, waiver);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }
        AtomicBoolean waiverSwapped = new AtomicBoolean();
        ResolutionHook waiverHook = mutateOnce(
                ResolutionCheckpoint.SELECTION_AFTER_DIRECT_VALIDATION,
                null,
                () -> {
                    swapEntriesPreservingParentState(
                            waiverCandidate,
                            waiverAlias,
                            waiverRoot.resolve("swap.tmp"));
                    waiverSwapped.set(true);
                });

        assertFailure(
                INCOMPLETE_IO,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        waiverConfiguration, waiverHook));
        assertTrue(waiverSwapped.get());
    }

    @Test
    void rejectsDirectDirectoryAndTraversedComponentReplacementAfterValidation()
            throws Exception {
        Path directoryRoot = repository();
        Path directoryConfiguration =
                writeConfiguration(directoryRoot, List.of("fixtures"), null);
        Path nominatedDirectory =
                Files.createDirectory(directoryRoot.resolve("fixtures"));
        write(nominatedDirectory, "candidate.txt", "synthetic-a");
        Path replacementDirectory =
                Files.createDirectory(directoryRoot.resolve("replacement-fixtures"));
        write(replacementDirectory, "candidate.txt", "synthetic-b");
        AtomicBoolean directorySwapped = new AtomicBoolean();
        ResolutionHook directoryHook = mutateOnce(
                ResolutionCheckpoint.SELECTION_AFTER_DIRECT_VALIDATION,
                null,
                () -> {
                    swapEntriesPreservingParentState(
                            nominatedDirectory,
                            replacementDirectory,
                            directoryRoot.resolve("swap.tmp"));
                    directorySwapped.set(true);
                });

        assertFailure(
                INCOMPLETE_IO,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        directoryConfiguration, directoryHook));
        assertTrue(directorySwapped.get());

        Path componentRoot = repository();
        Path componentConfiguration = writeConfiguration(
                componentRoot,
                List.of("outer/fixtures/candidate.txt"),
                null);
        Path nominatedComponent =
                Files.createDirectory(componentRoot.resolve("outer"));
        write(nominatedComponent, "fixtures/candidate.txt", "synthetic-a");
        Path replacementComponent =
                Files.createDirectory(componentRoot.resolve("replacement-outer"));
        write(replacementComponent, "fixtures/candidate.txt", "synthetic-b");
        AtomicBoolean componentSwapped = new AtomicBoolean();
        ResolutionHook componentHook = mutateOnce(
                ResolutionCheckpoint.SELECTION_AFTER_DIRECT_VALIDATION,
                null,
                () -> {
                    swapEntriesPreservingParentState(
                            nominatedComponent,
                            replacementComponent,
                            componentRoot.resolve("swap.tmp"));
                    componentSwapped.set(true);
                });

        assertFailure(
                INCOMPLETE_IO,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        componentConfiguration, componentHook));
        assertTrue(componentSwapped.get());
    }

    @Test
    void stableDirectControlNominationStillPrecedesCollection() throws Exception {
        Path root = repository();
        Path configuration =
                writeConfiguration(root, List.of("fixtureguard.yml"), null);
        AtomicBoolean collectionPhaseReached = new AtomicBoolean();
        ResolutionHook hook = new ResolutionHook() {
            @Override
            public void reached(ResolutionCheckpoint checkpoint, String safePath) {
                if (checkpoint
                        == ResolutionCheckpoint.SELECTION_AFTER_DIRECT_VALIDATION) {
                    collectionPhaseReached.set(true);
                }
            }
        };

        assertFailure(
                DIRECT_CONTROL_NOMINATION,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
        assertFalse(collectionPhaseReached.get());
    }

    @Test
    void overlappingDirectoryCannotExcludeDirectControlAliasReplacement()
            throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(
                root,
                List.of(".", "candidate.yml"),
                null);
        Path candidate = write(root, "candidate.yml", "synthetic-a");
        write(root, "stable.txt", "synthetic");
        Path controlAlias = root.resolve("replacement.tmp");
        try {
            Files.createLink(controlAlias, configuration);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }
        AtomicBoolean swapped = new AtomicBoolean();
        ResolutionHook hook = mutateOnce(
                ResolutionCheckpoint.SELECTION_BEFORE_COLLECTION,
                null,
                () -> {
                    swapEntriesPreservingParentState(
                            candidate,
                            controlAlias,
                            root.resolve("swap.tmp"));
                    swapped.set(true);
                });

        assertFailure(
                INCOMPLETE_IO,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
        assertTrue(swapped.get());
    }

    @Test
    void rejectsDirectReplacementAfterFixtureLoading() throws Exception {
        Path root = repository();
        Path configuration =
                writeConfiguration(root, List.of("candidate.txt"), null);
        Path candidate = write(root, "candidate.txt", "synthetic-a");
        Path replacement = write(root, "replacement.tmp", "synthetic-b");
        AtomicBoolean swapped = new AtomicBoolean();
        ResolutionHook hook = mutateOnce(
                ResolutionCheckpoint.SELECTION_AFTER_COLLECTION,
                null,
                () -> {
                    swapEntriesPreservingParentState(
                            candidate,
                            replacement,
                            root.resolve("swap.tmp"));
                    swapped.set(true);
                });

        assertFailure(
                INCOMPLETE_IO,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
        assertTrue(swapped.get());
    }

    @Test
    void excludesTransitiveControlPathsAndHardLinksButKeepsUnrelatedFiles()
            throws Exception {
        Path root = repository();
        Path configuration =
                writeConfiguration(root, List.of("."), "policy/waiver.yml");
        write(root, "policy/waiver.yml", emptyWaiver());
        write(root, "fixtures/ordinary.yml", "synthetic ordinary");
        Files.copy(configuration, root.resolve("fixtures/same-content.yml"));
        try {
            Files.createLink(root.resolve("fixtures/config-alias.yml"), configuration);
            Files.createLink(
                    root.resolve("fixtures/waiver-alias.yml"),
                    root.resolve("policy/waiver.yml"));
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }

        ResolvedFixtureSelection result =
                ResolvedFixtureSelector.resolveAndLoad(configuration);

        assertEquals(
                List.of("fixtures/ordinary.yml", "fixtures/same-content.yml"),
                paths(result));
    }

    @Test
    void nominationSymlinkTargetingControlRemainsSymlinkFailure() throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(root, List.of("control-link.yml"), null);
        createSymlink(root.resolve("control-link.yml"), Path.of("fixtureguard.yml"));

        assertFailure(
                UNSUPPORTED_SYMLINK,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration));
    }

    @Test
    void candidateIdentityIndeterminacyFailsCompleteSelection() throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(root, List.of("fixture.txt"), null);
        write(root, "fixture.txt", "synthetic");
        ResolutionHook hook = attributesHook(
                ResolutionCheckpoint.SELECTION_BEFORE_DIRECT_CLASSIFICATION,
                "fixture.txt",
                1,
                attributes -> new ChangedAttributes(
                        attributes,
                        null,
                        attributes.size(),
                        attributes.lastModifiedTime(),
                        attributes.creationTime(),
                        EntryType.UNCHANGED));

        assertFailure(
                INCOMPLETE_IO,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));

        Path transitiveRoot = repository();
        Path transitiveConfiguration =
                writeConfiguration(transitiveRoot, List.of("."), null);
        write(transitiveRoot, "fixture.txt", "synthetic");
        ResolutionHook transitiveHook = attributesHook(
                ResolutionCheckpoint.SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION,
                "fixture.txt",
                1,
                attributes -> new ChangedAttributes(
                        attributes,
                        null,
                        attributes.size(),
                        attributes.lastModifiedTime(),
                        attributes.creationTime(),
                        EntryType.UNCHANGED));
        assertFailure(
                INCOMPLETE_IO,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        transitiveConfiguration, transitiveHook));

        Path runtimeRoot = repository();
        Path runtimeConfiguration =
                writeConfiguration(runtimeRoot, List.of("."), null);
        write(runtimeRoot, "fixture.txt", "synthetic");
        String marker = "controlled-candidate-runtime-marker";
        ResolutionHook runtimeHook = new ResolutionHook() {
            @Override
            public BasicFileAttributes observed(
                    ResolutionCheckpoint checkpoint,
                    String safePath,
                    BasicFileAttributes attributes) {
                if (checkpoint
                                == ResolutionCheckpoint
                                        .SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION
                        && "fixture.txt".equals(safePath)) {
                    throw new IllegalStateException(marker);
                }
                return attributes;
            }
        };
        FixtureSelectionException runtimeFailure = assertFailure(
                INCOMPLETE_IO,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        runtimeConfiguration, runtimeHook));
        assertFalse(runtimeFailure.getMessage().contains(marker));
    }

    @Test
    void observableCandidateRacePrecedesUnsupportedSuffixClassification()
            throws Exception {
        Path root = repository();
        Path configuration =
                writeConfiguration(root, List.of("fixtures/candidate.bin"), null);
        Path candidate = write(root, "fixtures/candidate.bin", "synthetic");
        ResolutionHook hook = mutateOnce(
                ResolutionCheckpoint.SELECTION_BEFORE_DIRECT_CLASSIFICATION,
                "fixtures/candidate.bin",
                () -> {
                    Files.move(
                            candidate,
                            root.resolve("fixtures/candidate-original.tmp"),
                            StandardCopyOption.REPLACE_EXISTING);
                    write(root, "fixtures/candidate.bin", "replacement");
                });

        FixtureSelectionException failure = assertFailure(
                INCOMPLETE_IO,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
        assertFalse(failure.error() == INVALID_NOMINATION);
    }

    @Test
    void resolvedSelectionPreservesFixtureEncodingAndSizeFailures()
            throws Exception {
        Path encodingRoot = repository();
        Path encodingConfiguration =
                writeConfiguration(encodingRoot, List.of("fixture.txt"), null);
        Files.write(encodingRoot.resolve("fixture.txt"), new byte[] {(byte) 0xc3});
        assertFailure(
                INVALID_UTF8,
                () -> ResolvedFixtureSelector.resolveAndLoad(encodingConfiguration));

        Path sizeRoot = repository();
        Path sizeConfiguration =
                writeConfiguration(sizeRoot, List.of("fixture.txt"), null);
        try (SeekableByteChannel channel = Files.newByteChannel(
                sizeRoot.resolve("fixture.txt"),
                Set.of(StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE))) {
            channel.position(8_388_608L);
            channel.write(ByteBuffer.wrap(new byte[] {'x'}));
        }
        assertFailure(
                UNSUPPORTED_OVERSIZED_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(sizeConfiguration));
    }

    @Test
    void zeroAfterExclusionFailsAndOrdinaryOrderingAndDeduplicationRemain()
            throws Exception {
        Path emptyRoot = repository();
        Path onlyConfiguration =
                writeConfiguration(emptyRoot, List.of("."), null);
        assertFailure(
                ZERO_SELECTED_FILES,
                () -> ResolvedFixtureSelector.resolveAndLoad(onlyConfiguration));

        Path orderedRoot = repository();
        Path orderedConfiguration = writeConfiguration(
                orderedRoot,
                List.of("fixtures", "fixtures/b.txt", "fixtures/a.txt", "fixtures"),
                null);
        write(orderedRoot, "fixtures/b.txt", "b");
        write(orderedRoot, "fixtures/a.txt", "a");
        assertEquals(
                List.of("fixtures/a.txt", "fixtures/b.txt"),
                paths(ResolvedFixtureSelector.resolveAndLoad(orderedConfiguration)));
    }

    private Path repository() throws IOException {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        assumeSecureCapabilities(root);
        return root;
    }

    private static Path writeConfiguration(
            Path root, List<String> nominations, String waiverFile)
            throws IOException {
        return writeConfiguration(root, nominations, waiverFile, null);
    }

    private static Path writeConfiguration(
            Path root,
            List<String> nominations,
            String waiverFile,
            List<String> detectors)
            throws IOException {
        StringBuilder yaml = new StringBuilder("schema: fixtureguard.config.v1\npaths:\n");
        for (String nomination : nominations) {
            yaml.append("  - \"").append(nomination).append("\"\n");
        }
        if (detectors != null) {
            yaml.append("detectors:\n");
            for (String detector : detectors) {
                yaml.append("  - \"").append(detector).append("\"\n");
            }
        }
        if (waiverFile != null) {
            yaml.append("waiverFile: \"").append(waiverFile).append("\"\n");
        }
        return write(root, "fixtureguard.yml", yaml.toString());
    }

    private static String minimalConfiguration(String nomination) {
        return """
                schema: fixtureguard.config.v1
                paths: ["%s"]
                """.formatted(nomination);
    }

    private static String validWaiver() {
        return """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "approved synthetic placeholder"
                    expiry: "2030-12-31"
                """.formatted(SAFE_FINGERPRINT);
    }

    private static String emptyWaiver() {
        return """
                schema: fixtureguard.waivers.v1
                waivers: []
                """;
    }

    private static byte[] paddedControl(String validYaml, int byteCount) {
        byte[] prefix = (validYaml + "#").getBytes(UTF_8);
        assertTrue(prefix.length <= byteCount);
        byte[] padded = Arrays.copyOf(prefix, byteCount);
        Arrays.fill(padded, prefix.length, padded.length, (byte) 'x');
        return padded;
    }

    private static Path write(Path root, String relative, String content)
            throws IOException {
        Path file = root.resolve(relative);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, UTF_8);
    }

    private static void truncate(Path file, long size) throws IOException {
        try (SeekableByteChannel channel =
                Files.newByteChannel(file, Set.of(StandardOpenOption.WRITE))) {
            channel.truncate(size);
        }
    }

    private static void swapEntriesPreservingParentState(
        Path current, Path replacement, Path staging)
            throws IOException {
        Path parent = current.getParent();
        assertTrue(parent.equals(replacement.getParent()));
        assertTrue(parent.equals(staging.getParent()));
        BasicFileAttributes before = Files.readAttributes(
                parent,
                BasicFileAttributes.class,
                LinkOption.NOFOLLOW_LINKS);
        FileTime parentModified = before.lastModifiedTime();
        Files.move(current, staging);
        Files.move(replacement, current);
        Files.move(staging, replacement);
        Files.setLastModifiedTime(parent, parentModified);
        BasicFileAttributes after = Files.readAttributes(
                parent,
                BasicFileAttributes.class,
                LinkOption.NOFOLLOW_LINKS);
        assertTrue(before.isDirectory() == after.isDirectory()
                && before.isRegularFile() == after.isRegularFile()
                && before.isSymbolicLink() == after.isSymbolicLink()
                && before.isOther() == after.isOther()
                && before.fileKey() != null
                && before.fileKey().equals(after.fileKey())
                && before.size() == after.size()
                && before.lastModifiedTime().equals(after.lastModifiedTime())
                && before.creationTime().equals(after.creationTime()));
    }

    private void assertControlRace(
            ResolutionCheckpoint checkpoint, FileMutation mutation)
            throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(root, List.of("fixture.txt"), null);
        write(root, "fixture.txt", "synthetic");
        ResolutionHook hook = mutateOnce(
                checkpoint,
                "fixtureguard.yml",
                () -> mutation.apply(configuration));

        assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
    }

    private FixtureSelectionException assertChannelFailure(ChannelFault fault)
            throws Exception {
        Path root = repository();
        Path configuration = writeConfiguration(root, List.of("fixture.txt"), null);
        write(root, "fixture.txt", "synthetic");
        AtomicInteger parserCheckpoints = new AtomicInteger();
        ResolutionHook hook = new ResolutionHook() {
            @Override
            public SeekableByteChannel openControl(
                    SecureDirectoryStream<Path> directory,
                    Path name,
                    Set<? extends OpenOption> options)
                    throws IOException {
                SeekableByteChannel channel =
                        ResolutionHook.super.openControl(directory, name, options);
                return "fixtureguard.yml".equals(name.toString())
                        ? new FaultyChannel(channel, fault)
                        : channel;
            }

            @Override
            public void reached(ResolutionCheckpoint checkpoint, String safePath) {
                if (checkpoint == ResolutionCheckpoint.CONTROL_BEFORE_PARSE
                        && "fixtureguard.yml".equals(safePath)) {
                    parserCheckpoints.incrementAndGet();
                }
            }
        };

        FixtureSelectionException failure = assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));
        assertEquals(0, parserCheckpoints.get());
        return failure;
    }

    private static ResolutionHook mutateOnce(
            ResolutionCheckpoint checkpoint,
            String safePath,
            CheckedMutation mutation) {
        AtomicBoolean invoked = new AtomicBoolean();
        return new ResolutionHook() {
            @Override
            public void reached(ResolutionCheckpoint current, String currentPath)
                    throws IOException {
                if (current == checkpoint
                        && java.util.Objects.equals(safePath, currentPath)
                        && invoked.compareAndSet(false, true)) {
                    mutation.run();
                }
            }
        };
    }

    private static ResolutionHook attributesHook(
            ResolutionCheckpoint checkpoint,
            String safePath,
            int occurrence,
            AttributeMutation mutation) {
        AtomicInteger observations = new AtomicInteger();
        return new ResolutionHook() {
            @Override
            public BasicFileAttributes observed(
                    ResolutionCheckpoint current,
                    String currentPath,
                    BasicFileAttributes attributes) {
                if (current == checkpoint
                        && java.util.Objects.equals(safePath, currentPath)
                        && observations.incrementAndGet() == occurrence) {
                    return mutation.apply(attributes);
                }
                return attributes;
            }
        };
    }

    private static ResolutionHook parserCheckpointCounter(
            String safePath, AtomicInteger parserCheckpoints) {
        return new ResolutionHook() {
            @Override
            public void reached(ResolutionCheckpoint checkpoint, String currentPath) {
                if (checkpoint == ResolutionCheckpoint.CONTROL_BEFORE_PARSE
                        && java.util.Objects.equals(safePath, currentPath)) {
                    parserCheckpoints.incrementAndGet();
                }
            }
        };
    }

    private static List<String> paths(ResolvedFixtureSelection result) {
        return result.fixtures().stream().map(LoadedFixture::relativePath).toList();
    }

    private static FixtureSelectionException assertFailure(
            FixtureSelectionError expected, ThrowingSelection selection) {
        FixtureSelectionException exception =
                assertThrows(FixtureSelectionException.class, selection::run);
        assertEquals(expected, exception.error());
        assertTrue(exception.getCause() == null);
        assertEquals(0, exception.getSuppressed().length);
        return exception;
    }

    private static void assumeSecureCapabilities(Path root) throws IOException {
        BasicFileAttributes attributes = Files.readAttributes(
                root, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        assumeTrue(attributes.fileKey() != null);
        try (DirectoryStream<Path> directory = Files.newDirectoryStream(root)) {
            assumeTrue(directory instanceof SecureDirectoryStream<?>);
        }
    }

    private static void createSymlink(Path link, Path target) {
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            assumeTrue(false);
        }
    }

    private enum EntryType {
        UNCHANGED,
        DIRECTORY,
        OTHER
    }

    private enum AttributeFault {
        IDENTITY {
            @Override
            BasicFileAttributes apply(BasicFileAttributes attributes) {
                return changed(
                        attributes,
                        new Object(),
                        attributes.size(),
                        attributes.lastModifiedTime(),
                        attributes.creationTime(),
                        EntryType.UNCHANGED);
            }
        },
        TYPE {
            @Override
            BasicFileAttributes apply(BasicFileAttributes attributes) {
                return changed(
                        attributes,
                        attributes.fileKey(),
                        attributes.size(),
                        attributes.lastModifiedTime(),
                        attributes.creationTime(),
                        EntryType.DIRECTORY);
            }
        },
        SIZE {
            @Override
            BasicFileAttributes apply(BasicFileAttributes attributes) {
                return changed(
                        attributes,
                        attributes.fileKey(),
                        attributes.size() + 1L,
                        attributes.lastModifiedTime(),
                        attributes.creationTime(),
                        EntryType.UNCHANGED);
            }
        },
        LAST_MODIFIED {
            @Override
            BasicFileAttributes apply(BasicFileAttributes attributes) {
                return changed(
                        attributes,
                        attributes.fileKey(),
                        attributes.size(),
                        FileTime.fromMillis(attributes.lastModifiedTime().toMillis() + 1L),
                        attributes.creationTime(),
                        EntryType.UNCHANGED);
            }
        },
        CREATION {
            @Override
            BasicFileAttributes apply(BasicFileAttributes attributes) {
                return changed(
                        attributes,
                        attributes.fileKey(),
                        attributes.size(),
                        attributes.lastModifiedTime(),
                        FileTime.fromMillis(attributes.creationTime().toMillis() + 1L),
                        EntryType.UNCHANGED);
            }
        },
        NEGATIVE_SIZE {
            @Override
            BasicFileAttributes apply(BasicFileAttributes attributes) {
                return changed(
                        attributes,
                        attributes.fileKey(),
                        -1L,
                        attributes.lastModifiedTime(),
                        attributes.creationTime(),
                        EntryType.UNCHANGED);
            }
        },
        NULL_LAST_MODIFIED {
            @Override
            BasicFileAttributes apply(BasicFileAttributes attributes) {
                return changed(
                        attributes,
                        attributes.fileKey(),
                        attributes.size(),
                        null,
                        attributes.creationTime(),
                        EntryType.UNCHANGED);
            }
        },
        NULL_CREATION {
            @Override
            BasicFileAttributes apply(BasicFileAttributes attributes) {
                return changed(
                        attributes,
                        attributes.fileKey(),
                        attributes.size(),
                        attributes.lastModifiedTime(),
                        null,
                        EntryType.UNCHANGED);
            }
        };

        abstract BasicFileAttributes apply(BasicFileAttributes attributes);

        static BasicFileAttributes changed(
                BasicFileAttributes attributes,
                Object fileKey,
                long size,
                FileTime lastModified,
                FileTime creation,
                EntryType type) {
            return new ChangedAttributes(
                    attributes, fileKey, size, lastModified, creation, type);
        }
    }

    private enum ChannelFault {
        EARLY_EOF,
        EXTRA_BYTE,
        SIZE,
        POSITION,
        POST_READ_SIZE,
        POST_READ_POSITION,
        RUNTIME
    }

    private static final class FaultyChannel implements SeekableByteChannel {
        private final SeekableByteChannel delegate;
        private final ChannelFault fault;
        private boolean readAttempted;
        private boolean extraByteReturned;

        private FaultyChannel(SeekableByteChannel delegate, ChannelFault fault) {
            this.delegate = delegate;
            this.fault = fault;
        }

        @Override
        public int read(ByteBuffer destination) throws IOException {
            readAttempted = true;
            if (fault == ChannelFault.EARLY_EOF) {
                return -1;
            }
            int count = delegate.read(destination);
            if (fault == ChannelFault.EXTRA_BYTE
                    && count == -1
                    && !extraByteReturned
                    && destination.hasRemaining()) {
                destination.put((byte) 'x');
                extraByteReturned = true;
                return 1;
            }
            return count;
        }

        @Override
        public int write(ByteBuffer source) throws IOException {
            return delegate.write(source);
        }

        @Override
        public long position() throws IOException {
            return fault == ChannelFault.POSITION
                            || (fault == ChannelFault.POST_READ_POSITION && readAttempted)
                    ? delegate.position() + 1L
                    : delegate.position();
        }

        @Override
        public SeekableByteChannel position(long newPosition) throws IOException {
            delegate.position(newPosition);
            return this;
        }

        @Override
        public long size() throws IOException {
            if (fault == ChannelFault.RUNTIME) {
                throw new IllegalStateException("controlled-channel-runtime-marker");
            }
            return fault == ChannelFault.SIZE
                            || (fault == ChannelFault.POST_READ_SIZE && readAttempted)
                    ? delegate.size() + 1L
                    : delegate.size();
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
    }

    private static final class ChangedAttributes implements BasicFileAttributes {
        private final BasicFileAttributes delegate;
        private final Object fileKey;
        private final long size;
        private final FileTime lastModified;
        private final FileTime creation;
        private final EntryType type;

        private ChangedAttributes(
                BasicFileAttributes delegate,
                Object fileKey,
                long size,
                FileTime lastModified,
                FileTime creation,
                EntryType type) {
            this.delegate = delegate;
            this.fileKey = fileKey;
            this.size = size;
            this.lastModified = lastModified;
            this.creation = creation;
            this.type = type;
        }

        @Override
        public FileTime lastModifiedTime() {
            return lastModified;
        }

        @Override
        public FileTime lastAccessTime() {
            return delegate.lastAccessTime();
        }

        @Override
        public FileTime creationTime() {
            return creation;
        }

        @Override
        public boolean isRegularFile() {
            return type == EntryType.UNCHANGED && delegate.isRegularFile();
        }

        @Override
        public boolean isDirectory() {
            return type == EntryType.DIRECTORY || delegate.isDirectory();
        }

        @Override
        public boolean isSymbolicLink() {
            return type == EntryType.UNCHANGED && delegate.isSymbolicLink();
        }

        @Override
        public boolean isOther() {
            return type == EntryType.OTHER
                    || (type == EntryType.UNCHANGED && delegate.isOther());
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

    @FunctionalInterface
    private interface ThrowingSelection {
        void run() throws Exception;
    }

    @FunctionalInterface
    private interface CheckedMutation {
        void run() throws IOException;
    }

    @FunctionalInterface
    private interface FileMutation {
        void apply(Path file) throws IOException;
    }

    @FunctionalInterface
    private interface AttributeMutation {
        BasicFileAttributes apply(BasicFileAttributes attributes);
    }
}
