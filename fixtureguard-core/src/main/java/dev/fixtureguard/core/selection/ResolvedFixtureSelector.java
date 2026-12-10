package dev.fixtureguard.core.selection;

import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONFIGURATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_ENCODING;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_LOCATION;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_CONTROL_YAML;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INVALID_WAIVER;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNREADABLE_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT;

import dev.fixtureguard.core.config.ConfigurationV1;
import dev.fixtureguard.core.config.ControlDocumentError;
import dev.fixtureguard.core.config.ControlDocumentException;
import dev.fixtureguard.core.config.ControlDocumentParser;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Resolves one explicit D017 configuration through the Java-only D018 boundary. */
public final class ResolvedFixtureSelector {
    private ResolvedFixtureSelector() {}

    /**
     * Resolves and loads one complete selection from one explicit caller-supplied absolute
     * configuration path.
     */
    public static ResolvedFixtureSelection resolveAndLoad(Path configurationPath)
            throws FixtureSelectionException {
        return resolveAndLoad(configurationPath, ResolutionHook.NONE);
    }

    static ResolvedFixtureSelection resolveAndLoad(
            Path configurationPath, ResolutionHook hook)
            throws FixtureSelectionException {
        Objects.requireNonNull(hook, "hook");
        ConfigurationLocation location = resolveLocation(configurationPath, hook);
        DirectoryStream<Path> openedRoot = openRoot(location.root(), hook);
        SecureDirectoryStream<Path> secureRoot = asSecureDirectory(openedRoot);
        if (secureRoot == null) {
            closeQuietly(openedRoot);
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        }
        if (!secureDirectoryAvailable(openedRoot, secureRoot, hook)) {
            closeQuietly(openedRoot);
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        }

        boolean closed = false;
        ControlFileAcquirer acquirer = null;
        ControlReservation configurationReservation = null;
        ControlReservation waiverReservation = null;
        try {
            verifyRoot(
                    location.root(),
                    secureRoot,
                    location.rootObservation(),
                    hook);
            ControlFileAcquirer currentAcquirer =
                    new ControlFileAcquirer(location.root(), secureRoot, hook);
            acquirer = currentAcquirer;

            ControlFileAcquirer.ParsedControl<ConfigurationV1> parsedConfiguration =
                    parseControl(
                            () -> currentAcquirer.acquireAndParse(
                                    location.configurationRelative(),
                                    ControlDocumentParser::parseConfigurationV1,
                                    ignored -> {}));
            ConfigurationV1 configuration = parsedConfiguration.value();
            ControlReservation currentConfigurationReservation =
                    parsedConfiguration.reservation();
            configurationReservation = currentConfigurationReservation;

            List<ExactFingerprintWaiver> waivers = List.of();
            if (configuration.waiverFile().isPresent()) {
                Path waiverRelative =
                        portableRelativePath(location.root(), configuration.waiverFile().orElseThrow());
                if (waiverRelative.equals(currentConfigurationReservation.relativePath())) {
                    currentAcquirer.revalidate(currentConfigurationReservation);
                    throw failure(INVALID_CONFIGURATION, relativePath(waiverRelative));
                }
                ControlFileAcquirer.ParsedControl<List<ExactFingerprintWaiver>> parsedWaiver;
                try {
                    parsedWaiver = parseControl(
                            () -> currentAcquirer.acquireAndParse(
                                    waiverRelative,
                                    ControlDocumentParser::parseWaiverFileV1,
                                    reservation -> {
                                        if (currentConfigurationReservation.sameIdentity(
                                                reservation)) {
                                            currentAcquirer.revalidate(
                                                    currentConfigurationReservation);
                                            throw failure(
                                                    INVALID_CONFIGURATION,
                                                    relativePath(waiverRelative));
                                        }
                                    }));
                } catch (FixtureSelectionException exception) {
                    currentAcquirer.revalidate(currentConfigurationReservation);
                    throw exception;
                }
                waivers = parsedWaiver.value();
                waiverReservation = parsedWaiver.reservation();
            }

            ControlReservations reservations =
                    new ControlReservations(
                            currentConfigurationReservation, waiverReservation);
            List<Path> nominations = new ArrayList<>(configuration.paths().size());
            for (String nomination : configuration.paths()) {
                nominations.add(portableRelativePath(location.root(), nomination));
            }

            invoke(hook, ResolutionCheckpoint.BEFORE_SELECTION, null);
            revalidateAll(currentAcquirer, reservations);
            verifyRootState(
                    location.root(),
                    secureRoot,
                    location.rootObservation(),
                    hook);
            List<LoadedFixture> fixtures = FixtureSelector.selectAndLoadSecure(
                    location.root(),
                    nominations,
                    secureRoot,
                    reservations,
                    hook);
            invoke(hook, ResolutionCheckpoint.AFTER_SELECTION, null);
            revalidateAll(currentAcquirer, reservations);
            verifyRootState(
                    location.root(),
                    secureRoot,
                    location.rootObservation(),
                    hook);

            ResolvedFixtureSelection result = new ResolvedFixtureSelection(
                    configuration.detectorIds(), waivers, fixtures);
            closeRoot(openedRoot);
            closed = true;
            return result;
        } catch (FixtureSelectionException exception) {
            revalidateFailureState(
                    location,
                    secureRoot,
                    hook,
                    acquirer,
                    configurationReservation,
                    waiverReservation);
            throw exception;
        } catch (RuntimeException exception) {
            revalidateFailureState(
                    location,
                    secureRoot,
                    hook,
                    acquirer,
                    configurationReservation,
                    waiverReservation);
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        } finally {
            if (!closed) {
                closeQuietly(openedRoot);
            }
        }
    }

