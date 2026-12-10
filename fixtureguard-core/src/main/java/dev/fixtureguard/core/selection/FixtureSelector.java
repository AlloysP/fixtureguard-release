package dev.fixtureguard.core.selection;

import static dev.fixtureguard.core.selection.FixtureSelectionError.DIRECT_CONTROL_NOMINATION;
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

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.CoderResult;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Selects and strictly loads explicitly nominated repository fixtures. */
public final class FixtureSelector {
    private static final long MAX_SUPPORTED_FILE_SIZE_BYTES = 8_388_608L;

    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of(
            ".json",
            ".yaml",
            ".yml",
            ".xml",
            ".properties",
            ".csv",
            ".txt",
            ".http",
            ".sql");

    private FixtureSelector() {}

    /**
     * Selects supported files from the explicit nominations and returns them only after every
     * selected file has been decoded successfully.
     */
    public static List<LoadedFixture> selectAndLoad(Path repositoryRoot, List<Path> nominations)
            throws FixtureSelectionException {
        RootValidation root = validateRoot(repositoryRoot);
        TreeMap<String, Path> normalizedNominations =
                normalizeNominations(root.path(), nominations);

        try (DirectoryStream<Path> openedRoot = Files.newDirectoryStream(root.path())) {
            SecureDirectoryStream<Path> secureRoot = asSecureDirectory(openedRoot);
            if (secureRoot != null) {
                return selectSecure(
                        root,
                        secureRoot,
                        normalizedNominations,
                        SelectionContext.ordinary());
            }
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_INPUT, null);
        } catch (UnsupportedOperationException exception) {
            throw failure(INCOMPLETE_IO, null);
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, null);
        }

        return selectFallback(root, normalizedNominations);
    }

    static List<LoadedFixture> selectAndLoadSecure(
            Path repositoryRoot,
            List<Path> nominations,
            SecureDirectoryStream<Path> secureRoot,
            ControlReservations reservations,
            ResolutionHook hook)
            throws FixtureSelectionException {
        try {
            if (secureRoot == null || reservations == null || hook == null) {
                throw failure(INCOMPLETE_IO, null);
            }
            RootValidation root = validateRoot(repositoryRoot);
            TreeMap<String, Path> normalizedNominations =
                    normalizeNominations(root.path(), nominations);
            return selectSecure(
                    root,
                    secureRoot,
                    normalizedNominations,
                    SelectionContext.reserved(reservations, hook));
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw failure(INCOMPLETE_IO, null);
        }
    }

    private static List<LoadedFixture> selectSecure(
            RootValidation root,
            SecureDirectoryStream<Path> rootDirectory,
            TreeMap<String, Path> normalizedNominations,
            SelectionContext context)
            throws FixtureSelectionException {
        verifyRootIdentity(root, rootDirectory, context);

        TreeMap<String, ValidatedNomination> validatedNominations = new TreeMap<>();
        TreeMap<String, ValidatedEntry> validatedDirectStates = new TreeMap<>();
        for (Map.Entry<String, Path> nomination : normalizedNominations.entrySet()) {
            ValidatedNomination validated = validateNomination(
                    root.path(),
                    rootDirectory,
                    nomination.getValue(),
                    nomination.getKey(),
                    context);
            validatedNominations.put(nomination.getKey(), validated);
            registerValidatedStates(
                    validated, validatedDirectStates, context);
        }

        invokeHook(
                context,
                ResolutionCheckpoint.SELECTION_AFTER_DIRECT_VALIDATION,
                null);
        for (ValidatedNomination validated : validatedNominations.values()) {
            revalidateNomination(rootDirectory, validated, context);
        }
        invokeHook(
                context,
                ResolutionCheckpoint.SELECTION_BEFORE_COLLECTION,
                null);

        TreeMap<String, LoadedFixture> loaded = new TreeMap<>();
        for (Map.Entry<String, Path> nomination : normalizedNominations.entrySet()) {
            collectNomination(
                    root.path(),
                    rootDirectory,
                    nomination.getValue(),
                    loaded,
                    validatedDirectStates,
                    context);
        }
        invokeHook(
                context,
                ResolutionCheckpoint.SELECTION_AFTER_COLLECTION,
                null);
        for (ValidatedNomination validated : validatedNominations.values()) {
            revalidateNomination(rootDirectory, validated, context);
        }
        verifyRootIdentity(root, rootDirectory, context);
        if (loaded.isEmpty()) {
            throw failure(ZERO_SELECTED_FILES, null);
        }
        return List.copyOf(loaded.values());
    }

    private static RootValidation validateRoot(Path repositoryRoot)
            throws FixtureSelectionException {
        if (repositoryRoot == null) {
            throw failure(INVALID_REPOSITORY_ROOT, null);
        }

        Path absolute;
        BasicFileAttributes initial;
        try {
            absolute = repositoryRoot.toAbsolutePath().normalize();
            initial = Files.readAttributes(
                    absolute, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (initial.isSymbolicLink() || !initial.isDirectory() || !Files.isReadable(absolute)) {
                throw failure(INVALID_REPOSITORY_ROOT, null);
            }
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (IOException | SecurityException exception) {
            throw failure(INVALID_REPOSITORY_ROOT, null);
        }

        try {
            Path real = absolute.toRealPath();
            BasicFileAttributes realAttributes = Files.readAttributes(
                    real, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            BasicFileAttributes finalLexicalAttributes = Files.readAttributes(
                    absolute, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (realAttributes.isSymbolicLink()
                    || !realAttributes.isDirectory()
                    || finalLexicalAttributes.isSymbolicLink()
                    || !finalLexicalAttributes.isDirectory()
                    || !sameEntry(initial, realAttributes)
                    || !sameEntry(initial, finalLexicalAttributes)) {
                throw failure(INCOMPLETE_IO, null);
            }
            if (!Files.isReadable(real)) {
                throw failure(UNREADABLE_INPUT, null);
            }
            return new RootValidation(real, realAttributes);
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException exception) {
            throw failure(UNREADABLE_INPUT, null);
        } catch (IOException | SecurityException | UnsupportedOperationException exception) {
            throw failure(INCOMPLETE_IO, null);
        }
    }

    private static void verifyRootIdentity(
            RootValidation root,
            SecureDirectoryStream<Path> rootDirectory,
            SelectionContext context)
            throws FixtureSelectionException {
        try {
            BasicFileAttributeView openView =
                    rootDirectory.getFileAttributeView(BasicFileAttributeView.class);
            if (openView == null) {
                throw failure(INCOMPLETE_IO, null);
            }
            BasicFileAttributes openAttributes = openView.readAttributes();
            BasicFileAttributes pathAttributes = Files.readAttributes(
                    root.path(), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            openAttributes = observe(
                    context,
                    ResolutionCheckpoint.ROOT_OPENED,
                    null,
                    openAttributes);
            pathAttributes = observe(
                    context,
                    ResolutionCheckpoint.ROOT_OPENED,
                    null,
                    pathAttributes);
            if (openAttributes.isSymbolicLink()
                    || !openAttributes.isDirectory()
                    || pathAttributes.isSymbolicLink()
                    || !pathAttributes.isDirectory()
                    || !sameEntry(
                            root.attributes(), openAttributes, context.strictIdentity())
                    || !sameEntry(
                            root.attributes(), pathAttributes, context.strictIdentity())) {
                throw failure(INCOMPLETE_IO, null);
            }
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException exception) {
            throw failure(UNREADABLE_INPUT, null);
        } catch (IOException | SecurityException exception) {
            throw failure(INCOMPLETE_IO, null);
        }
    }

    private static TreeMap<String, Path> normalizeNominations(Path root, List<Path> nominations)
            throws FixtureSelectionException {
        if (nominations == null) {
            throw failure(INVALID_NOMINATION, null);
        }

        TreeMap<String, Path> normalized = new TreeMap<>();
        for (Path nomination : nominations) {
            if (nomination == null || nomination.isAbsolute()) {
                throw failure(INVALID_NOMINATION, null);
            }

            try {
                Path candidate = root.resolve(nomination.normalize()).normalize();
                if (!candidate.startsWith(root)) {
                    throw failure(INVALID_NOMINATION, null);
                }
                Path relative = root.relativize(candidate);
                normalized.put(relativePath(relative), relative);
            } catch (IllegalArgumentException exception) {
                throw failure(INVALID_NOMINATION, null);
            }
        }
        return normalized;
    }

    private static ValidatedNomination validateNomination(
            Path root,
            SecureDirectoryStream<Path> rootDirectory,
            Path relative,
            String safeNomination,
            SelectionContext context)
            throws FixtureSelectionException {
        List<ValidatedEntry> validatedEntries = new ArrayList<>();
        if (relative.toString().isEmpty()) {
            BasicFileAttributes attributes =
                    readOpenDirectoryAttributes(rootDirectory, safeNomination, context);
            classifyDirectNomination(
                    rootDirectory,
                    null,
                    relative,
                    attributes,
                    safeNomination,
                    context);
            preserveValidatedEntry(
                    relative,
                    attributes,
                    safeNomination,
                    validatedEntries,
                    context);
            return new ValidatedNomination(
                    relative, safeNomination, validatedEntries);
        }
        validateNominationComponents(
                root,
                rootDirectory,
                relative.iterator(),
                root.relativize(root),
                safeNomination,
                validatedEntries,
                context);
        return new ValidatedNomination(
                relative, safeNomination, validatedEntries);
    }

    private static void validateNominationComponents(
            Path root,
            SecureDirectoryStream<Path> directory,
            Iterator<Path> components,
            Path traversed,
            String safeNomination,
            List<ValidatedEntry> validatedEntries,
            SelectionContext context)
            throws FixtureSelectionException {
        Path component = components.next();
        Path current = traversed.resolve(component);
        BasicFileAttributes attributes =
                readEntryAttributes(
                        directory,
                        component,
                        safeNomination,
                        MISSING_NOMINATION,
                        context,
                        ResolutionCheckpoint.SELECTION_BEFORE_DIRECT_CLASSIFICATION);
        if (attributes.isSymbolicLink()) {
            rejectSymlink(root, current, relativePath(current), attributes);
        }
        if (!components.hasNext()) {
            classifyDirectNomination(
                    directory,
                    component,
                    current,
                    attributes,
                    safeNomination,
                    context);
            preserveValidatedEntry(
                    current,
                    attributes,
                    safeNomination,
                    validatedEntries,
                    context);
            return;
        }
        if (!attributes.isDirectory()) {
            throw failure(INVALID_NOMINATION, safeNomination);
        }

        try (SecureDirectoryStream<Path> child =
                openDirectory(
                        directory,
                        component,
                        attributes,
                        safeNomination,
                        MISSING_NOMINATION,
                        context)) {
            preserveValidatedEntry(
                    current,
                    attributes,
                    safeNomination,
                    validatedEntries,
                    context);
            validateNominationComponents(
                    root,
                    child,
                    components,
                    current,
                    safeNomination,
                    validatedEntries,
                    context);
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, safeNomination);
        }
    }

    private static void preserveValidatedEntry(
            Path relative,
            BasicFileAttributes attributes,
            String safeNomination,
            List<ValidatedEntry> validatedEntries,
            SelectionContext context)
            throws FixtureSelectionException {
        if (!context.strictIdentity()) {
            return;
        }
        requireStrictIdentity(attributes, safeNomination);
        validatedEntries.add(new ValidatedEntry(relative, attributes));
    }

    private static void registerValidatedStates(
            ValidatedNomination nomination,
            TreeMap<String, ValidatedEntry> validatedDirectStates,
            SelectionContext context)
            throws FixtureSelectionException {
        if (!context.strictIdentity()) {
            return;
        }
        for (ValidatedEntry entry : nomination.entries()) {
            String safePath = relativePath(entry.relative());
            ValidatedEntry existing =
                    validatedDirectStates.putIfAbsent(safePath, entry);
            if (existing != null
                    && !existing.sameState(entry)) {
                throw failure(INCOMPLETE_IO, nomination.safePath());
            }
        }
    }

    private static void revalidateNomination(
            SecureDirectoryStream<Path> rootDirectory,
            ValidatedNomination nomination,
            SelectionContext context)
            throws FixtureSelectionException {
        if (!context.strictIdentity()) {
            return;
        }
        if (nomination.relative().toString().isEmpty()) {
            if (nomination.entries().size() != 1) {
                throw failure(INCOMPLETE_IO, nomination.safePath());
            }
            BasicFileAttributes current = readOpenDirectoryAttributes(
                    rootDirectory, nomination.safePath(), context);
            verifyValidatedEntry(
                    nomination.entries().get(0),
                    nomination.relative(),
                    current,
                    nomination.safePath());
            return;
        }
        revalidateNominationComponents(
                rootDirectory,
                nomination.relative().iterator(),
                null,
                nomination.entries().iterator(),
                nomination.safePath(),
                context);
    }

    private static void revalidateNominationComponents(
            SecureDirectoryStream<Path> directory,
            Iterator<Path> components,
            Path traversed,
            Iterator<ValidatedEntry> expectedEntries,
            String safeNomination,
            SelectionContext context)
            throws FixtureSelectionException {
        if (!components.hasNext() || !expectedEntries.hasNext()) {
            throw failure(INCOMPLETE_IO, safeNomination);
        }
        Path component = components.next();
        Path current = traversed == null ? component : traversed.resolve(component);
        ValidatedEntry expected = expectedEntries.next();
        BasicFileAttributes attributes = readEntryAttributes(
                directory,
                component,
                safeNomination,
                INCOMPLETE_IO,
                context,
                ResolutionCheckpoint.SELECTION_BEFORE_DIRECT_CLASSIFICATION);
        verifyValidatedEntry(expected, current, attributes, safeNomination);

        if (!components.hasNext()) {
            if (expectedEntries.hasNext()) {
                throw failure(INCOMPLETE_IO, safeNomination);
            }
            return;
        }
        if (!attributes.isDirectory()) {
            throw failure(INCOMPLETE_IO, safeNomination);
        }
        try (SecureDirectoryStream<Path> child =
                openDirectory(
                        directory,
                        component,
                        attributes,
                        safeNomination,
                        INCOMPLETE_IO,
                        context)) {
            revalidateNominationComponents(
                    child,
                    components,
                    current,
                    expectedEntries,
                    safeNomination,
                    context);
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, safeNomination);
        }
    }

    private static void verifyValidatedEntry(
            ValidatedEntry expected,
            Path relative,
            BasicFileAttributes current,
            String safePath)
            throws FixtureSelectionException {
        if (!expected.relative().equals(relative)
                || !expected.sameState(current)) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static void collectNomination(
            Path root,
            SecureDirectoryStream<Path> rootDirectory,
            Path relative,
            TreeMap<String, LoadedFixture> loaded,
            Map<String, ValidatedEntry> validatedDirectStates,
            SelectionContext context)
            throws FixtureSelectionException {
        if (relative.toString().isEmpty()) {
            if (context.strictIdentity()) {
                BasicFileAttributes attributes =
                        readOpenDirectoryAttributes(
                                rootDirectory, relativePath(relative), context);
                verifyValidatedDirectState(
                        relative,
                        attributes,
                        relativePath(relative),
                        validatedDirectStates,
                        context);
            }
            collectDirectory(
                    root,
                    rootDirectory,
                    relative,
                    loaded,
                    validatedDirectStates,
                    context);
            return;
        }
        collectComponents(
                root,
                rootDirectory,
                relative.iterator(),
                root.relativize(root),
                loaded,
                validatedDirectStates,
                context);
    }

    private static void collectComponents(
            Path root,
            SecureDirectoryStream<Path> directory,
            Iterator<Path> components,
            Path traversed,
            TreeMap<String, LoadedFixture> loaded,
            Map<String, ValidatedEntry> validatedDirectStates,
            SelectionContext context)
            throws FixtureSelectionException {
        Path component = components.next();
        Path current = traversed.resolve(component);
        String safePath = relativePath(current);
        BasicFileAttributes attributes =
                readEntryAttributes(
                        directory,
                        component,
                        safePath,
                        INCOMPLETE_IO,
                        context,
                        ResolutionCheckpoint.SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION);
        verifyValidatedDirectState(
                current,
                attributes,
                safePath,
                validatedDirectStates,
                context);
        if (attributes.isSymbolicLink()) {
            rejectSymlink(root, current, safePath, attributes);
        }

        if (components.hasNext()) {
            if (!attributes.isDirectory()) {
                throw failure(INCOMPLETE_IO, safePath);
            }
            try (SecureDirectoryStream<Path> child =
                    openDirectory(
                            directory,
                            component,
                            attributes,
                            safePath,
                            INCOMPLETE_IO,
                            context)) {
                collectComponents(
                        root,
                        child,
                        components,
                        current,
                        loaded,
                        validatedDirectStates,
                        context);
                return;
            } catch (FixtureSelectionException exception) {
                throw exception;
            } catch (IOException exception) {
                throw failure(INCOMPLETE_IO, safePath);
            }
        }

        if (attributes.isRegularFile()) {
            if (isSupported(component)) {
                if (!classifyTransitiveCandidate(
                        directory,
                        component,
                        current,
                        attributes,
                        safePath,
                        context)) {
                    loadFixture(
                            directory,
                            component,
                            attributes,
                            safePath,
                            loaded,
                            context);
                }
            }
            return;
        }
        if (!attributes.isDirectory()) {
            throw failure(INCOMPLETE_IO, safePath);
        }

        try (SecureDirectoryStream<Path> child =
                openDirectory(
                        directory,
                        component,
                        attributes,
                        safePath,
                        INCOMPLETE_IO,
                        context)) {
            collectDirectory(
                    root,
                    child,
                    current,
                    loaded,
                    validatedDirectStates,
                    context);
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static void collectDirectory(
            Path root,
            SecureDirectoryStream<Path> directory,
            Path relativeDirectory,
            TreeMap<String, LoadedFixture> loaded,
            Map<String, ValidatedEntry> validatedDirectStates,
            SelectionContext context)
            throws FixtureSelectionException {
        List<Path> children = new ArrayList<>();
        try {
            for (Path entry : directory) {
                Path name = entry.getFileName();
                if (name == null) {
                    throw failure(INCOMPLETE_IO, relativePath(relativeDirectory));
                }
                children.add(name);
            }
        } catch (DirectoryIteratorException exception) {
            FixtureSelectionError error = exception.getCause() instanceof AccessDeniedException
                    ? UNREADABLE_INPUT
                    : INCOMPLETE_IO;
            throw failure(error, relativePath(relativeDirectory));
        } catch (SecurityException exception) {
            throw failure(UNREADABLE_INPUT, relativePath(relativeDirectory));
        } catch (IllegalStateException exception) {
            throw failure(INCOMPLETE_IO, relativePath(relativeDirectory));
        }

        children.sort(Comparator.comparing(
                child -> relativePath(relativeDirectory.resolve(child))));
        for (Path child : children) {
            Path current = relativeDirectory.resolve(child);
            String safePath = relativePath(current);
            BasicFileAttributes attributes =
                    readEntryAttributes(
                            directory,
                            child,
                            safePath,
                            INCOMPLETE_IO,
                            context,
                            ResolutionCheckpoint.SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION);
            verifyValidatedDirectState(
                    current,
                    attributes,
                    safePath,
                    validatedDirectStates,
                    context);
            if (attributes.isSymbolicLink()) {
                rejectSymlink(root, current, safePath, attributes);
            }
            if (attributes.isRegularFile()) {
                if (isSupported(child)) {
                    if (!classifyTransitiveCandidate(
                            directory,
                            child,
                            current,
                            attributes,
                            safePath,
                            context)) {
                        loadFixture(
                                directory,
                                child,
                                attributes,
                                safePath,
                                loaded,
                                context);
                    }
                }
                continue;
            }
            if (!attributes.isDirectory()) {
                throw failure(INCOMPLETE_IO, safePath);
            }

            try (SecureDirectoryStream<Path> nested =
                    openDirectory(
                            directory,
                            child,
                            attributes,
                            safePath,
                            INCOMPLETE_IO,
                            context)) {
                collectDirectory(
                        root,
                        nested,
                        current,
                        loaded,
                        validatedDirectStates,
                        context);
            } catch (FixtureSelectionException exception) {
                throw exception;
            } catch (IOException exception) {
                throw failure(INCOMPLETE_IO, safePath);
            }
        }
    }

    private static void verifyValidatedDirectState(
            Path relative,
            BasicFileAttributes current,
            String safePath,
            Map<String, ValidatedEntry> validatedDirectStates,
            SelectionContext context)
            throws FixtureSelectionException {
        if (!context.strictIdentity()) {
            return;
        }
        ValidatedEntry expected =
                validatedDirectStates.get(relativePath(relative));
        if (expected != null && !expected.sameState(current)) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static void classifyDirectNomination(
            SecureDirectoryStream<Path> directory,
            Path fileName,
            Path relative,
            BasicFileAttributes attributes,
            String safePath,
            SelectionContext context)
            throws FixtureSelectionException {
        if (!context.strictIdentity()) {
            return;
        }
        requireStrictIdentity(attributes, safePath);
        invokeHook(
                context,
                ResolutionCheckpoint.SELECTION_BEFORE_DIRECT_CLASSIFICATION,
                safePath);

        var reservedPath = context.reservations().atPath(relative);
        if (reservedPath.isPresent()) {
            if (!reservedPath.orElseThrow().sameState(attributes)) {
                throw failure(INCOMPLETE_IO, safePath);
            }
            verifyDirectState(directory, fileName, attributes, safePath, context);
            throw failure(DIRECT_CONTROL_NOMINATION, safePath);
        }
        var reservedIdentity = context.reservations().withIdentity(attributes);
        if (reservedIdentity.isPresent()) {
            if (!reservedIdentity.orElseThrow().sameState(attributes)) {
                throw failure(INCOMPLETE_IO, safePath);
            }
            verifyDirectState(directory, fileName, attributes, safePath, context);
            throw failure(DIRECT_CONTROL_NOMINATION, safePath);
        }
        verifyDirectState(directory, fileName, attributes, safePath, context);
        if (attributes.isRegularFile() && fileName != null && !isSupported(fileName)) {
            throw failure(INVALID_NOMINATION, safePath);
        }
        if (!attributes.isRegularFile() && !attributes.isDirectory()) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static void verifyDirectState(
            SecureDirectoryStream<Path> directory,
            Path fileName,
            BasicFileAttributes expected,
            String safePath,
            SelectionContext context)
            throws FixtureSelectionException {
        BasicFileAttributes current = fileName == null
                ? readOpenDirectoryAttributes(directory, safePath, context)
                : readEntryAttributes(
                        directory,
                        fileName,
                        safePath,
                        INCOMPLETE_IO,
                        context,
                        ResolutionCheckpoint.SELECTION_BEFORE_DIRECT_CLASSIFICATION);
        if (!sameEntry(expected, current, true)) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static boolean classifyTransitiveCandidate(
            SecureDirectoryStream<Path> directory,
            Path fileName,
            Path relative,
            BasicFileAttributes attributes,
            String safePath,
            SelectionContext context)
            throws FixtureSelectionException {
        if (!context.strictIdentity()) {
            return false;
        }
        requireStrictIdentity(attributes, safePath);
        invokeHook(
                context,
                ResolutionCheckpoint.SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION,
                safePath);

        ControlReservation matching = null;
        var reservedPath = context.reservations().atPath(relative);
        if (reservedPath.isPresent()) {
            matching = reservedPath.orElseThrow();
            if (!matching.sameState(attributes)) {
                throw failure(INCOMPLETE_IO, safePath);
            }
        } else {
            var reservedIdentity = context.reservations().withIdentity(attributes);
            if (reservedIdentity.isPresent()) {
                matching = reservedIdentity.orElseThrow();
                if (!matching.sameState(attributes)) {
                    throw failure(INCOMPLETE_IO, safePath);
                }
            }
        }

        BasicFileAttributes current = readEntryAttributes(
                directory,
                fileName,
                safePath,
                INCOMPLETE_IO,
                context,
                ResolutionCheckpoint.SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION);
        if (!sameEntry(attributes, current, true)) {
            throw failure(INCOMPLETE_IO, safePath);
        }
        if (matching != null && !matching.sameState(current)) {
            throw failure(INCOMPLETE_IO, safePath);
        }
        return matching != null;
    }

    private static void requireStrictIdentity(
            BasicFileAttributes attributes, String safePath)
            throws FixtureSelectionException {
        if (attributes.fileKey() == null
                || attributes.size() < 0L
                || attributes.lastModifiedTime() == null
                || attributes.creationTime() == null) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static void loadFixture(
            SecureDirectoryStream<Path> directory,
            Path fileName,
            BasicFileAttributes attributes,
            String safePath,
            TreeMap<String, LoadedFixture> loaded,
            SelectionContext context)
            throws FixtureSelectionException {
        if (!loaded.containsKey(safePath)) {
            loaded.put(
                    safePath,
                    new LoadedFixture(
                            safePath,
                            decode(
                                    directory,
                                    fileName,
                                    attributes,
                                    safePath,
                                    context)));
        }
    }

    private static String decode(
            SecureDirectoryStream<Path> directory,
            Path fileName,
            BasicFileAttributes expectedAttributes,
            String safePath,
            SelectionContext context)
            throws FixtureSelectionException {
        long expectedSize = trustedEncodedSize(expectedAttributes, safePath);
        try (SeekableByteChannel channel = directory.newByteChannel(
                fileName, Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS))) {
            verifyRegularFileIdentityAndSize(
                    directory,
                    fileName,
                    expectedAttributes,
                    expectedSize,
                    safePath,
                    context);
            verifyOpenedChannelState(channel, expectedSize, 0L, safePath);
            verifyRegularFileIdentityAndSize(
                    directory,
                    fileName,
                    expectedAttributes,
                    expectedSize,
                    safePath,
                    context);
            if (expectedSize > MAX_SUPPORTED_FILE_SIZE_BYTES) {
                throw failure(UNSUPPORTED_OVERSIZED_INPUT, safePath);
            }

            String content;
            try {
                content = readStrictUtf8(channel, expectedSize);
            } catch (CharacterCodingException exception) {
                verifyOpenedChannelSize(channel, expectedSize, safePath);
                verifyRegularFileIdentityAndSize(
                        directory,
                        fileName,
                        expectedAttributes,
                        expectedSize,
                        safePath,
                        context);
                throw failure(INVALID_UTF8, safePath);
            }
            verifyOpenedChannelState(channel, expectedSize, expectedSize, safePath);
            verifyRegularFileIdentityAndSize(
                    directory,
                    fileName,
                    expectedAttributes,
                    expectedSize,
                    safePath,
                    context);
            return content;
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_INPUT, safePath);
        } catch (UnsupportedOperationException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static void verifyRegularFileIdentityAndSize(
            SecureDirectoryStream<Path> directory,
            Path fileName,
            BasicFileAttributes expectedAttributes,
            long expectedSize,
            String safePath,
            SelectionContext context)
            throws FixtureSelectionException {
        BasicFileAttributes currentAttributes =
                readEntryAttributes(
                        directory,
                        fileName,
                        safePath,
                        INCOMPLETE_IO,
                        context,
                        ResolutionCheckpoint.SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION);
        if (!(context.strictIdentity()
                ? sameStrictRegularFileAndSize(
                        expectedAttributes, currentAttributes, expectedSize)
                : sameRegularFileAndSize(
                        expectedAttributes, currentAttributes, expectedSize))) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static long trustedEncodedSize(
            BasicFileAttributes expectedAttributes, String safePath)
            throws FixtureSelectionException {
        if (!expectedAttributes.isRegularFile() || expectedAttributes.size() < 0L) {
            throw failure(INCOMPLETE_IO, safePath);
        }
        return expectedAttributes.size();
    }

    private static boolean sameRegularFileAndSize(
            BasicFileAttributes expectedAttributes,
            BasicFileAttributes currentAttributes,
            long expectedSize) {
        return expectedAttributes.isRegularFile()
                && currentAttributes.isRegularFile()
                && expectedAttributes.size() == expectedSize
                && currentAttributes.size() == expectedSize
                && sameEntry(expectedAttributes, currentAttributes);
    }

    private static boolean sameStrictRegularFileAndSize(
            BasicFileAttributes expectedAttributes,
            BasicFileAttributes currentAttributes,
            long expectedSize) {
        return expectedAttributes.isRegularFile()
                && currentAttributes.isRegularFile()
                && expectedAttributes.size() == expectedSize
                && currentAttributes.size() == expectedSize
                && sameEntry(expectedAttributes, currentAttributes, true);
    }

    private static void verifyOpenedChannelState(
            SeekableByteChannel channel,
            long expectedSize,
            long expectedPosition,
            String safePath)
            throws IOException, FixtureSelectionException {
        verifyOpenedChannelSize(channel, expectedSize, safePath);
        if (channel.position() != expectedPosition) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static void verifyOpenedChannelSize(
            SeekableByteChannel channel, long expectedSize, String safePath)
            throws IOException, FixtureSelectionException {
        if (channel.size() != expectedSize) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static List<LoadedFixture> selectFallback(
            RootValidation root, TreeMap<String, Path> normalizedNominations)
            throws FixtureSelectionException {
        PathState rootState = inspectPath(
                root.path(), root.path(), null, INCOMPLETE_IO);
        if (!rootState.attributes().isDirectory()
                || !sameEntry(root.attributes(), rootState.attributes())) {
            throw failure(INCOMPLETE_IO, null);
        }

        for (Map.Entry<String, Path> nomination : normalizedNominations.entrySet()) {
            validateNominationFallback(
                    root.path(), nomination.getValue(), nomination.getKey());
        }

        TreeMap<String, LoadedFixture> loaded = new TreeMap<>();
        for (Path nomination : normalizedNominations.values()) {
            collectNominationFallback(root.path(), nomination, loaded);
        }
        verifyPathState(root.path(), root.path(), rootState, null);
        if (loaded.isEmpty()) {
            throw failure(ZERO_SELECTED_FILES, null);
        }
        return List.copyOf(loaded.values());
    }

    private static void validateNominationFallback(
            Path root, Path relative, String safeNomination)
            throws FixtureSelectionException {
        if (relative.toString().isEmpty()) {
            PathState state = inspectPath(root, root, safeNomination, MISSING_NOMINATION);
            if (!state.attributes().isDirectory()) {
                throw failure(INVALID_NOMINATION, safeNomination);
            }
            return;
        }

        Path traversed = root.relativize(root);
        Iterator<Path> components = relative.iterator();
        while (components.hasNext()) {
            traversed = traversed.resolve(components.next());
            Path current = root.resolve(traversed).normalize();
            PathState state = inspectPath(
                    root, current, safeNomination, MISSING_NOMINATION);
            if (components.hasNext() && !state.attributes().isDirectory()) {
                throw failure(INVALID_NOMINATION, safeNomination);
            }
        }
    }

    private static void collectNominationFallback(
            Path root,
            Path relative,
            TreeMap<String, LoadedFixture> loaded)
            throws FixtureSelectionException {
        if (relative.toString().isEmpty()) {
            PathState state = inspectPath(root, root, null, INCOMPLETE_IO);
            collectDirectoryFallback(root, root, relative, state, loaded);
            return;
        }

        Path traversed = root.relativize(root);
        Iterator<Path> components = relative.iterator();
        while (components.hasNext()) {
            traversed = traversed.resolve(components.next());
            String safePath = relativePath(traversed);
            Path current = root.resolve(traversed).normalize();
            PathState state = inspectPath(root, current, safePath, INCOMPLETE_IO);

            if (components.hasNext()) {
                if (!state.attributes().isDirectory()) {
                    throw failure(INCOMPLETE_IO, safePath);
                }
                continue;
            }
            collectPathFallback(root, current, traversed, state, loaded);
        }
    }

    private static void collectPathFallback(
            Path root,
            Path path,
            Path relative,
            PathState state,
            TreeMap<String, LoadedFixture> loaded)
            throws FixtureSelectionException {
        String safePath = relativePath(relative);
        if (state.attributes().isRegularFile()) {
            if (isSupported(path)) {
                loadFixtureFallback(root, path, state, safePath, loaded);
            }
            return;
        }
        if (!state.attributes().isDirectory()) {
            throw failure(INCOMPLETE_IO, safePath);
        }
        collectDirectoryFallback(root, path, relative, state, loaded);
    }

    private static void collectDirectoryFallback(
            Path root,
            Path directory,
            Path relativeDirectory,
            PathState expectedState,
            TreeMap<String, LoadedFixture> loaded)
            throws FixtureSelectionException {
        String safeDirectory = relativePath(relativeDirectory);
        verifyPathState(root, directory, expectedState, safeDirectory);

        List<Path> children = new ArrayList<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory)) {
            verifyPathState(root, directory, expectedState, safeDirectory);
            try {
                for (Path entry : entries) {
                    Path name = entry.getFileName();
                    if (name == null
                            || name.isAbsolute()
                            || name.getNameCount() != 1
                            || name.toString().equals(".")
                            || name.toString().equals("..")) {
                        throw failure(INCOMPLETE_IO, safeDirectory);
                    }
                    children.add(name);
                }
            } catch (DirectoryIteratorException exception) {
                FixtureSelectionError error = exception.getCause() instanceof AccessDeniedException
                        ? UNREADABLE_INPUT
                        : INCOMPLETE_IO;
                throw failure(error, safeDirectory);
            }
            verifyPathState(root, directory, expectedState, safeDirectory);
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_INPUT, safeDirectory);
        } catch (UnsupportedOperationException exception) {
            throw failure(INCOMPLETE_IO, safeDirectory);
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, safeDirectory);
        }

        children.sort(Comparator.comparing(
                child -> relativePath(relativeDirectory.resolve(child))));
        for (Path child : children) {
            Path relative = relativeDirectory.resolve(child);
            String safePath = relativePath(relative);
            Path path = directory.resolve(child).normalize();
            if (!path.startsWith(directory.normalize())) {
                throw failure(INCOMPLETE_IO, safePath);
            }
            PathState state = inspectPath(root, path, safePath, INCOMPLETE_IO);
            collectPathFallback(root, path, relative, state, loaded);
        }
        verifyPathState(root, directory, expectedState, safeDirectory);
    }

    private static void loadFixtureFallback(
            Path root,
            Path file,
            PathState state,
            String safePath,
            TreeMap<String, LoadedFixture> loaded)
            throws FixtureSelectionException {
        if (!loaded.containsKey(safePath)) {
            loaded.put(
                    safePath,
                    new LoadedFixture(
                            safePath, decodeFallback(root, file, state, safePath)));
        }
    }

    private static String decodeFallback(
            Path root, Path file, PathState expectedState, String safePath)
            throws FixtureSelectionException {
        long expectedSize = trustedEncodedSize(expectedState.attributes(), safePath);
        try (SeekableByteChannel channel = openFallbackByteChannel(
                root, file, expectedState, safePath)) {
            verifyRegularPathStateAndSize(root, file, expectedState, expectedSize, safePath);
            verifyOpenedChannelState(channel, expectedSize, 0L, safePath);
            verifyRegularPathStateAndSize(root, file, expectedState, expectedSize, safePath);
            if (expectedSize > MAX_SUPPORTED_FILE_SIZE_BYTES) {
                throw failure(UNSUPPORTED_OVERSIZED_INPUT, safePath);
            }

            String content;
            try {
                content = readStrictUtf8(channel, expectedSize);
            } catch (CharacterCodingException exception) {
                verifyOpenedChannelSize(channel, expectedSize, safePath);
                verifyRegularPathStateAndSize(root, file, expectedState, expectedSize, safePath);
                throw failure(INVALID_UTF8, safePath);
            }
            verifyOpenedChannelState(channel, expectedSize, expectedSize, safePath);
            verifyRegularPathStateAndSize(root, file, expectedState, expectedSize, safePath);
            return content;
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_INPUT, safePath);
        } catch (UnsupportedOperationException | IllegalArgumentException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static String readStrictUtf8(SeekableByteChannel channel, long expectedSize)
            throws IOException {
        var decoder = StandardCharsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);

        ByteBuffer encoded = ByteBuffer.allocate(8192);
        encoded.limit(0);
        CharBuffer decoded = CharBuffer.allocate(8192);
        StringBuilder content = new StringBuilder();
        long remaining = expectedSize;
        boolean endOfInput = remaining == 0L;

        while (true) {
            if (!endOfInput) {
                encoded.compact();
                int allowed = (int) Math.min((long) encoded.remaining(), remaining);
                encoded.limit(encoded.position() + allowed);
                int count = channel.read(encoded);
                if (count <= 0) {
                    throw new IOException();
                }
                remaining -= count;
                encoded.flip();
                endOfInput = remaining == 0L;
            }

            CoderResult result;
            do {
                result = decoder.decode(encoded, decoded, endOfInput);
                appendDecoded(content, decoded);
                if (result.isError()) {
                    result.throwException();
                }
            } while (result.isOverflow());

            if (endOfInput) {
                break;
            }
        }

        CoderResult result;
        do {
            result = decoder.flush(decoded);
            appendDecoded(content, decoded);
            if (result.isError()) {
                result.throwException();
            }
        } while (result.isOverflow());

        ByteBuffer additionalByte = ByteBuffer.allocate(1);
        if (channel.read(additionalByte) != -1) {
            throw new IOException();
        }
        return content.toString();
    }

    private static void appendDecoded(StringBuilder content, CharBuffer decoded) {
        decoded.flip();
        content.append(decoded);
        decoded.clear();
    }

    private static SeekableByteChannel openFallbackByteChannel(
            Path root, Path file, PathState expectedState, String safePath)
            throws IOException, FixtureSelectionException {
        verifyPathState(root, file, expectedState, safePath);
        try {
            return Files.newByteChannel(
                    file, Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS));
        } catch (UnsupportedOperationException | IllegalArgumentException exception) {
            // Providers such as the JDK ZIP filesystem reject NOFOLLOW_LINKS as an open option.
            // Revalidate immediately before the provider-compatible open; the caller validates
            // again before reading and after EOF.
            verifyPathState(root, file, expectedState, safePath);
            return Files.newByteChannel(file, Set.of(StandardOpenOption.READ));
        }
    }

    private static PathState inspectPath(
            Path root,
            Path candidate,
            String safePath,
            FixtureSelectionError missingCategory)
            throws FixtureSelectionException {
        Path path = candidate.normalize();
        if (!path.startsWith(root)) {
            throw failure(INCOMPLETE_IO, safePath);
        }

        BasicFileAttributes before =
                readPathAttributes(path, safePath, missingCategory);
        if (before.isSymbolicLink()) {
            rejectSymlink(root, root.relativize(path), relativePath(root.relativize(path)), before);
        }

        Path real = readRealPath(path, safePath, missingCategory);
        BasicFileAttributes after =
                readPathAttributes(path, safePath, missingCategory);
        if (after.isSymbolicLink()) {
            rejectSymlink(root, root.relativize(path), relativePath(root.relativize(path)), after);
        }
        if (!real.startsWith(root) || !sameEntry(before, after)) {
            throw failure(INCOMPLETE_IO, safePath);
        }
        return new PathState(real, after);
    }

    private static void verifyPathState(
            Path root,
            Path path,
            PathState expected,
            String safePath)
            throws FixtureSelectionException {
        PathState current = inspectPath(root, path, safePath, INCOMPLETE_IO);
        if (!expected.realPath().equals(current.realPath())
                || !sameEntry(expected.attributes(), current.attributes())) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static void verifyRegularPathStateAndSize(
            Path root,
            Path path,
            PathState expected,
            long expectedSize,
            String safePath)
            throws FixtureSelectionException {
        PathState current = inspectPath(root, path, safePath, INCOMPLETE_IO);
        if (!expected.realPath().equals(current.realPath())
                || !sameRegularFileAndSize(
                        expected.attributes(), current.attributes(), expectedSize)) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static BasicFileAttributes readPathAttributes(
            Path path,
            String safePath,
            FixtureSelectionError missingCategory)
            throws FixtureSelectionException {
        try {
            return Files.readAttributes(
                    path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        } catch (NoSuchFileException exception) {
            throw failure(missingCategory, safePath);
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_INPUT, safePath);
        } catch (UnsupportedOperationException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static Path readRealPath(
            Path path,
            String safePath,
            FixtureSelectionError missingCategory)
            throws FixtureSelectionException {
        try {
            return path.toRealPath();
        } catch (NoSuchFileException exception) {
            throw failure(missingCategory, safePath);
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_INPUT, safePath);
        } catch (UnsupportedOperationException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static BasicFileAttributes readOpenDirectoryAttributes(
            SecureDirectoryStream<Path> directory,
            String safePath,
            SelectionContext context)
            throws FixtureSelectionException {
        try {
            BasicFileAttributeView view =
                    directory.getFileAttributeView(BasicFileAttributeView.class);
            if (view == null) {
                throw failure(INCOMPLETE_IO, safePath);
            }
            return observe(
                    context,
                    ResolutionCheckpoint.SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION,
                    safePath,
                    view.readAttributes());
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_INPUT, safePath);
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static BasicFileAttributes readEntryAttributes(
            SecureDirectoryStream<Path> directory,
            Path name,
            String safePath,
            FixtureSelectionError missingCategory,
            SelectionContext context,
            ResolutionCheckpoint checkpoint)
            throws FixtureSelectionException {
        try {
            BasicFileAttributeView view = directory.getFileAttributeView(
                    name, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            if (view == null) {
                throw failure(INCOMPLETE_IO, safePath);
            }
            return observe(context, checkpoint, safePath, view.readAttributes());
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (NoSuchFileException exception) {
            throw failure(missingCategory, safePath);
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_INPUT, safePath);
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static SecureDirectoryStream<Path> openDirectory(
            SecureDirectoryStream<Path> parent,
            Path name,
            BasicFileAttributes expectedAttributes,
            String safePath,
            FixtureSelectionError missingCategory,
            SelectionContext context)
            throws FixtureSelectionException {
        SecureDirectoryStream<Path> opened = null;
        boolean identityVerified = false;
        try {
            if (expectedAttributes.isSymbolicLink() || !expectedAttributes.isDirectory()) {
                throw failure(INCOMPLETE_IO, safePath);
            }

            opened = parent.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS);

            BasicFileAttributes openAttributes =
                    readOpenDirectoryAttributes(opened, safePath, context);
            BasicFileAttributes currentAttributes =
                    readEntryAttributes(
                            parent,
                            name,
                            safePath,
                            missingCategory,
                            context,
                            ResolutionCheckpoint.SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION);
            if (openAttributes.isSymbolicLink()
                    || !openAttributes.isDirectory()
                    || currentAttributes.isSymbolicLink()
                    || !currentAttributes.isDirectory()
                    || !sameEntry(
                            expectedAttributes,
                            openAttributes,
                            context.strictIdentity())
                    || !sameEntry(
                            expectedAttributes,
                            currentAttributes,
                            context.strictIdentity())) {
                throw failure(INCOMPLETE_IO, safePath);
            }

            identityVerified = true;
            return opened;
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (NoSuchFileException exception) {
            throw failure(missingCategory, safePath);
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_INPUT, safePath);
        } catch (UnsupportedOperationException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        } catch (IOException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        } finally {
            if (!identityVerified && opened != null) {
                closeQuietly(opened);
            }
        }
    }

    private static void closeQuietly(DirectoryStream<Path> directory) {
        try {
            directory.close();
        } catch (IOException ignored) {
            // The public failure remains category-only.
        }
    }

    @SuppressWarnings("unchecked")
    private static SecureDirectoryStream<Path> asSecureDirectory(
            DirectoryStream<Path> directory) {
        return directory instanceof SecureDirectoryStream<?> secure
                ? (SecureDirectoryStream<Path>) secure
                : null;
    }

    private static void rejectSymlink(
            Path root,
            Path relative,
            String safePath,
            BasicFileAttributes observedAttributes)
            throws FixtureSelectionException {
        Path link = root.resolve(relative).normalize();
        try {
            Path target = Files.readSymbolicLink(link);
            if (!sameSymbolicLink(link, observedAttributes, target)) {
                throw failure(INCOMPLETE_IO, safePath);
            }
            Path candidate = target.isAbsolute()
                    ? target.normalize()
                    : link.getParent().resolve(target).normalize();
            Path resolved = candidate.toRealPath();
            if (!sameSymbolicLink(link, observedAttributes, target)) {
                throw failure(INCOMPLETE_IO, safePath);
            }
            if (!resolved.startsWith(root)) {
                throw failure(ESCAPING_SYMLINK, safePath);
            }
            throw failure(UNSUPPORTED_SYMLINK, safePath);
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (IOException | SecurityException | UnsupportedOperationException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static boolean sameSymbolicLink(
            Path link,
            BasicFileAttributes expectedAttributes,
            Path expectedTarget)
            throws IOException {
        BasicFileAttributes attributes = Files.readAttributes(
                link, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        return attributes.isSymbolicLink()
                && sameEntry(expectedAttributes, attributes)
                && expectedTarget.equals(Files.readSymbolicLink(link));
    }

    private static boolean sameEntry(
            BasicFileAttributes expected, BasicFileAttributes current) {
        if (expected.isDirectory() != current.isDirectory()
                || expected.isRegularFile() != current.isRegularFile()
                || expected.isSymbolicLink() != current.isSymbolicLink()
                || expected.isOther() != current.isOther()) {
            return false;
        }

        Object expectedKey = expected.fileKey();
        Object currentKey = current.fileKey();
        if (expectedKey != null && currentKey != null) {
            return expectedKey.equals(currentKey);
        }
        return expected.size() == current.size()
                && expected.lastModifiedTime().equals(current.lastModifiedTime())
                && expected.creationTime().equals(current.creationTime());
    }

    private static boolean sameEntry(
            BasicFileAttributes expected,
            BasicFileAttributes current,
            boolean strictIdentity) {
        if (!strictIdentity) {
            return sameEntry(expected, current);
        }
        return expected.isDirectory() == current.isDirectory()
                && expected.isRegularFile() == current.isRegularFile()
                && expected.isSymbolicLink() == current.isSymbolicLink()
                && expected.isOther() == current.isOther()
                && expected.fileKey() != null
                && current.fileKey() != null
                && expected.fileKey().equals(current.fileKey())
                && expected.size() == current.size()
                && expected.lastModifiedTime() != null
                && expected.lastModifiedTime().equals(current.lastModifiedTime())
                && expected.creationTime() != null
                && expected.creationTime().equals(current.creationTime());
    }

    private static BasicFileAttributes observe(
            SelectionContext context,
            ResolutionCheckpoint checkpoint,
            String safePath,
            BasicFileAttributes attributes)
            throws FixtureSelectionException {
        if (!context.strictIdentity()) {
            return attributes;
        }
        try {
            BasicFileAttributes observed =
                    context.hook().observed(checkpoint, safePath, attributes);
            if (observed == null) {
                throw failure(INCOMPLETE_IO, safePath);
            }
            return observed;
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static void invokeHook(
            SelectionContext context,
            ResolutionCheckpoint checkpoint,
            String safePath)
            throws FixtureSelectionException {
        if (!context.strictIdentity()) {
            return;
        }
        try {
            context.hook().reached(checkpoint, safePath);
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_IO, safePath);
        }
    }

    private static boolean isSupported(Path path) {
        Path fileName = path.getFileName();
        if (fileName == null) {
            return false;
        }
        String name = fileName.toString();
        return SUPPORTED_EXTENSIONS.stream().anyMatch(name::endsWith);
    }

    private static String relativePath(Path relative) {
        StringBuilder normalized = new StringBuilder();
        for (Path component : relative) {
            if (!normalized.isEmpty()) {
                normalized.append('/');
            }
            normalized.append(component);
        }
        return normalized.toString();
    }

    private static FixtureSelectionException failure(FixtureSelectionError error, String safePath) {
        return new FixtureSelectionException(error, safePath == null || safePath.isEmpty() ? null : safePath);
    }

    private record RootValidation(Path path, BasicFileAttributes attributes) {}

    private record PathState(Path realPath, BasicFileAttributes attributes) {}

    /** Ephemeral direct-nomination state retained only through one strict selection. */
    private static final class ValidatedEntry {
        private final Path relative;
        private final boolean directory;
        private final boolean regularFile;
        private final boolean symbolicLink;
        private final boolean other;
        private final Object fileKey;
        private final long size;
        private final FileTime lastModifiedTime;
        private final FileTime creationTime;

        private ValidatedEntry(
                Path relative, BasicFileAttributes attributes) {
            this.relative = relative;
            this.directory = attributes.isDirectory();
            this.regularFile = attributes.isRegularFile();
            this.symbolicLink = attributes.isSymbolicLink();
            this.other = attributes.isOther();
            this.fileKey = attributes.fileKey();
            this.size = attributes.size();
            this.lastModifiedTime = attributes.lastModifiedTime();
            this.creationTime = attributes.creationTime();
        }

        private Path relative() {
            return relative;
        }

        private boolean sameState(BasicFileAttributes attributes) {
            return directory == attributes.isDirectory()
                    && regularFile == attributes.isRegularFile()
                    && symbolicLink == attributes.isSymbolicLink()
                    && other == attributes.isOther()
                    && attributes.fileKey() != null
                    && fileKey.equals(attributes.fileKey())
                    && size == attributes.size()
                    && lastModifiedTime.equals(attributes.lastModifiedTime())
                    && creationTime.equals(attributes.creationTime());
        }

        private boolean sameState(ValidatedEntry other) {
            return directory == other.directory
                    && regularFile == other.regularFile
                    && symbolicLink == other.symbolicLink
                    && this.other == other.other
                    && fileKey.equals(other.fileKey)
                    && size == other.size
                    && lastModifiedTime.equals(other.lastModifiedTime)
                    && creationTime.equals(other.creationTime);
        }
    }

    private record ValidatedNomination(
            Path relative,
            String safePath,
            List<ValidatedEntry> entries) {
        private ValidatedNomination {
            entries = List.copyOf(entries);
        }
    }

    private record SelectionContext(
            ControlReservations reservations,
            ResolutionHook hook,
            boolean strictIdentity) {
        private static SelectionContext ordinary() {
            return new SelectionContext(null, ResolutionHook.NONE, false);
        }

        private static SelectionContext reserved(
                ControlReservations reservations, ResolutionHook hook) {
            return new SelectionContext(
                    java.util.Objects.requireNonNull(reservations, "reservations"),
                    java.util.Objects.requireNonNull(hook, "hook"),
                    true);
        }
    }
}
