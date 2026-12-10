package dev.fixtureguard.core.selection;

import static dev.fixtureguard.core.selection.FixtureSelectionError.DIRECT_CONTROL_NOMINATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ESCAPING_CONTROL_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_IO;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONFIGURATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_ENCODING;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_YAML;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_WAIVER;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.NONREGULAR_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNREADABLE_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_CONTROL_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.ZERO_SELECTED_FILES;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedChannelException;
import java.nio.channels.NonWritableChannelException;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.AccessMode;
import java.nio.file.AccessDeniedException;
import java.nio.file.CopyOption;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileStore;
import java.nio.file.FileSystem;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ControlResolutionEvidenceMatrixTest {
    private static final String CONFIGURATION_PATH = "fixtureguard.yml";
    private static final String WAIVER_PATH = "policy/waivers.yml";
    private static final String CONFIGURATION_MARKER =
            "synthetic-configuration-evidence-marker-cedar-214";
    private static final String WAIVER_MARKER =
            "synthetic-waiver-evidence-marker-saffron-637";
    private static final String UNKNOWN_FINGERPRINT = "fgfp1:" + "6".repeat(64);

    private static final List<ResolutionCheckpoint> ORDERED_CHECKPOINTS = List.of(
            ResolutionCheckpoint.ROOT_RESOLVED,
            ResolutionCheckpoint.ROOT_OPENED,
            ResolutionCheckpoint.CONTROL_OBSERVED,
            ResolutionCheckpoint.CONTROL_OPENED,
            ResolutionCheckpoint.CONTROL_BEFORE_READ,
            ResolutionCheckpoint.CONTROL_AFTER_READ,
            ResolutionCheckpoint.CONTROL_BEFORE_PARSE,
            ResolutionCheckpoint.CONTROL_AFTER_PARSE,
            ResolutionCheckpoint.SELECTION_BEFORE_DIRECT_CLASSIFICATION,
            ResolutionCheckpoint.SELECTION_AFTER_DIRECT_VALIDATION,
            ResolutionCheckpoint.SELECTION_BEFORE_COLLECTION,
            ResolutionCheckpoint.SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION,
            ResolutionCheckpoint.SELECTION_AFTER_COLLECTION,
            ResolutionCheckpoint.BEFORE_SELECTION,
            ResolutionCheckpoint.AFTER_SELECTION);

    private static final List<CheckpointEvidence> CHECKPOINT_EVIDENCE = List.of(
            checkpoint(
                    ResolutionCheckpoint.ROOT_RESOLVED,
                    "ResolvedFixtureSelector.resolveLocation",
                    ControlResolutionEvidenceMatrixTest.class,
                    "rootReplacementAtRootResolvedFailsClosed"),
            checkpoint(
                    ResolutionCheckpoint.ROOT_OPENED,
                    "ResolvedFixtureSelector.verifyRoot/verifyRootState",
                    ControlResolutionEvidenceMatrixTest.class,
                    "successfulResolutionReachesEveryCheckpoint"),
            checkpoint(
                    ResolutionCheckpoint.CONTROL_OBSERVED,
                    "ControlFileAcquirer.acquireTerminal/readEntryAttributes",
                    ControlResolutionEvidenceMatrixTest.class,
                    "configurationAndWaiverMutationsAtEveryControlPhaseFailClosed"),
            checkpoint(
                    ResolutionCheckpoint.CONTROL_OPENED,
                    "ControlFileAcquirer.acquireTerminal",
                    ControlResolutionEvidenceMatrixTest.class,
                    "configurationAndWaiverMutationsAtEveryControlPhaseFailClosed"),
            checkpoint(
                    ResolutionCheckpoint.CONTROL_BEFORE_READ,
                    "ControlFileAcquirer.acquireTerminal",
                    ControlResolutionEvidenceMatrixTest.class,
                    "configurationAndWaiverMutationsAtEveryControlPhaseFailClosed"),
            checkpoint(
                    ResolutionCheckpoint.CONTROL_AFTER_READ,
                    "ControlFileAcquirer.acquireTerminal",
                    ControlResolutionEvidenceMatrixTest.class,
                    "configurationAndWaiverMutationsAtEveryControlPhaseFailClosed"),
            checkpoint(
                    ResolutionCheckpoint.CONTROL_BEFORE_PARSE,
                    "ControlFileAcquirer.acquireTerminal",
                    ControlResolutionEvidenceMatrixTest.class,
                    "configurationAndWaiverMutationsAtEveryControlPhaseFailClosed"),
            checkpoint(
                    ResolutionCheckpoint.CONTROL_AFTER_PARSE,
                    "ControlFileAcquirer.acquireTerminal",
                    ControlResolutionEvidenceMatrixTest.class,
                    "configurationAndWaiverMutationsAtEveryControlPhaseFailClosed"),
            checkpoint(
                    ResolutionCheckpoint.SELECTION_BEFORE_DIRECT_CLASSIFICATION,
                    "FixtureSelector.classifyDirectNomination",
                    ControlResolutionEvidenceMatrixTest.class,
                    "successfulResolutionReachesEveryCheckpoint"),
            checkpoint(
                    ResolutionCheckpoint.SELECTION_AFTER_DIRECT_VALIDATION,
                    "FixtureSelector.selectSecure",
                    ControlResolutionEvidenceMatrixTest.class,
                    "successfulResolutionReachesEveryCheckpoint"),
            checkpoint(
                    ResolutionCheckpoint.SELECTION_BEFORE_COLLECTION,
                    "FixtureSelector.selectSecure",
                    ControlResolutionEvidenceMatrixTest.class,
                    "directReplacementAtEveryPostValidationBoundaryFailsClosed"),
            checkpoint(
                    ResolutionCheckpoint.SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION,
                    "FixtureSelector.classifyTransitiveCandidate",
                    ControlResolutionEvidenceMatrixTest.class,
                    "transitiveCandidateIndeterminacyFailsBeforeLoading"),
            checkpoint(
                    ResolutionCheckpoint.SELECTION_AFTER_COLLECTION,
                    "FixtureSelector.selectSecure",
                    ControlResolutionEvidenceMatrixTest.class,
                    "successfulResolutionReachesEveryCheckpoint"),
            checkpoint(
                    ResolutionCheckpoint.BEFORE_SELECTION,
                    "ResolvedFixtureSelector.resolveAndLoad",
                    ControlResolutionEvidenceMatrixTest.class,
                    "successfulResolutionReachesEveryCheckpoint"),
            checkpoint(
                    ResolutionCheckpoint.AFTER_SELECTION,
                    "ResolvedFixtureSelector.resolveAndLoad",
                    ControlResolutionEvidenceMatrixTest.class,
                    "successfulResolutionReachesEveryCheckpoint"));

    private static final List<ResolutionCheckpoint> CONTROL_PHASE_CHECKPOINTS = List.of(
            ResolutionCheckpoint.CONTROL_OBSERVED,
            ResolutionCheckpoint.CONTROL_OPENED,
            ResolutionCheckpoint.CONTROL_BEFORE_READ,
            ResolutionCheckpoint.CONTROL_AFTER_READ,
            ResolutionCheckpoint.CONTROL_BEFORE_PARSE,
            ResolutionCheckpoint.CONTROL_AFTER_PARSE);

    private static final List<ThreatClassification> THREAT_CLASSIFICATIONS = List.of(
            classification(
                    ThreatFamily.FULLY_RESTORED_REGULAR_TERMINAL_SUBSTITUTION,
                    evidence(
                            ResolvedFixtureSelectorTest.class,
                            "rejectsObservableRemovalReplacementAndTypeChange",
                            true),
                    evidence(
                            ResolvedFixtureSelectorTest.class,
                            "rejectsDirectRegularReplacementAfterValidation",
                            true),
                    evidence(
                            ControlResolutionEvidenceMatrixTest.class,
                            "directReplacementAtEveryPostValidationBoundaryFailsClosed",
                            false),
                    evidence(
                            ResolvedFixtureSelectorTest.class,
                            "rejectsDirectStableHardLinkAliasNomination",
                            true)),
            classification(
                    ThreatFamily.FULLY_RESTORED_NONREGULAR_TERMINAL_SUBSTITUTION,
                    evidence(
                            ControlResolutionEvidenceMatrixTest.class,
                            "stableNonregularControlCounterpartFailsClosed",
                            false),
                    evidence(
                            ResolvedFixtureSelectorTest.class,
                            "rejectsStableOtherControlBeforeOpenOrParsing",
                            true),
                    evidence(
                            ResolvedFixtureSelectorTest.class,
                            "rejectsNullRelativeWrongSuffixMissingAndDirectoryLocations",
                            true),
                    evidence(
                            ResolvedFixtureSelectorTest.class,
                            "classifiesOutwardAndBrokenControlSymlinksWithoutFollowingThem",
                            true)),
            classification(
                    ThreatFamily.FULLY_RESTORED_SAME_REGULAR_OBJECT_IN_PLACE_MUTATION,
                    evidence(
                            ResolvedFixtureSelectorTest.class,
                            "rejectsEarlyEofGrowthAndChannelSizeOrPositionMismatch",
                            true),
                    evidence(
                            ResolvedFixtureSelectorTest.class,
                            "rejectsObservableIdentityTypeSizeAndChangeStateMismatches",
                            true),
                    evidence(
                            ControlResolutionEvidenceMatrixTest.class,
                            "configurationAndWaiverMutationsAtEveryControlPhaseFailClosed",
                            false)));

    @Test
    void checkpointInventoryOrderAndEvidenceKeysExactlyMatchProduction() throws Exception {
        assertEquals(ORDERED_CHECKPOINTS, List.of(ResolutionCheckpoint.values()));

        EnumMap<ResolutionCheckpoint, CheckpointEvidence> keyedEvidence =
                new EnumMap<>(ResolutionCheckpoint.class);
        List<ResolutionCheckpoint> orderedEvidence = new ArrayList<>();
        for (CheckpointEvidence evidence : CHECKPOINT_EVIDENCE) {
            orderedEvidence.add(evidence.checkpoint());
            assertNull(
                    keyedEvidence.put(evidence.checkpoint(), evidence),
                    () -> "duplicate checkpoint evidence: " + evidence.checkpoint());
            assertFalse(evidence.productionMethod().isBlank());
            assertTestMethod(evidence.test());
        }

        assertEquals(ORDERED_CHECKPOINTS, orderedEvidence);
        assertEquals(EnumSet.allOf(ResolutionCheckpoint.class), keyedEvidence.keySet());
        assertEquals(ORDERED_CHECKPOINTS.size(), keyedEvidence.size());
    }

    @Test
    void successfulResolutionReachesEveryCheckpoint() throws Exception {
        List<SuccessfulResolutionVector> vectors = List.of(
                new SuccessfulResolutionVector("absent-waiver", null, 0),
                new SuccessfulResolutionVector("empty-waiver", emptyWaiver(), 0),
                new SuccessfulResolutionVector(
                        "unknown-fingerprint-waiver", unknownFingerprintWaiver(), 1));

        for (SuccessfulResolutionVector vector : vectors) {
            SyntheticRepository repository = new SyntheticRepository();
            String waiverPath = vector.waiverContent() == null ? null : WAIVER_PATH;
            Path configuration =
                    writeConfiguration(repository, List.of("fixture.txt"), waiverPath);
            write(repository, "fixture.txt", "synthetic fixture");
            if (vector.waiverContent() != null) {
                write(repository, WAIVER_PATH, vector.waiverContent());
            }
            EnumMap<ResolutionCheckpoint, Integer> reached =
                    new EnumMap<>(ResolutionCheckpoint.class);
            ResolutionHook hook = new ResolutionHook() {
                @Override
                public void reached(
                        ResolutionCheckpoint checkpoint, String safePath) {
                    reached.merge(checkpoint, 1, Integer::sum);
                }
            };

            ResolvedFixtureSelection result =
                    ResolvedFixtureSelector.resolveAndLoad(configuration, hook);

            assertEquals(List.of("fixture.txt"), paths(result), vector.label());
            assertEquals(vector.expectedWaivers(), result.waivers().size(), vector.label());
            assertEquals(
                    expectedSuccessfulReachCounts(vector.waiverContent() != null),
                    reached,
                    vector.label());
            assertEquals(
                    EnumSet.allOf(ResolutionCheckpoint.class),
                    reached.keySet(),
                    vector.label());
        }
    }

    @Test
    void rootReplacementAtRootResolvedFailsClosed() throws Exception {
        SyntheticRepository repository = new SyntheticRepository();
        Path configuration =
                writeConfiguration(repository, List.of("fixture.txt"), null);
        write(repository, "fixture.txt", "synthetic fixture");
        AtomicInteger triggers = new AtomicInteger();
        ResolutionHook hook = new ResolutionHook() {
            @Override
            public void reached(ResolutionCheckpoint checkpoint, String safePath) {
                if (checkpoint == ResolutionCheckpoint.ROOT_RESOLVED
                        && triggers.getAndIncrement() == 0) {
                    repository.replaceRoot();
                }
            }
        };

        FixtureSelectionException failure = assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));

        assertEquals(1, triggers.get());
        assertTrue(failure.relativePath().isEmpty());
    }

    @Test
    void rootAndNestedSecureCapabilitiesFailClosedWithoutFallback()
            throws Exception {
        SyntheticRepository nonsecure = new SyntheticRepository();
        Path nonsecureConfiguration =
                writeConfiguration(nonsecure, List.of("fixture.txt"), null);
        write(nonsecure, "fixture.txt", "synthetic fixture");
        ResolutionHook nonsecureHook = new ResolutionHook() {
            @Override
            public DirectoryStream<Path> openRoot(Path root) {
                return nonsecure.openPlainRoot();
            }
        };

        FixtureSelectionException nonsecureFailure = assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        nonsecureConfiguration, nonsecureHook));
        assertTrue(nonsecureFailure.relativePath().isEmpty());
        assertEquals(0, nonsecure.channelOpenCount(CONFIGURATION_PATH));

        SyntheticRepository rejectedSecureCapability = new SyntheticRepository();
        Path rejectedSecureConfiguration = writeConfiguration(
                rejectedSecureCapability, List.of("fixture.txt"), null);
        write(rejectedSecureCapability, "fixture.txt", "synthetic fixture");
        AtomicInteger secureCapabilityChecks = new AtomicInteger();
        ResolutionHook rejectedSecureHook = new ResolutionHook() {
            @Override
            public boolean secureDirectoryAvailable(
                    DirectoryStream<Path> openedRoot,
                    SecureDirectoryStream<Path> secureRoot) {
                secureCapabilityChecks.incrementAndGet();
                return false;
            }
        };

        FixtureSelectionException rejectedSecureFailure = assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        rejectedSecureConfiguration, rejectedSecureHook));
        assertTrue(rejectedSecureFailure.relativePath().isEmpty());
        assertEquals(1, secureCapabilityChecks.get());
        assertEquals(
                0,
                rejectedSecureCapability.channelOpenCount(CONFIGURATION_PATH));

        SyntheticRepository nullIdentity = new SyntheticRepository();
        Path nullIdentityConfiguration =
                writeConfiguration(nullIdentity, List.of("fixture.txt"), null);
        write(nullIdentity, "fixture.txt", "synthetic fixture");
        nullIdentity.removeRootIdentity();

        FixtureSelectionException nullIdentityFailure = assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        nullIdentityConfiguration));
        assertTrue(nullIdentityFailure.relativePath().isEmpty());
        assertEquals(0, nullIdentity.channelOpenCount(CONFIGURATION_PATH));

        SyntheticRepository nestedNoFollow = new SyntheticRepository();
        Path nestedConfiguration = writeConfiguration(
                nestedNoFollow, List.of("fixture.txt"), WAIVER_PATH);
        write(nestedNoFollow, "fixture.txt", "synthetic fixture");
        write(nestedNoFollow, WAIVER_PATH, emptyWaiver());
        AtomicInteger nestedOpenAttempts = new AtomicInteger();
        ResolutionHook nestedHook = new ResolutionHook() {
            @Override
            public SecureDirectoryStream<Path> openDirectory(
                    SecureDirectoryStream<Path> directory,
                    Path name,
                    LinkOption... options) {
                nestedOpenAttempts.incrementAndGet();
                throw new UnsupportedOperationException("synthetic no-follow unavailable");
            }
        };

        FixtureSelectionException nestedFailure = assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(
                        nestedConfiguration, nestedHook));
        assertEquals("policy", nestedFailure.relativePath().orElseThrow());
        assertEquals(1, nestedOpenAttempts.get());
        assertEquals(1, nestedNoFollow.channelOpenCount(CONFIGURATION_PATH));
        assertEquals(0, nestedNoFollow.channelOpenCount(WAIVER_PATH));
    }

    @Test
    void configurationAndWaiverTerminalSymlinksUseExactFailClosedCategories()
            throws Exception {
        List<ControlSymlinkVector> vectors = List.of(
                new ControlSymlinkVector(
                        "inward",
                        SymlinkFault.STABLE,
                        SymlinkTarget.INWARD,
                        UNSUPPORTED_CONTROL_SYMLINK),
                new ControlSymlinkVector(
                        "escaping",
                        SymlinkFault.STABLE,
                        SymlinkTarget.ESCAPING,
                        ESCAPING_CONTROL_SYMLINK),
                new ControlSymlinkVector(
                        "broken",
                        SymlinkFault.STABLE,
                        SymlinkTarget.BROKEN,
                        INCOMPLETE_CONTROL_INPUT),
                new ControlSymlinkVector(
                        "changed-target",
                        SymlinkFault.CHANGED_TARGET,
                        SymlinkTarget.INWARD,
                        INCOMPLETE_CONTROL_INPUT),
                new ControlSymlinkVector(
                        "unavailable-target-observation",
                        SymlinkFault.ACCESS_DENIED,
                        SymlinkTarget.INWARD,
                        UNREADABLE_CONTROL_INPUT));

        for (ControlKind control : ControlKind.values()) {
            for (ControlSymlinkVector vector : vectors) {
                assertTerminalControlSymlink(control, vector);
            }
        }
    }

    @Test
    void configurationAndWaiverMutationsAtEveryControlPhaseFailClosed()
            throws Exception {
        for (ControlKind control : ControlKind.values()) {
            for (ResolutionCheckpoint checkpoint : CONTROL_PHASE_CHECKPOINTS) {
                assertControlPhaseMutation(control, checkpoint);
            }
        }
    }

    @Test
    void configurationAndWaiverReservationsFailAtBothSelectionBoundaries()
            throws Exception {
        for (ControlKind control : ControlKind.values()) {
            for (ResolutionCheckpoint checkpoint : List.of(
                    ResolutionCheckpoint.BEFORE_SELECTION,
                    ResolutionCheckpoint.AFTER_SELECTION)) {
                SyntheticRepository repository = new SyntheticRepository();
                Path configuration = writeConfiguration(
                        repository, List.of("fixture.txt"), WAIVER_PATH);
                write(repository, "fixture.txt", "synthetic fixture");
                write(repository, WAIVER_PATH, emptyWaiver());
                String safePath = control == ControlKind.CONFIGURATION
                        ? CONFIGURATION_PATH
                        : WAIVER_PATH;
                AtomicInteger triggers = new AtomicInteger();
                ResolutionHook hook = new ResolutionHook() {
                    @Override
                    public void reached(
                            ResolutionCheckpoint current, String currentPath) {
                        if (current == checkpoint
                                && triggers.getAndIncrement() == 0) {
                            repository.appendRegular(safePath, " ");
                        }
                    }
                };

                FixtureSelectionException failure = assertFailure(
                        INCOMPLETE_CONTROL_INPUT,
                        () -> ResolvedFixtureSelector.resolveAndLoad(
                                configuration, hook));

                assertEquals(1, triggers.get(), control + " " + checkpoint);
                assertEquals(safePath, failure.relativePath().orElseThrow());
            }
        }
    }

    @Test
    void observableControlRacePrecedesEveryParserFailureFamily()
            throws Exception {
        for (ControlKind control : ControlKind.values()) {
            for (ParserFailureKind failureKind : ParserFailureKind.values()) {
                ParserFailureScenario baseline =
                        parserFailureScenario(control, failureKind);
                FixtureSelectionException parserFailure = assertFailure(
                        failureKind.expected(control),
                        () -> ResolvedFixtureSelector.resolveAndLoad(
                                baseline.configuration()));
                assertTrue(parserFailure.relativePath().isEmpty());

                ParserFailureScenario raced =
                        parserFailureScenario(control, failureKind);
                AtomicInteger triggers = new AtomicInteger();
                ResolutionHook hook = new ResolutionHook() {
                    @Override
                    public void reached(
                            ResolutionCheckpoint checkpoint, String safePath) {
                        if (checkpoint == ResolutionCheckpoint.CONTROL_AFTER_READ
                                && raced.safePath().equals(safePath)
                                && triggers.getAndIncrement() == 0) {
                            raced.repository().touchRegular(raced.safePath());
                        }
                    }
                };

                FixtureSelectionException raceFailure = assertFailure(
                        INCOMPLETE_CONTROL_INPUT,
                        () -> ResolvedFixtureSelector.resolveAndLoad(
                                raced.configuration(), hook));
                assertEquals(1, triggers.get(), control + " " + failureKind);
                assertEquals(
                        raced.safePath(), raceFailure.relativePath().orElseThrow());
            }
        }
    }

    @Test
    void stableNonregularControlCounterpartFailsClosed() throws Exception {
        SyntheticRepository repository = new SyntheticRepository();
        Path configuration = repository.putDirectory(CONFIGURATION_PATH);

        FixtureSelectionException failure = assertFailure(
                NONREGULAR_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration));

        assertEquals(CONFIGURATION_PATH, failure.relativePath().orElseThrow());
    }

    @Test
    void directPathsAndSharedIdentityAliasesOfBothControlsFailBeforeCollection()
            throws Exception {
        for (ControlKind control : ControlKind.values()) {
            for (boolean sharedIdentityAlias : List.of(false, true)) {
                SyntheticRepository repository = new SyntheticRepository();
                String controlPath = control == ControlKind.CONFIGURATION
                        ? CONFIGURATION_PATH
                        : WAIVER_PATH;
                String nomination = sharedIdentityAlias
                        ? control == ControlKind.CONFIGURATION
                                ? "configuration-alias.yml"
                                : "waiver-alias.yml"
                        : controlPath;
                String waiverPath =
                        control == ControlKind.WAIVER ? WAIVER_PATH : null;
                Path configuration = writeConfiguration(
                        repository, List.of(nomination), waiverPath);
                if (control == ControlKind.WAIVER) {
                    write(repository, WAIVER_PATH, emptyWaiver());
                }
                if (sharedIdentityAlias) {
                    repository.putAlias(nomination, controlPath);
                }

                FixtureSelectionException failure = assertFailure(
                        DIRECT_CONTROL_NOMINATION,
                        () -> ResolvedFixtureSelector.resolveAndLoad(configuration));

                assertEquals(nomination, failure.relativePath().orElseThrow());
                assertEquals(
                        sharedIdentityAlias ? 0 : 1,
                        repository.channelOpenCount(nomination));
            }
        }
    }

    @Test
    void directReplacementAtEveryPostValidationBoundaryFailsClosed()
            throws Exception {
        for (ResolutionCheckpoint checkpoint : List.of(
                ResolutionCheckpoint.SELECTION_AFTER_DIRECT_VALIDATION,
                ResolutionCheckpoint.SELECTION_BEFORE_COLLECTION,
                ResolutionCheckpoint.SELECTION_AFTER_COLLECTION)) {
            SyntheticRepository repository = new SyntheticRepository();
            Path configuration =
                    writeConfiguration(repository, List.of("candidate.txt"), null);
            write(repository, "candidate.txt", "synthetic-a");
            AtomicInteger triggers = new AtomicInteger();
            ResolutionHook hook = new ResolutionHook() {
                @Override
                public void reached(
                        ResolutionCheckpoint current, String safePath) {
                    if (current == checkpoint
                            && triggers.getAndIncrement() == 0) {
                        repository.replaceRegularPreservingState(
                                "candidate.txt", "synthetic-b");
                    }
                }
            };

            FixtureSelectionException failure = assertFailure(
                    INCOMPLETE_IO,
                    () -> ResolvedFixtureSelector.resolveAndLoad(
                            configuration, hook));

            assertEquals(1, triggers.get(), checkpoint.name());
            assertEquals("candidate.txt", failure.relativePath().orElseThrow());
            assertFalse(failure.getMessage().contains("synthetic-a"));
            assertFalse(failure.getMessage().contains("synthetic-b"));
            assertEquals(
                    checkpoint == ResolutionCheckpoint.SELECTION_AFTER_COLLECTION
                            ? 1
                            : 0,
                    repository.channelOpenCount("candidate.txt"),
                    checkpoint.name());
        }
    }

    @Test
    void directControlAliasReplacementBeforeCollectionFailsClosed()
            throws Exception {
        for (ControlKind control : ControlKind.values()) {
            SyntheticRepository repository = new SyntheticRepository();
            Path configuration = writeConfiguration(
                    repository, List.of("candidate.txt"), WAIVER_PATH);
            write(repository, "candidate.txt", "synthetic candidate");
            write(repository, WAIVER_PATH, emptyWaiver());
            String controlPath = control == ControlKind.CONFIGURATION
                    ? CONFIGURATION_PATH
                    : WAIVER_PATH;
            AtomicInteger triggers = new AtomicInteger();
            ResolutionHook hook = new ResolutionHook() {
                @Override
                public void reached(
                        ResolutionCheckpoint checkpoint, String safePath) {
                    if (checkpoint
                                    == ResolutionCheckpoint.SELECTION_BEFORE_COLLECTION
                            && triggers.getAndIncrement() == 0) {
                        repository.replaceWithAlias("candidate.txt", controlPath);
                    }
                }
            };

            FixtureSelectionException failure = assertFailure(
                    INCOMPLETE_IO,
                    () -> ResolvedFixtureSelector.resolveAndLoad(
                            configuration, hook));

            assertEquals(1, triggers.get(), control.name());
            assertEquals("candidate.txt", failure.relativePath().orElseThrow());
            assertEquals(0, repository.channelOpenCount("candidate.txt"));
        }
    }

    @Test
    void transitiveCandidateIndeterminacyFailsBeforeLoading() throws Exception {
        SyntheticRepository repository = new SyntheticRepository();
        Path configuration =
                writeConfiguration(repository, List.of("fixtures"), null);
        write(repository, "fixtures/candidate.txt", "synthetic fixture");
        AtomicInteger observations = new AtomicInteger();
        ResolutionHook hook = new ResolutionHook() {
            @Override
            public BasicFileAttributes observed(
                    ResolutionCheckpoint checkpoint,
                    String safePath,
                    BasicFileAttributes attributes) {
                if (checkpoint
                                == ResolutionCheckpoint
                                        .SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION
                        && "fixtures/candidate.txt".equals(safePath)
                        && observations.getAndIncrement() == 0) {
                    return null;
                }
                return attributes;
            }
        };
        AtomicReference<ResolvedFixtureSelection> published =
                new AtomicReference<>();

        FixtureSelectionException failure = assertFailure(
                INCOMPLETE_IO,
                () -> published.set(ResolvedFixtureSelector.resolveAndLoad(
                        configuration, hook)));

        assertEquals(1, observations.get());
        assertEquals("fixtures/candidate.txt", failure.relativePath().orElseThrow());
        assertNull(published.get());
        assertEquals(
                0,
                repository.channelOpenCount("fixtures/candidate.txt"));
    }

    @Test
    void transitiveAliasExclusionSurvivesEveryOverlappingNominationShape()
            throws Exception {
        List<NominationShape> shapes = List.of(
                new NominationShape("directory", List.of("fixtures")),
                new NominationShape("overlapping", List.of(".", "fixtures")),
                new NominationShape(
                        "repeated", List.of("fixtures", "fixtures")),
                new NominationShape(
                        "parent-child",
                        List.of(
                                "fixtures",
                                "fixtures/nested",
                                "fixtures/nested/second.txt")));

        for (NominationShape shape : shapes) {
            SyntheticRepository repository = new SyntheticRepository();
            Path configuration =
                    writeConfiguration(repository, shape.nominations(), WAIVER_PATH);
            write(repository, WAIVER_PATH, emptyWaiver());
            write(repository, "fixtures/first.txt", "synthetic first fixture");
            write(
                    repository,
                    "fixtures/nested/second.txt",
                    "synthetic second fixture");
            repository.putAlias(
                    "fixtures/configuration-alias.yml", CONFIGURATION_PATH);
            repository.putAlias(
                    "fixtures/nested/waiver-alias.yml", WAIVER_PATH);

            ResolvedFixtureSelection result =
                    ResolvedFixtureSelector.resolveAndLoad(configuration);

            assertEquals(
                    List.of(
                            "fixtures/first.txt",
                            "fixtures/nested/second.txt"),
                    paths(result),
                    shape.label());
            assertEquals(
                    0,
                    repository.channelOpenCount(
                            "fixtures/configuration-alias.yml"),
                    shape.label());
            assertEquals(
                    0,
                    repository.channelOpenCount(
                            "fixtures/nested/waiver-alias.yml"),
                    shape.label());
            assertEquals(
                    1,
                    repository.channelOpenCount("fixtures/first.txt"),
                    shape.label());
            assertEquals(
                    1,
                    repository.channelOpenCount(
                            "fixtures/nested/second.txt"),
                    shape.label());
        }
    }

    @Test
    void nominationSymlinkTargetingControlFailsBeforeLoading() throws Exception {
        SyntheticRepository repository = new SyntheticRepository();
        Path configuration = writeConfiguration(
                repository, List.of("control-link.yml"), null);
        repository.putSymlink(
                "control-link.yml",
                CONFIGURATION_PATH,
                SymlinkFault.STABLE);

        FixtureSelectionException failure = assertFailure(
                UNSUPPORTED_SYMLINK,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration));

        assertEquals("control-link.yml", failure.relativePath().orElseThrow());
        assertEquals(0, repository.channelOpenCount("control-link.yml"));
    }

    @Test
    void linkedWaiverMalformedDuplicateAndEncodingFailuresPublishNoSelection()
            throws Exception {
        List<LinkedWaiverFailure> vectors = List.of(
                new LinkedWaiverFailure(
                        "malformed",
                        "schema: [".getBytes(UTF_8),
                        INVALID_CONTROL_YAML),
                new LinkedWaiverFailure(
                        "duplicate",
                        duplicateWaiver().getBytes(UTF_8),
                        INVALID_WAIVER),
                new LinkedWaiverFailure(
                        "encoding", new byte[] {(byte) 0xc3}, INVALID_CONTROL_ENCODING));

        for (LinkedWaiverFailure vector : vectors) {
            SyntheticRepository repository = new SyntheticRepository();
            Path configuration = writeConfiguration(
                    repository, List.of("fixture.txt"), WAIVER_PATH);
            write(repository, "fixture.txt", "synthetic fixture");
            repository.putRegularBytes(WAIVER_PATH, vector.encoded());
            AtomicReference<ResolvedFixtureSelection> published =
                    new AtomicReference<>();

            FixtureSelectionException failure = assertFailure(
                    vector.expected(),
                    () -> published.set(
                            ResolvedFixtureSelector.resolveAndLoad(configuration)));

            assertNull(published.get(), vector.label());
            assertTrue(failure.relativePath().isEmpty(), vector.label());
            assertEquals(1, repository.channelOpenCount(CONFIGURATION_PATH));
            assertEquals(1, repository.channelOpenCount(WAIVER_PATH));
            assertEquals(0, repository.channelOpenCount("fixture.txt"));
        }
    }

    @Test
    void optionalWaiverAcquisitionFailuresPublishNoSelectionOrFixtureBytes()
            throws Exception {
        for (OptionalWaiverFailure vector : OptionalWaiverFailure.values()) {
            SyntheticRepository repository = new SyntheticRepository();
            Path configuration = writeConfiguration(
                    repository, List.of("fixture.txt"), WAIVER_PATH);
            write(repository, "fixture.txt", "synthetic fixture");
            ResolutionHook hook = ResolutionHook.NONE;
            if (vector == OptionalWaiverFailure.MISSING) {
                repository.putDirectory("policy");
            } else if (vector == OptionalWaiverFailure.UNREADABLE) {
                write(repository, WAIVER_PATH, emptyWaiver());
                hook = new ResolutionHook() {
                    @Override
                    public SeekableByteChannel openControl(
                            SecureDirectoryStream<Path> directory,
                            Path name,
                            Set<? extends OpenOption> options)
                            throws IOException {
                        if ("waivers.yml".equals(name.toString())) {
                            throw new AccessDeniedException("synthetic waiver unavailable");
                        }
                        return ResolutionHook.super.openControl(
                                directory, name, options);
                    }
                };
            } else if (vector == OptionalWaiverFailure.NONREGULAR) {
                repository.putDirectory(WAIVER_PATH);
            }
            ResolutionHook selectedHook = hook;
            AtomicReference<ResolvedFixtureSelection> published =
                    new AtomicReference<>();

            FixtureSelectionException failure = assertFailure(
                    vector.expected(),
                    () -> published.set(ResolvedFixtureSelector.resolveAndLoad(
                            configuration, selectedHook)));

            assertNull(published.get(), vector.name());
            assertEquals(WAIVER_PATH, failure.relativePath().orElseThrow());
            assertEquals(1, repository.channelOpenCount(CONFIGURATION_PATH));
            assertEquals(0, repository.channelOpenCount("fixture.txt"));
        }
    }

    @Test
    void controlsOnlyAfterConfigurationAndWaiverExclusionIsZeroSelected()
            throws Exception {
        SyntheticRepository repository = new SyntheticRepository();
        Path configuration = writeConfiguration(repository, List.of("."), WAIVER_PATH);
        write(repository, WAIVER_PATH, emptyWaiver());
        repository.putAlias(
                "fixtures/configuration-alias.yml", CONFIGURATION_PATH);
        repository.putAlias("fixtures/waiver-alias.yml", WAIVER_PATH);

        FixtureSelectionException failure = assertFailure(
                ZERO_SELECTED_FILES,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration));

        assertTrue(failure.relativePath().isEmpty());
        assertEquals(
                0,
                repository.channelOpenCount("fixtures/configuration-alias.yml"));
        assertEquals(0, repository.channelOpenCount("fixtures/waiver-alias.yml"));
    }

    @Test
    void exactThreeFullyRestoredThreatFamiliesRemainOutOfSupport() throws Exception {
        assertEquals(
                List.of(ThreatFamily.values()),
                THREAT_CLASSIFICATIONS.stream()
                        .map(ThreatClassification::family)
                        .toList());
        assertEquals(3, THREAT_CLASSIFICATIONS.size());

        Set<ThreatFamily> uniqueFamilies = new LinkedHashSet<>();
        for (ThreatClassification classification : THREAT_CLASSIFICATIONS) {
            assertTrue(uniqueFamilies.add(classification.family()));
            assertEquals(
                    ThreatDisposition.OUT_OF_SUPPORT_ONLY_WHEN_FULLY_RESTORED_BETWEEN_OBSERVATIONS,
                    classification.disposition());
            assertFalse(classification.supportedCounterparts().isEmpty());
            assertTrue(
                    classification.supportedCounterparts().stream()
                            .anyMatch(evidence -> !evidence.providerConditionedSupplemental()),
                    () -> "mandatory counterpart evidence must be deterministic: "
                            + classification.family());
            for (EvidenceReference evidence : classification.supportedCounterparts()) {
                assertTestMethod(evidence);
            }
        }
        assertEquals(EnumSet.allOf(ThreatFamily.class), uniqueFamilies);
    }

    private void assertControlPhaseMutation(
            ControlKind control, ResolutionCheckpoint checkpoint) throws Exception {
        SyntheticRepository repository = new SyntheticRepository();
        Path configuration =
                writeConfiguration(repository, List.of("fixture.txt"), WAIVER_PATH);
        write(repository, "fixture.txt", "synthetic fixture");
        write(repository, WAIVER_PATH, emptyWaiver());
        String safePath = control == ControlKind.CONFIGURATION
                ? CONFIGURATION_PATH
                : WAIVER_PATH;
        String marker = control == ControlKind.CONFIGURATION
                ? CONFIGURATION_MARKER
                : WAIVER_MARKER;
        AtomicInteger triggers = new AtomicInteger();
        ResolutionHook hook = new ResolutionHook() {
            @Override
            public void reached(ResolutionCheckpoint current, String currentPath) {
                if (current == checkpoint
                        && safePath.equals(currentPath)
                        && triggers.getAndIncrement() == 0) {
                    repository.appendRegular(safePath, " ");
                }
            }
        };

        FixtureSelectionException failure = assertFailure(
                INCOMPLETE_CONTROL_INPUT,
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration, hook));

        assertEquals(
                1,
                triggers.get(),
                () -> control + " did not trigger exactly once at " + checkpoint);
        assertEquals(safePath, failure.relativePath().orElseThrow());
        assertFalse(failure.getMessage().contains(marker));
        assertFalse(failure.toString().contains(marker));
        assertFalse(failure.getMessage().contains(repository.rootPath().toString()));
    }

    private void assertTerminalControlSymlink(
            ControlKind control, ControlSymlinkVector vector) throws Exception {
        SyntheticRepository repository = new SyntheticRepository();
        String safePath = control == ControlKind.CONFIGURATION
                ? CONFIGURATION_PATH
                : WAIVER_PATH;
        Path configuration;
        if (control == ControlKind.CONFIGURATION) {
            configuration = repository.path(CONFIGURATION_PATH);
        } else {
            configuration = writeConfiguration(
                    repository, List.of("fixture.txt"), WAIVER_PATH);
            write(repository, "fixture.txt", "synthetic fixture");
        }

        String target = switch (vector.target()) {
            case INWARD -> {
                String inward = control == ControlKind.CONFIGURATION
                        ? "real-configuration.yml"
                        : "real-waiver.yml";
                write(
                        repository,
                        control == ControlKind.CONFIGURATION
                                ? inward
                                : "policy/" + inward,
                        "synthetic regular target");
                yield inward;
            }
            case ESCAPING -> {
                String escaping = "/fixtureguard-synthetic-outside/"
                        + control.name().toLowerCase()
                        + ".yml";
                repository.makeOutsideAccessible(escaping);
                yield escaping;
            }
            case BROKEN -> control == ControlKind.CONFIGURATION
                    ? "missing-configuration.yml"
                    : "missing-waiver.yml";
        };
        repository.putSymlink(safePath, target, vector.fault());

        FixtureSelectionException failure = assertFailure(
                vector.expected(),
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration));

        assertEquals(safePath, failure.relativePath().orElseThrow(), vector.label());
        assertEquals(
                control == ControlKind.CONFIGURATION ? 0 : 1,
                repository.channelOpenCount(CONFIGURATION_PATH),
                vector.label());
        assertEquals(0, repository.channelOpenCount(safePath), vector.label());
    }

    private static ParserFailureScenario parserFailureScenario(
            ControlKind control, ParserFailureKind failureKind) {
        SyntheticRepository repository = new SyntheticRepository();
        String safePath = control == ControlKind.CONFIGURATION
                ? CONFIGURATION_PATH
                : WAIVER_PATH;
        Path configuration;
        if (control == ControlKind.CONFIGURATION) {
            repository.putRegularBytes(
                    CONFIGURATION_PATH, failureKind.encoded(control));
            configuration = repository.path(CONFIGURATION_PATH);
        } else {
            configuration = writeConfiguration(
                    repository, List.of("fixture.txt"), WAIVER_PATH);
            write(repository, "fixture.txt", "synthetic fixture");
            repository.putRegularBytes(WAIVER_PATH, failureKind.encoded(control));
        }
        return new ParserFailureScenario(repository, configuration, safePath);
    }

    private static Path writeConfiguration(
            SyntheticRepository repository,
            List<String> nominations,
            String waiverFile) {
        StringBuilder yaml = new StringBuilder()
                .append("# ")
                .append(CONFIGURATION_MARKER)
                .append('\n')
                .append("schema: fixtureguard.config.v1\npaths:\n");
        for (String nomination : nominations) {
            yaml.append("  - \"").append(nomination).append("\"\n");
        }
        if (waiverFile != null) {
            yaml.append("waiverFile: \"").append(waiverFile).append("\"\n");
        }
        return write(repository, CONFIGURATION_PATH, yaml.toString());
    }

    private static String emptyWaiver() {
        return """
                # %s
                schema: fixtureguard.waivers.v1
                waivers: []
                """.formatted(WAIVER_MARKER);
    }

    private static String unknownFingerprintWaiver() {
        return """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "synthetic unmatched waiver"
                    expiry: "2030-12-31"
                """.formatted(UNKNOWN_FINGERPRINT);
    }

    private static String duplicateWaiver() {
        return """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%1$s"
                    reason: "synthetic first duplicate"
                    expiry: "2030-12-31"
                  - fingerprint: "%1$s"
                    reason: "synthetic second duplicate"
                    expiry: "2031-12-31"
                """.formatted(UNKNOWN_FINGERPRINT);
    }

    private static Path write(
            SyntheticRepository repository, String relative, String content) {
        return repository.putRegular(relative, content);
    }

    private static List<String> paths(ResolvedFixtureSelection selection) {
        return selection.fixtures().stream()
                .map(LoadedFixture::relativePath)
                .toList();
    }

    private static FixtureSelectionException assertFailure(
            FixtureSelectionError expected, ThrowingSelection selection) {
        FixtureSelectionException failure =
                assertThrows(FixtureSelectionException.class, selection::run);
        assertEquals(expected, failure.error());
        assertNull(failure.getCause());
        assertEquals(0, failure.getSuppressed().length);
        return failure;
    }

    private static EnumMap<ResolutionCheckpoint, Integer> expectedSuccessfulReachCounts(
            boolean waiverPresent) {
        EnumMap<ResolutionCheckpoint, Integer> expected =
                new EnumMap<>(ResolutionCheckpoint.class);
        for (ResolutionCheckpoint checkpoint : ORDERED_CHECKPOINTS) {
            expected.put(checkpoint, 1);
        }
        for (ResolutionCheckpoint checkpoint : List.of(
                ResolutionCheckpoint.CONTROL_OBSERVED,
                ResolutionCheckpoint.CONTROL_OPENED,
                ResolutionCheckpoint.CONTROL_BEFORE_READ,
                ResolutionCheckpoint.CONTROL_AFTER_READ,
                ResolutionCheckpoint.CONTROL_BEFORE_PARSE,
                ResolutionCheckpoint.CONTROL_AFTER_PARSE)) {
            expected.put(checkpoint, waiverPresent ? 2 : 1);
        }
        return expected;
    }

    private static CheckpointEvidence checkpoint(
            ResolutionCheckpoint checkpoint,
            String productionMethod,
            Class<?> owner,
            String testMethod) {
        return new CheckpointEvidence(
                checkpoint,
                productionMethod,
                evidence(owner, testMethod, false));
    }

    private static ThreatClassification classification(
            ThreatFamily family, EvidenceReference... evidence) {
        return new ThreatClassification(
                family,
                ThreatDisposition.OUT_OF_SUPPORT_ONLY_WHEN_FULLY_RESTORED_BETWEEN_OBSERVATIONS,
                List.of(evidence));
    }

    private static EvidenceReference evidence(
            Class<?> owner,
            String testMethod,
            boolean providerConditionedSupplemental) {
        return new EvidenceReference(
                owner, testMethod, providerConditionedSupplemental);
    }

    private static void assertTestMethod(EvidenceReference reference) throws Exception {
        Method method = reference.owner().getDeclaredMethod(reference.testMethod());
        assertNotNull(method.getAnnotation(Test.class));
    }

    /** Provider-independent repository used only to exercise the production resolution path. */
    static final class SyntheticRepository {
        private static final String ROOT = "/fixtureguard-synthetic-repository";

        private final Set<String> accessibleOutside = new LinkedHashSet<>();
        private final Map<String, Integer> channelOpens = new TreeMap<>();
        private final Map<String, SyntheticEntry> entries = new TreeMap<>();
        private final Map<String, SyntheticSymlink> symbolicLinks = new TreeMap<>();
        private final SyntheticFileSystem fileSystem = new SyntheticFileSystem(this);
        private long sequence = 1L;
        private SyntheticEntry root = newDirectoryEntry();

        Path rootPath() {
            return fileSystem.getPath(ROOT);
        }

        Path path(String relative) {
            String key = normalizeRelative(relative);
            return key.isEmpty() ? rootPath() : rootPath().resolve(key);
        }

        Path putRegular(String relative, String content) {
            return putRegularBytes(relative, content.getBytes(UTF_8));
        }

        Path putRegularBytes(String relative, byte[] encoded) {
            String key = normalizeNonempty(relative);
            ensureParentDirectories(key);
            symbolicLinks.remove(key);
            entries.put(key, newRegularEntry(encoded));
            return path(key);
        }

        Path putDirectory(String relative) {
            String key = normalizeNonempty(relative);
            ensureParentDirectories(key);
            symbolicLinks.remove(key);
            entries.put(key, newDirectoryEntry());
            return path(key);
        }

        Path putAlias(String relative, String target) {
            String key = normalizeNonempty(relative);
            String targetKey = normalizeNonempty(target);
            ensureParentDirectories(key);
            SyntheticEntry targetEntry = requireRegular(targetKey);
            symbolicLinks.remove(key);
            entries.put(key, targetEntry);
            return path(key);
        }

        Path putSymlink(String relative, String target, SymlinkFault fault) {
            String key = normalizeNonempty(relative);
            ensureParentDirectories(key);
            Path targetPath = fileSystem.getPath(target);
            Path changedTarget = fileSystem.getPath("changed-synthetic-target.yml");
            symbolicLinks.put(
                    key,
                    new SyntheticSymlink(
                            targetPath, changedTarget, fault, new AtomicInteger()));
            entries.put(key, newSymlinkEntry(targetPath));
            return path(key);
        }

        void makeOutsideAccessible(String absolute) {
            Path outside = fileSystem.getPath(absolute).toAbsolutePath().normalize();
            if (outside.startsWith(rootPath())) {
                throw new IllegalArgumentException("outside path must escape synthetic root");
            }
            accessibleOutside.add(outside.toString());
        }

        void appendRegular(String relative, String suffix) {
            String key = normalizeNonempty(relative);
            SyntheticEntry current = requireRegular(key);
            byte[] addition = suffix.getBytes(UTF_8);
            byte[] combined = new byte[current.bytes().length + addition.length];
            System.arraycopy(current.bytes(), 0, combined, 0, current.bytes().length);
            System.arraycopy(addition, 0, combined, current.bytes().length, addition.length);
            entries.put(
                    key,
                    current.withBytesAndModifiedTime(
                            combined, FileTime.fromMillis(sequence++)));
        }

        void replaceRegularPreservingState(String relative, String content) {
            String key = normalizeNonempty(relative);
            SyntheticEntry current = requireRegular(key);
            byte[] replacement = content.getBytes(UTF_8);
            if (replacement.length != current.bytes().length) {
                throw new IllegalArgumentException("replacement size must remain stable");
            }
            entries.put(
                    key,
                    current.withIdentityAndBytes(
                            new SyntheticIdentity(sequence++), replacement));
        }

        void replaceWithAlias(String relative, String target) {
            String key = normalizeNonempty(relative);
            String targetKey = normalizeNonempty(target);
            symbolicLinks.remove(key);
            entries.put(key, requireRegular(targetKey));
        }

        void touchRegular(String relative) {
            String key = normalizeNonempty(relative);
            SyntheticEntry current = requireRegular(key);
            entries.put(
                    key,
                    current.withBytesAndModifiedTime(
                            current.bytes(), FileTime.fromMillis(sequence++)));
        }

        void replaceRoot() {
            root = root.withIdentity(new SyntheticIdentity(sequence++));
        }

        void removeRootIdentity() {
            root = root.withIdentity(null);
        }

        BasicFileAttributes attributes(Path path) throws IOException {
            return attributes(key(path));
        }

        BasicFileAttributes attributes(String key) throws IOException {
            return requireEntry(key).attributes();
        }

        SeekableByteChannel openChannel(String key) throws IOException {
            channelOpens.merge(key, 1, Integer::sum);
            return new SyntheticChannel(requireRegularEntry(key).bytes());
        }

        int channelOpenCount(String relative) {
            return channelOpens.getOrDefault(normalizeNonempty(relative), 0);
        }

        Path readSymbolicLink(Path link) throws IOException {
            String key = key(link);
            SyntheticSymlink symbolicLink = symbolicLinks.get(key);
            if (symbolicLink == null) {
                throw new NoSuchFileException(key);
            }
            if (symbolicLink.fault() == SymlinkFault.ACCESS_DENIED) {
                throw new AccessDeniedException(key);
            }
            int observation = symbolicLink.observations().incrementAndGet();
            return symbolicLink.fault() == SymlinkFault.CHANGED_TARGET
                            && observation > 1
                    ? symbolicLink.changedTarget()
                    : symbolicLink.target();
        }

        SecureDirectoryStream<Path> openDirectory(
                String key, DirectoryStream.Filter<? super Path> filter)
                throws IOException {
            SyntheticEntry entry = requireEntry(key);
            if (entry.type() != SyntheticEntryType.DIRECTORY) {
                throw new NoSuchFileException(key);
            }
            return new SyntheticSecureDirectoryStream(this, key, filter);
        }

        DirectoryStream<Path> openPlainRoot() {
            return new DirectoryStream<>() {
                private boolean open = true;

                @Override
                public Iterator<Path> iterator() {
                    if (!open) {
                        throw new IllegalStateException("synthetic directory is closed");
                    }
                    return children("").iterator();
                }

                @Override
                public void close() {
                    open = false;
                }
            };
        }

        String resolve(String directory, Path relative) {
            SyntheticPath path = SyntheticPath.require(relative, fileSystem);
            if (path.isAbsolute()) {
                throw new ProviderMismatchException();
            }
            String suffix = normalizeRelative(path.toString());
            return directory.isEmpty() || suffix.isEmpty()
                    ? directory + suffix
                    : directory + '/' + suffix;
        }

        List<Path> children(String directory) {
            String prefix = directory.isEmpty() ? "" : directory + '/';
            Set<String> names = new TreeSet<>();
            for (String key : entries.keySet()) {
                if (!key.startsWith(prefix)) {
                    continue;
                }
                String remainder = key.substring(prefix.length());
                int separator = remainder.indexOf('/');
                names.add(separator < 0 ? remainder : remainder.substring(0, separator));
            }
            List<Path> result = new ArrayList<>(names.size());
            for (String name : names) {
                String key = directory.isEmpty() ? name : directory + '/' + name;
                result.add(path(key));
            }
            return List.copyOf(result);
        }

        void checkAccess(Path path) throws IOException {
            try {
                requireEntry(key(path));
            } catch (NoSuchFileException exception) {
                SyntheticPath synthetic = SyntheticPath.require(path, fileSystem);
                String absolute =
                        synthetic.delegate().toAbsolutePath().normalize().toString();
                if (!accessibleOutside.contains(absolute)) {
                    throw exception;
                }
            }
        }

        String key(Path path) throws IOException {
            SyntheticPath synthetic = SyntheticPath.require(path, fileSystem);
            Path absolute = synthetic.delegate().toAbsolutePath().normalize();
            Path lexicalRoot = SyntheticPath.require(rootPath(), fileSystem).delegate();
            if (!absolute.startsWith(lexicalRoot)) {
                throw new NoSuchFileException(path.toString());
            }
            return normalizeRelative(lexicalRoot.relativize(absolute).toString());
        }

        private SyntheticEntry requireEntry(String key) throws IOException {
            if (key.isEmpty()) {
                return root;
            }
            SyntheticEntry entry = entries.get(key);
            if (entry == null) {
                throw new NoSuchFileException(key);
            }
            return entry;
        }

        private SyntheticEntry requireRegularEntry(String key) throws IOException {
            SyntheticEntry entry = requireEntry(key);
            if (entry.type() != SyntheticEntryType.REGULAR) {
                throw new NoSuchFileException(key);
            }
            return entry;
        }

        private SyntheticEntry requireRegular(String key) {
            SyntheticEntry entry = entries.get(key);
            if (entry == null || entry.type() != SyntheticEntryType.REGULAR) {
                throw new IllegalArgumentException("not a synthetic regular entry");
            }
            return entry;
        }

        private void ensureParentDirectories(String key) {
            int separator = key.indexOf('/');
            while (separator >= 0) {
                String parent = key.substring(0, separator);
                SyntheticEntry existing = entries.get(parent);
                if (existing == null) {
                    entries.put(parent, newDirectoryEntry());
                } else if (existing.type() != SyntheticEntryType.DIRECTORY) {
                    throw new IllegalArgumentException("synthetic parent is not a directory");
                }
                separator = key.indexOf('/', separator + 1);
            }
        }

        private SyntheticEntry newRegularEntry(byte[] bytes) {
            FileTime time = FileTime.fromMillis(sequence++);
            return new SyntheticEntry(
                    SyntheticEntryType.REGULAR,
                    bytes,
                    new SyntheticIdentity(sequence++),
                    time,
                    time);
        }

        private SyntheticEntry newDirectoryEntry() {
            FileTime time = FileTime.fromMillis(sequence++);
            return new SyntheticEntry(
                    SyntheticEntryType.DIRECTORY,
                    new byte[0],
                    new SyntheticIdentity(sequence++),
                    time,
                    time);
        }

        private SyntheticEntry newSymlinkEntry(Path target) {
            FileTime time = FileTime.fromMillis(sequence++);
            return new SyntheticEntry(
                    SyntheticEntryType.SYMLINK,
                    target.toString().getBytes(UTF_8),
                    new SyntheticIdentity(sequence++),
                    time,
                    time);
        }

        private static String normalizeNonempty(String relative) {
            String normalized = normalizeRelative(relative);
            if (normalized.isEmpty()) {
                throw new IllegalArgumentException("synthetic entry must be named");
            }
            return normalized;
        }

        private static String normalizeRelative(String relative) {
            Objects.requireNonNull(relative, "relative");
            if (relative.startsWith("/") || relative.contains("\\")) {
                throw new IllegalArgumentException("synthetic paths use relative slash form");
            }
            if (relative.isEmpty() || ".".equals(relative)) {
                return "";
            }
            String[] components = relative.split("/", -1);
            for (String component : components) {
                if (component.isEmpty() || ".".equals(component) || "..".equals(component)) {
                    throw new IllegalArgumentException("synthetic path is not normalized");
                }
            }
            return String.join("/", components);
        }
    }

    private enum SyntheticEntryType {
        REGULAR,
        DIRECTORY,
        SYMLINK
    }

    private record SyntheticSymlink(
            Path target,
            Path changedTarget,
            SymlinkFault fault,
            AtomicInteger observations) {}

    private record SyntheticIdentity(long value) {}

    private record SyntheticEntry(
            SyntheticEntryType type,
            byte[] encoded,
            SyntheticIdentity identity,
            FileTime lastModifiedTime,
            FileTime creationTime) {
        private SyntheticEntry {
            encoded = encoded.clone();
        }

        byte[] bytes() {
            return encoded.clone();
        }

        SyntheticEntry withBytesAndModifiedTime(
                byte[] replacement, FileTime replacementModifiedTime) {
            return new SyntheticEntry(
                    type,
                    replacement,
                    identity,
                    replacementModifiedTime,
                    creationTime);
        }

        SyntheticEntry withIdentityAndBytes(
                SyntheticIdentity replacementIdentity, byte[] replacement) {
            return new SyntheticEntry(
                    type,
                    replacement,
                    replacementIdentity,
                    lastModifiedTime,
                    creationTime);
        }

        SyntheticEntry withIdentity(SyntheticIdentity replacementIdentity) {
            return new SyntheticEntry(
                    type,
                    encoded,
                    replacementIdentity,
                    lastModifiedTime,
                    creationTime);
        }

        BasicFileAttributes attributes() {
            return new SyntheticAttributes(
                    type,
                    encoded.length,
                    identity,
                    lastModifiedTime,
                    creationTime);
        }
    }

    private record SyntheticAttributes(
            SyntheticEntryType type,
            long size,
            Object fileKey,
            FileTime lastModifiedTime,
            FileTime creationTime)
            implements BasicFileAttributes {
        @Override
        public FileTime lastAccessTime() {
            return lastModifiedTime;
        }

        @Override
        public boolean isRegularFile() {
            return type == SyntheticEntryType.REGULAR;
        }

        @Override
        public boolean isDirectory() {
            return type == SyntheticEntryType.DIRECTORY;
        }

        @Override
        public boolean isSymbolicLink() {
            return type == SyntheticEntryType.SYMLINK;
        }

        @Override
        public boolean isOther() {
            return false;
        }
    }

    private static final class SyntheticFileSystem extends FileSystem {
        private final FileSystem lexical = Path.of("").getFileSystem();
        private final SyntheticFileSystemProvider provider;
        private boolean open = true;

        private SyntheticFileSystem(SyntheticRepository repository) {
            provider = new SyntheticFileSystemProvider(this, repository);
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
            return true;
        }

        @Override
        public String getSeparator() {
            return "/";
        }

        @Override
        public Iterable<Path> getRootDirectories() {
            return List.of(getPath("/"));
        }

        @Override
        public Iterable<FileStore> getFileStores() {
            return List.of();
        }

        @Override
        public Set<String> supportedFileAttributeViews() {
            return Set.of("basic");
        }

        @Override
        public Path getPath(String first, String... more) {
            return wrap(lexical.getPath(first, more));
        }

        @Override
        public PathMatcher getPathMatcher(String syntaxAndPattern) {
            PathMatcher matcher = lexical.getPathMatcher(syntaxAndPattern);
            return path -> matcher.matches(SyntheticPath.require(path, this).delegate());
        }

        @Override
        public UserPrincipalLookupService getUserPrincipalLookupService() {
            throw new UnsupportedOperationException();
        }

        @Override
        public WatchService newWatchService() {
            throw new UnsupportedOperationException();
        }

        private Path wrap(Path delegate) {
            return delegate == null ? null : new SyntheticPath(this, delegate);
        }
    }

    private static final class SyntheticFileSystemProvider extends FileSystemProvider {
        private final SyntheticFileSystem fileSystem;
        private final SyntheticRepository repository;

        private SyntheticFileSystemProvider(
                SyntheticFileSystem fileSystem, SyntheticRepository repository) {
            this.fileSystem = fileSystem;
            this.repository = repository;
        }

        @Override
        public String getScheme() {
            return "fixtureguard-synthetic";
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
            return repository.openChannel(repository.key(path));
        }

        @Override
        public DirectoryStream<Path> newDirectoryStream(
                Path directory, DirectoryStream.Filter<? super Path> filter)
                throws IOException {
            return repository.openDirectory(repository.key(directory), filter);
        }

        @Override
        public void createDirectory(Path directory, FileAttribute<?>... attributes) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void delete(Path path) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void copy(Path source, Path target, CopyOption... options) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void move(Path source, Path target, CopyOption... options) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isSameFile(Path first, Path second) throws IOException {
            return repository.key(first).equals(repository.key(second));
        }

        @Override
        public boolean isHidden(Path path) throws IOException {
            repository.checkAccess(path);
            return false;
        }

        @Override
        public FileStore getFileStore(Path path) throws IOException {
            repository.checkAccess(path);
            throw new UnsupportedOperationException();
        }

        @Override
        public void checkAccess(Path path, AccessMode... modes) throws IOException {
            repository.checkAccess(path);
        }

        @Override
        public <V extends FileAttributeView> V getFileAttributeView(
                Path path, Class<V> type, LinkOption... options) {
            if (type != BasicFileAttributeView.class) {
                return null;
            }
            try {
                return type.cast(
                        new SyntheticAttributeView(repository, repository.key(path)));
            } catch (IOException exception) {
                return null;
            }
        }

        @Override
        public <A extends BasicFileAttributes> A readAttributes(
                Path path, Class<A> type, LinkOption... options) throws IOException {
            if (type != BasicFileAttributes.class) {
                throw new UnsupportedOperationException();
            }
            return type.cast(repository.attributes(path));
        }

        @Override
        public Map<String, Object> readAttributes(
                Path path, String attributes, LinkOption... options) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void setAttribute(
                Path path,
                String attribute,
                Object value,
                LinkOption... options) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Path readSymbolicLink(Path link) throws IOException {
            return repository.readSymbolicLink(link);
        }
    }

    private static final class SyntheticPath implements Path {
        private final SyntheticFileSystem fileSystem;
        private final Path delegate;

        private SyntheticPath(SyntheticFileSystem fileSystem, Path delegate) {
            this.fileSystem = fileSystem;
            this.delegate = delegate;
        }

        private static SyntheticPath require(
                Path path, SyntheticFileSystem expectedFileSystem) {
            if (!(path instanceof SyntheticPath synthetic)
                    || synthetic.fileSystem != expectedFileSystem) {
                throw new ProviderMismatchException();
            }
            return synthetic;
        }

        private Path delegate() {
            return delegate;
        }

        private Path compatible(Path path) {
            return require(path, fileSystem).delegate;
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
            return URI.create(fileSystem.provider().getScheme() + ':' + delegate.toString());
        }

        @Override
        public Path toAbsolutePath() {
            return wrap(delegate.toAbsolutePath());
        }

        @Override
        public Path toRealPath(LinkOption... options) throws IOException {
            fileSystem.provider.checkAccess(this);
            return toAbsolutePath().normalize();
        }

        @Override
        public java.io.File toFile() {
            throw new UnsupportedOperationException();
        }

        @Override
        public WatchKey register(
                WatchService watcher,
                WatchEvent.Kind<?>[] events,
                WatchEvent.Modifier... modifiers) {
            throw new UnsupportedOperationException();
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
            return other instanceof SyntheticPath synthetic
                    && synthetic.fileSystem == fileSystem
                    && delegate.equals(synthetic.delegate);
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

    private static final class SyntheticSecureDirectoryStream
            implements SecureDirectoryStream<Path> {
        private final SyntheticRepository repository;
        private final String directory;
        private final DirectoryStream.Filter<? super Path> filter;
        private boolean open = true;

        private SyntheticSecureDirectoryStream(
                SyntheticRepository repository,
                String directory,
                DirectoryStream.Filter<? super Path> filter) {
            this.repository = repository;
            this.directory = directory;
            this.filter = filter;
        }

        @Override
        public Iterator<Path> iterator() {
            if (!open) {
                throw new IllegalStateException("synthetic directory is closed");
            }
            List<Path> accepted = new ArrayList<>();
            for (Path child : repository.children(directory)) {
                try {
                    if (filter == null || filter.accept(child)) {
                        accepted.add(child);
                    }
                } catch (IOException exception) {
                    throw new DirectoryIteratorException(exception);
                }
            }
            return Collections.unmodifiableList(accepted).iterator();
        }

        @Override
        public void close() {
            open = false;
        }

        @Override
        public SeekableByteChannel newByteChannel(
                Path path,
                Set<? extends OpenOption> options,
                FileAttribute<?>... attributes)
                throws IOException {
            requireOpen();
            return repository.openChannel(repository.resolve(directory, path));
        }

        @Override
        public SecureDirectoryStream<Path> newDirectoryStream(
                Path path, LinkOption... options) throws IOException {
            requireOpen();
            return repository.openDirectory(
                    repository.resolve(directory, path), null);
        }

        @Override
        public void deleteFile(Path path) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void deleteDirectory(Path path) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void move(
                Path source,
                SecureDirectoryStream<Path> targetDirectory,
                Path target) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <V extends FileAttributeView> V getFileAttributeView(Class<V> type) {
            if (type != BasicFileAttributeView.class || !open) {
                return null;
            }
            return type.cast(new SyntheticAttributeView(repository, directory));
        }

        @Override
        public <V extends FileAttributeView> V getFileAttributeView(
                Path path, Class<V> type, LinkOption... options) {
            if (type != BasicFileAttributeView.class || !open) {
                return null;
            }
            return type.cast(new SyntheticAttributeView(
                    repository, repository.resolve(directory, path)));
        }

        private void requireOpen() throws ClosedChannelException {
            if (!open) {
                throw new ClosedChannelException();
            }
        }
    }

    private static final class SyntheticAttributeView
            implements BasicFileAttributeView {
        private final SyntheticRepository repository;
        private final String key;

        private SyntheticAttributeView(SyntheticRepository repository, String key) {
            this.repository = repository;
            this.key = key;
        }

        @Override
        public String name() {
            return "basic";
        }

        @Override
        public BasicFileAttributes readAttributes() throws IOException {
            return repository.attributes(key);
        }

        @Override
        public void setTimes(
                FileTime lastModifiedTime,
                FileTime lastAccessTime,
                FileTime createTime) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class SyntheticChannel implements SeekableByteChannel {
        private final byte[] bytes;
        private boolean open = true;
        private int position;

        private SyntheticChannel(byte[] bytes) {
            this.bytes = bytes.clone();
        }

        @Override
        public int read(ByteBuffer target) throws IOException {
            requireOpen();
            if (position >= bytes.length) {
                return -1;
            }
            int count = Math.min(target.remaining(), bytes.length - position);
            target.put(bytes, position, count);
            position += count;
            return count;
        }

        @Override
        public int write(ByteBuffer source) throws IOException {
            requireOpen();
            throw new NonWritableChannelException();
        }

        @Override
        public long position() throws IOException {
            requireOpen();
            return position;
        }

        @Override
        public SeekableByteChannel position(long newPosition) throws IOException {
            requireOpen();
            if (newPosition < 0L || newPosition > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("invalid synthetic channel position");
            }
            position = (int) newPosition;
            return this;
        }

        @Override
        public long size() throws IOException {
            requireOpen();
            return bytes.length;
        }

        @Override
        public SeekableByteChannel truncate(long size) throws IOException {
            requireOpen();
            throw new NonWritableChannelException();
        }

        @Override
        public boolean isOpen() {
            return open;
        }

        @Override
        public void close() {
            open = false;
        }

        private void requireOpen() throws ClosedChannelException {
            if (!open) {
                throw new ClosedChannelException();
            }
        }
    }

    private enum SymlinkFault {
        STABLE,
        CHANGED_TARGET,
        ACCESS_DENIED
    }

    private enum SymlinkTarget {
        INWARD,
        ESCAPING,
        BROKEN
    }

    private enum ParserFailureKind {
        MALFORMED,
        ENCODING,
        DOMAIN;

        byte[] encoded(ControlKind control) {
            return switch (this) {
                case MALFORMED -> "schema: [".getBytes(UTF_8);
                case ENCODING -> new byte[] {(byte) 0xc3};
                case DOMAIN -> control == ControlKind.CONFIGURATION
                        ? """
                          schema: fixtureguard.config.v1
                          paths: ["fixture.txt"]
                          detectors: ["unsupported"]
                          """.getBytes(UTF_8)
                        : """
                          schema: fixtureguard.waivers.v1
                          waivers:
                            - fingerprint: "%s"
                              reason: "   "
                              expiry: "2030-12-31"
                          """.formatted(UNKNOWN_FINGERPRINT).getBytes(UTF_8);
            };
        }

        FixtureSelectionError expected(ControlKind control) {
            return switch (this) {
                case MALFORMED -> INVALID_CONTROL_YAML;
                case ENCODING -> INVALID_CONTROL_ENCODING;
                case DOMAIN -> control == ControlKind.CONFIGURATION
                        ? INVALID_CONFIGURATION
                        : INVALID_WAIVER;
            };
        }
    }

    private enum OptionalWaiverFailure {
        MISSING(MISSING_CONTROL_INPUT),
        UNREADABLE(UNREADABLE_CONTROL_INPUT),
        NONREGULAR(NONREGULAR_CONTROL_INPUT);

        private final FixtureSelectionError expected;

        OptionalWaiverFailure(FixtureSelectionError expected) {
            this.expected = expected;
        }

        FixtureSelectionError expected() {
            return expected;
        }
    }

    private enum ControlKind {
        CONFIGURATION,
        WAIVER
    }

    private record SuccessfulResolutionVector(
            String label, String waiverContent, int expectedWaivers) {}

    private record ControlSymlinkVector(
            String label,
            SymlinkFault fault,
            SymlinkTarget target,
            FixtureSelectionError expected) {}

    private record ParserFailureScenario(
            SyntheticRepository repository,
            Path configuration,
            String safePath) {}

    private record NominationShape(String label, List<String> nominations) {
        private NominationShape {
            nominations = List.copyOf(nominations);
        }
    }

    private record LinkedWaiverFailure(
            String label, byte[] encoded, FixtureSelectionError expected) {
        private LinkedWaiverFailure {
            encoded = encoded.clone();
        }
    }

    /**
     * These are exclusions, not successful or fail-closed test cases. Each requires complete
     * restoration before the next Java-visible observation.
     */
    private enum ThreatFamily {
        FULLY_RESTORED_REGULAR_TERMINAL_SUBSTITUTION,
        FULLY_RESTORED_NONREGULAR_TERMINAL_SUBSTITUTION,
        FULLY_RESTORED_SAME_REGULAR_OBJECT_IN_PLACE_MUTATION
    }

    private enum ThreatDisposition {
        OUT_OF_SUPPORT_ONLY_WHEN_FULLY_RESTORED_BETWEEN_OBSERVATIONS
    }

    private record CheckpointEvidence(
            ResolutionCheckpoint checkpoint,
            String productionMethod,
            EvidenceReference test) {}

    private record ThreatClassification(
            ThreatFamily family,
            ThreatDisposition disposition,
            List<EvidenceReference> supportedCounterparts) {
        private ThreatClassification {
            supportedCounterparts = List.copyOf(supportedCounterparts);
        }
    }

    private record EvidenceReference(
            Class<?> owner,
            String testMethod,
            boolean providerConditionedSupplemental) {}

    @FunctionalInterface
    private interface ThrowingSelection {
        void run() throws Exception;
    }
}