    private static ConfigurationLocation resolveLocation(
            Path configurationPath, ResolutionHook hook)
            throws FixtureSelectionException {
        if (configurationPath == null) {
            throw failure(INVALID_CONTROL_LOCATION, null);
        }
        Path normalized;
        Path fileName;
        Path parent;
        try {
            if (!configurationPath.isAbsolute()) {
                throw failure(INVALID_CONTROL_LOCATION, null);
            }
            normalized = configurationPath.normalize();
            fileName = normalized.getFileName();
            parent = normalized.getParent();
            if (fileName == null
                    || parent == null
                    || !fileName.toString().endsWith(".yml")) {
                throw failure(INVALID_CONTROL_LOCATION, null);
            }
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw failure(INVALID_CONTROL_LOCATION, null);
        }

        Path root;
        try {
            root = parent.toRealPath();
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_CONTROL_INPUT, null);
        } catch (IOException | RuntimeException exception) {
            throw failure(INVALID_CONTROL_LOCATION, null);
        }

        try {
            BasicFileAttributes attributes = Files.readAttributes(
                    root, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            RootObservation observation = RootObservation.create(attributes);
            invoke(hook, ResolutionCheckpoint.ROOT_RESOLVED, null);
            return new ConfigurationLocation(
                    root,
                    root.getFileSystem().getPath(fileName.toString()),
                    observation);
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_CONTROL_INPUT, null);
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        }
    }

    private static DirectoryStream<Path> openRoot(Path root, ResolutionHook hook)
            throws FixtureSelectionException {
        try {
            DirectoryStream<Path> opened = hook.openRoot(root);
            if (opened == null) {
                throw failure(INCOMPLETE_CONTROL_INPUT, null);
            }
            return opened;
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_CONTROL_INPUT, null);
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        }
    }

    private static void verifyRoot(
            Path root,
            SecureDirectoryStream<Path> secureRoot,
            RootObservation expected,
            ResolutionHook hook)
            throws FixtureSelectionException {
        try {
            BasicFileAttributeView openView =
                    secureRoot.getFileAttributeView(BasicFileAttributeView.class);
            if (openView == null) {
                throw failure(INCOMPLETE_CONTROL_INPUT, null);
            }
            BasicFileAttributes opened = hook.observed(
                    ResolutionCheckpoint.ROOT_OPENED, null, openView.readAttributes());
            BasicFileAttributes named = hook.observed(
                    ResolutionCheckpoint.ROOT_OPENED,
                    null,
                    Files.readAttributes(
                            root, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS));
            if (opened == null
                    || named == null
                    || !expected.matches(opened)
                    || !expected.matches(named)
                    || !sameRootState(opened, named)) {
                throw failure(INCOMPLETE_CONTROL_INPUT, null);
            }
            invoke(hook, ResolutionCheckpoint.ROOT_OPENED, null);
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_CONTROL_INPUT, null);
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        }
    }

    private static void verifyRootState(
            Path root,
            SecureDirectoryStream<Path> secureRoot,
            RootObservation expected,
            ResolutionHook hook)
            throws FixtureSelectionException {
        try {
            BasicFileAttributeView openView =
                    secureRoot.getFileAttributeView(BasicFileAttributeView.class);
            if (openView == null) {
                throw failure(INCOMPLETE_CONTROL_INPUT, null);
            }
            BasicFileAttributes opened = hook.observed(
                    ResolutionCheckpoint.ROOT_OPENED, null, openView.readAttributes());
            BasicFileAttributes named = hook.observed(
                    ResolutionCheckpoint.ROOT_OPENED,
                    null,
                    Files.readAttributes(
                            root, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS));
            if (opened == null
                    || named == null
                    || !expected.matches(opened)
                    || !expected.matches(named)
                    || !sameRootState(opened, named)) {
                throw failure(INCOMPLETE_CONTROL_INPUT, null);
            }
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_CONTROL_INPUT, null);
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        }
    }

    private static boolean sameRootState(
            BasicFileAttributes first, BasicFileAttributes second) {
        return first.isDirectory()
                && second.isDirectory()
                && !first.isRegularFile()
                && !second.isRegularFile()
                && !first.isSymbolicLink()
                && !second.isSymbolicLink()
                && !first.isOther()
                && !second.isOther()
                && first.fileKey() != null
                && second.fileKey() != null
                && first.fileKey().equals(second.fileKey())
                && first.lastModifiedTime() != null
                && first.lastModifiedTime().equals(second.lastModifiedTime())
                && first.creationTime() != null
                && first.creationTime().equals(second.creationTime());
    }

    private static void revalidateAll(
            ControlFileAcquirer acquirer, ControlReservations reservations)
            throws FixtureSelectionException {
        for (ControlReservation reservation : reservations.values()) {
            acquirer.revalidate(reservation);
        }
    }

    private static void revalidateFailureState(
            ConfigurationLocation location,
            SecureDirectoryStream<Path> secureRoot,
            ResolutionHook hook,
            ControlFileAcquirer acquirer,
            ControlReservation configurationReservation,
            ControlReservation waiverReservation)
            throws FixtureSelectionException {
        if (acquirer != null && configurationReservation != null) {
            acquirer.revalidate(configurationReservation);
        }
        if (acquirer != null && waiverReservation != null) {
            acquirer.revalidate(waiverReservation);
        }
        verifyRootState(
                location.root(),
                secureRoot,
                location.rootObservation(),
                hook);
    }

    private static Path portableRelativePath(Path root, String value)
            throws FixtureSelectionException {
        try {
            if (".".equals(value)) {
                return root.getFileSystem().getPath("");
            }
            String[] components = value.split("/", -1);
            if (components.length == 0) {
                throw failure(INVALID_CONFIGURATION, null);
            }
            Path relative = root.getFileSystem().getPath(components[0]);
            for (int index = 1; index < components.length; index++) {
                relative = relative.resolve(components[index]);
            }
            Path normalized = relative.normalize();
            if (relative.isAbsolute()
                    || !relative.equals(normalized)
                    || !root.resolve(normalized).normalize().startsWith(root)) {
                throw failure(INVALID_CONFIGURATION, null);
            }
            return relative;
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw failure(INVALID_CONFIGURATION, null);
        }
    }

    private static <T> T parseControl(ControlOperation<T> operation)
            throws FixtureSelectionException {
        try {
            return operation.run();
        } catch (ControlDocumentException exception) {
            throw failure(map(exception.error()), null);
        }
    }

    private static FixtureSelectionError map(ControlDocumentError error) {
        return switch (error) {
            case UNSUPPORTED_OVERSIZED_CONTROL_INPUT ->
                UNSUPPORTED_OVERSIZED_CONTROL_INPUT;
            case INVALID_CONTROL_ENCODING -> INVALID_CONTROL_ENCODING;
            case INVALID_CONTROL_YAML -> INVALID_CONTROL_YAML;
            case INVALID_CONFIGURATION -> INVALID_CONFIGURATION;
            case INVALID_WAIVER -> INVALID_WAIVER;
        };
    }

    private static void invoke(
            ResolutionHook hook, ResolutionCheckpoint checkpoint, String safePath)
            throws FixtureSelectionException {
        try {
            hook.reached(checkpoint, safePath);
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
    }

    private static void closeRoot(DirectoryStream<Path> root)
            throws FixtureSelectionException {
        try {
            root.close();
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        }
    }

    private static void closeQuietly(DirectoryStream<Path> root) {
        try {
            root.close();
        } catch (IOException | RuntimeException ignored) {
            // The public failure remains fixed and cause-free.
        }
    }

    @SuppressWarnings("unchecked")
    private static SecureDirectoryStream<Path> asSecureDirectory(
            DirectoryStream<Path> directory) {
        return directory instanceof SecureDirectoryStream<?> secure
                ? (SecureDirectoryStream<Path>) secure
                : null;
    }

    private static boolean secureDirectoryAvailable(
            DirectoryStream<Path> openedRoot,
            SecureDirectoryStream<Path> secureRoot,
            ResolutionHook hook)
            throws FixtureSelectionException {
        try {
            return hook.secureDirectoryAvailable(openedRoot, secureRoot);
        } catch (IOException | RuntimeException exception) {
            closeQuietly(openedRoot);
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        }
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

    private static FixtureSelectionException failure(
            FixtureSelectionError error, String safePath) {
        return new FixtureSelectionException(
                error, safePath == null || safePath.isEmpty() ? null : safePath);
    }

    @FunctionalInterface
    private interface ControlOperation<T> {
        T run() throws FixtureSelectionException, ControlDocumentException;
    }

    private record ConfigurationLocation(
            Path root,
            Path configurationRelative,
            RootObservation rootObservation) {}

    private record RootObservation(
            Object fileKey,
            java.nio.file.attribute.FileTime lastModifiedTime,
            java.nio.file.attribute.FileTime creationTime) {
        private RootObservation {
            Objects.requireNonNull(fileKey, "fileKey");
            Objects.requireNonNull(lastModifiedTime, "lastModifiedTime");
            Objects.requireNonNull(creationTime, "creationTime");
        }

        static RootObservation create(BasicFileAttributes attributes)
                throws FixtureSelectionException {
            try {
                if (attributes.isSymbolicLink()
                        || !attributes.isDirectory()
                        || attributes.isRegularFile()
                        || attributes.isOther()
                        || attributes.fileKey() == null
                        || attributes.lastModifiedTime() == null
                        || attributes.creationTime() == null) {
                    throw failure(INCOMPLETE_CONTROL_INPUT, null);
                }
                return new RootObservation(
                        attributes.fileKey(),
                        attributes.lastModifiedTime(),
                        attributes.creationTime());
            } catch (FixtureSelectionException exception) {
                throw exception;
            } catch (RuntimeException exception) {
                throw failure(INCOMPLETE_CONTROL_INPUT, null);
            }
        }

        boolean matches(BasicFileAttributes attributes) {
            return attributes.isDirectory()
                    && !attributes.isRegularFile()
                    && !attributes.isSymbolicLink()
                    && !attributes.isOther()
                    && attributes.fileKey() != null
                    && fileKey.equals(attributes.fileKey())
                    && lastModifiedTime.equals(attributes.lastModifiedTime())
                    && creationTime.equals(attributes.creationTime());
        }
    }

}
