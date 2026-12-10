package dev.fixtureguard.core.selection;

import static dev.fixtureguard.core.selection.FixtureSelectionError.ESCAPING_CONTROL_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.MISSING_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.NONREGULAR_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNREADABLE_CONTROL_INPUT;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_CONTROL_SYMLINK;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT;

import dev.fixtureguard.core.config.ControlDocumentException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Objects;
import java.util.Set;

/** Shared Java-only D018 stable named-control acquisition boundary. */
final class ControlFileAcquirer {
    private static final int MAX_ENCODED_BYTES = 1_048_576;

    private final Path root;
    private final SecureDirectoryStream<Path> rootDirectory;
    private final ResolutionHook hook;

    ControlFileAcquirer(
            Path root,
            SecureDirectoryStream<Path> rootDirectory,
            ResolutionHook hook) {
        this.root = Objects.requireNonNull(root, "root");
        this.rootDirectory = Objects.requireNonNull(rootDirectory, "rootDirectory");
        this.hook = Objects.requireNonNull(hook, "hook");
    }

    <T> ParsedControl<T> acquireAndParse(
            Path relativePath,
            ControlParser<T> parser,
            ReservationValidator reservationValidator)
            throws FixtureSelectionException, ControlDocumentException {
        Objects.requireNonNull(parser, "parser");
        Objects.requireNonNull(reservationValidator, "reservationValidator");
        Path relative = validateRelative(relativePath);
        try {
            return withParent(
                    rootDirectory,
                    relative.iterator(),
                    root.relativize(root),
                    MISSING_CONTROL_INPUT,
                    (directory, name, safePath) ->
                            acquireTerminal(
                                    directory,
                                    name,
                                    relative,
                                    safePath,
                                    parser,
                                    reservationValidator));
        } catch (FixtureSelectionException | ControlDocumentException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, relativePath(relative));
        }
    }

    void revalidate(ControlReservation reservation) throws FixtureSelectionException {
        Path relative = reservation.relativePath();
        try {
            withParent(
                    rootDirectory,
                    relative.iterator(),
                    root.relativize(root),
                    INCOMPLETE_CONTROL_INPUT,
                    (directory, name, safePath) -> {
                        BasicFileAttributes current =
                                readEntryAttributes(
                                        directory,
                                        name,
                                        safePath,
                                        INCOMPLETE_CONTROL_INPUT);
                        if (!reservation.sameState(current)) {
                            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
                        }
                        return null;
                    });
        } catch (ControlDocumentException impossible) {
            throw failure(INCOMPLETE_CONTROL_INPUT, relativePath(relative));
        } catch (RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, relativePath(relative));
        }
    }

    private <T> ParsedControl<T> acquireTerminal(
            SecureDirectoryStream<Path> directory,
            Path name,
            Path relative,
            String safePath,
            ControlParser<T> parser,
            ReservationValidator reservationValidator)
            throws FixtureSelectionException, ControlDocumentException {
        byte[] encoded = null;
        SeekableByteChannel channel = null;
        boolean channelClosed = false;
        try {
            BasicFileAttributes initial =
                    readEntryAttributes(directory, name, safePath, MISSING_CONTROL_INPUT);
            invoke(ResolutionCheckpoint.CONTROL_OBSERVED, safePath);
            if (initial.isSymbolicLink()) {
                rejectSymlink(relative, safePath, initial);
            }
            requireRegularObservation(initial, safePath);
            ControlReservation reservation = new ControlReservation(relative, initial);

            channel = openChannel(directory, name, safePath);
            invoke(ResolutionCheckpoint.CONTROL_OPENED, safePath);
            verifyNamedState(directory, name, reservation, safePath);
            verifyChannelState(channel, initial.size(), 0L, safePath);
            verifyNamedState(directory, name, reservation, safePath);
            if (initial.size() > MAX_ENCODED_BYTES) {
                closeChannel(channel, safePath);
                channelClosed = true;
                verifyNamedState(directory, name, reservation, safePath);
                throw failure(UNSUPPORTED_OVERSIZED_CONTROL_INPUT, safePath);
            }

            invoke(ResolutionCheckpoint.CONTROL_BEFORE_READ, safePath);
            encoded = readExactly(channel, (int) initial.size(), safePath);
            invoke(ResolutionCheckpoint.CONTROL_AFTER_READ, safePath);
            verifyChannelState(channel, initial.size(), initial.size(), safePath);
            verifyNamedState(directory, name, reservation, safePath);
            closeChannel(channel, safePath);
            channelClosed = true;
            verifyNamedState(directory, name, reservation, safePath);

            invoke(ResolutionCheckpoint.CONTROL_BEFORE_PARSE, safePath);
            verifyNamedState(directory, name, reservation, safePath);
            try {
                reservationValidator.validate(reservation);
            } catch (FixtureSelectionException exception) {
                verifyNamedState(directory, name, reservation, safePath);
                throw exception;
            }
            verifyNamedState(directory, name, reservation, safePath);
            T value;
            try {
                value = parser.parse(encoded);
            } catch (ControlDocumentException exception) {
                verifyNamedState(directory, name, reservation, safePath);
                throw exception;
            }
            invoke(ResolutionCheckpoint.CONTROL_AFTER_PARSE, safePath);
            verifyNamedState(directory, name, reservation, safePath);
            return new ParsedControl<>(value, reservation);
        } catch (FixtureSelectionException | ControlDocumentException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_CONTROL_INPUT, safePath);
        } catch (IOException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        } catch (RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        } finally {
            if (!channelClosed && channel != null) {
                closeQuietly(channel);
            }
            if (encoded != null) {
                Arrays.fill(encoded, (byte) 0);
            }
        }
    }

    private SeekableByteChannel openChannel(
            SecureDirectoryStream<Path> directory, Path name, String safePath)
            throws IOException, FixtureSelectionException {
        SeekableByteChannel opened = hook.openControl(
                directory,
                name,
                Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS));
        if (opened == null) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
        return opened;
    }

    private byte[] readExactly(
            SeekableByteChannel channel, int expectedSize, String safePath)
            throws IOException, FixtureSelectionException {
        byte[] encoded = new byte[expectedSize];
        try {
            ByteBuffer target = ByteBuffer.wrap(encoded);
            while (target.hasRemaining()) {
                int count = channel.read(target);
                if (count <= 0) {
                    throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
                }
            }
            ByteBuffer additional = ByteBuffer.allocate(1);
            if (channel.read(additional) != -1) {
                throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
            }
            return encoded;
        } catch (IOException | FixtureSelectionException | RuntimeException exception) {
            Arrays.fill(encoded, (byte) 0);
            throw exception;
        }
    }

    private void verifyChannelState(
            SeekableByteChannel channel,
            long expectedSize,
            long expectedPosition,
            String safePath)
            throws IOException, FixtureSelectionException {
        if (!channel.isOpen()
                || channel.size() != expectedSize
                || channel.position() != expectedPosition) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
    }

    private void verifyNamedState(
            SecureDirectoryStream<Path> directory,
            Path name,
            ControlReservation reservation,
            String safePath)
            throws FixtureSelectionException {
        BasicFileAttributes current = readEntryAttributes(
                directory, name, safePath, INCOMPLETE_CONTROL_INPUT);
        try {
            if (!reservation.sameState(current)) {
                throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
            }
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
    }

    private <T> T withParent(
            SecureDirectoryStream<Path> directory,
            Iterator<Path> components,
            Path traversed,
            FixtureSelectionError missingCategory,
            ParentOperation<T> operation)
            throws FixtureSelectionException, ControlDocumentException {
        if (!components.hasNext()) {
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        }
        Path component = components.next();
        Path current = traversed.resolve(component);
        String safePath = relativePath(current);
        if (!components.hasNext()) {
            return operation.apply(directory, component, safePath);
        }

        BasicFileAttributes expected =
                readEntryAttributes(directory, component, safePath, missingCategory);
        if (expected.isSymbolicLink()) {
            rejectSymlink(current, safePath, expected);
        }
        requireDirectoryObservation(expected, safePath);
        SecureDirectoryStream<Path> child =
                openDirectory(directory, component, expected, safePath);
        try {
            return withParent(
                    child, components, current, missingCategory, operation);
        } finally {
            closeDirectory(child, safePath);
        }
    }

    private SecureDirectoryStream<Path> openDirectory(
            SecureDirectoryStream<Path> parent,
            Path name,
            BasicFileAttributes expected,
            String safePath)
            throws FixtureSelectionException {
        SecureDirectoryStream<Path> opened = null;
        try {
            opened = hook.openDirectory(parent, name, LinkOption.NOFOLLOW_LINKS);
            if (opened == null) {
                throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
            }
            BasicFileAttributes openedAttributes = readOpenDirectoryAttributes(opened, safePath);
            BasicFileAttributes current = readEntryAttributes(
                    parent, name, safePath, INCOMPLETE_CONTROL_INPUT);
            if (!sameDirectoryState(expected, openedAttributes)
                    || !sameDirectoryState(expected, current)) {
                throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
            }
            return opened;
        } catch (FixtureSelectionException exception) {
            if (opened != null) {
                closeQuietly(opened);
            }
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            if (opened != null) {
                closeQuietly(opened);
            }
            throw failure(UNREADABLE_CONTROL_INPUT, safePath);
        } catch (IOException | RuntimeException exception) {
            if (opened != null) {
                closeQuietly(opened);
            }
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
    }

    private BasicFileAttributes readOpenDirectoryAttributes(
            SecureDirectoryStream<Path> directory, String safePath)
            throws FixtureSelectionException {
        try {
            BasicFileAttributeView view =
                    directory.getFileAttributeView(BasicFileAttributeView.class);
            if (view == null) {
                throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
            }
            BasicFileAttributes attributes = hook.observed(
                    ResolutionCheckpoint.CONTROL_OBSERVED,
                    safePath,
                    view.readAttributes());
            if (attributes == null) {
                throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
            }
            return attributes;
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_CONTROL_INPUT, safePath);
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
    }

    private BasicFileAttributes readEntryAttributes(
            SecureDirectoryStream<Path> directory,
            Path name,
            String safePath,
            FixtureSelectionError missingCategory)
            throws FixtureSelectionException {
        try {
            BasicFileAttributeView view = directory.getFileAttributeView(
                    name, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            if (view == null) {
                throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
            }
            BasicFileAttributes attributes = hook.observed(
                    ResolutionCheckpoint.CONTROL_OBSERVED,
                    safePath,
                    view.readAttributes());
            if (attributes == null) {
                throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
            }
            return attributes;
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (NoSuchFileException exception) {
            throw failure(missingCategory, safePath);
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_CONTROL_INPUT, safePath);
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
    }

    private void requireRegularObservation(
            BasicFileAttributes attributes, String safePath)
            throws FixtureSelectionException {
        if (!attributes.isRegularFile()
                || attributes.isDirectory()
                || attributes.isSymbolicLink()
                || attributes.isOther()) {
            throw failure(NONREGULAR_CONTROL_INPUT, safePath);
        }
        requireTrustworthyState(attributes, safePath);
    }

    private void requireDirectoryObservation(
            BasicFileAttributes attributes, String safePath)
            throws FixtureSelectionException {
        if (attributes.isSymbolicLink()
                || !attributes.isDirectory()
                || attributes.isRegularFile()
                || attributes.isOther()) {
            throw failure(NONREGULAR_CONTROL_INPUT, safePath);
        }
        requireTrustworthyState(attributes, safePath);
    }

    private void requireTrustworthyState(
            BasicFileAttributes attributes, String safePath)
            throws FixtureSelectionException {
        if (attributes.fileKey() == null
                || attributes.size() < 0L
                || attributes.lastModifiedTime() == null
                || attributes.creationTime() == null) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
    }

    private boolean sameDirectoryState(
            BasicFileAttributes expected, BasicFileAttributes current) {
        return expected.isDirectory()
                && current.isDirectory()
                && !expected.isSymbolicLink()
                && !current.isSymbolicLink()
                && !expected.isRegularFile()
                && !current.isRegularFile()
                && !expected.isOther()
                && !current.isOther()
                && expected.fileKey() != null
                && current.fileKey() != null
                && expected.fileKey().equals(current.fileKey())
                && expected.lastModifiedTime() != null
                && expected.lastModifiedTime().equals(current.lastModifiedTime())
                && expected.creationTime() != null
                && expected.creationTime().equals(current.creationTime());
    }

    private void rejectSymlink(
            Path relative, String safePath, BasicFileAttributes expected)
            throws FixtureSelectionException {
        Path link = root.resolve(relative).normalize();
        try {
            if (!link.startsWith(root)) {
                throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
            }
            Path target = Files.readSymbolicLink(link);
            BasicFileAttributes current = Files.readAttributes(
                    link, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!sameSymbolicLinkState(expected, current)
                    || !target.equals(Files.readSymbolicLink(link))) {
                throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
            }
            Path candidate = target.isAbsolute()
                    ? target.normalize()
                    : link.getParent().resolve(target).normalize();
            Path resolved = candidate.toRealPath();
            BasicFileAttributes after = Files.readAttributes(
                    link, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!sameSymbolicLinkState(expected, after)
                    || !target.equals(Files.readSymbolicLink(link))) {
                throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
            }
            if (!resolved.startsWith(root)) {
                throw failure(ESCAPING_CONTROL_SYMLINK, safePath);
            }
            throw failure(UNSUPPORTED_CONTROL_SYMLINK, safePath);
        } catch (FixtureSelectionException exception) {
            throw exception;
        } catch (AccessDeniedException | SecurityException exception) {
            throw failure(UNREADABLE_CONTROL_INPUT, safePath);
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
    }

    private boolean sameSymbolicLinkState(
            BasicFileAttributes expected, BasicFileAttributes current) {
        return expected.isSymbolicLink()
                && current.isSymbolicLink()
                && expected.fileKey() != null
                && current.fileKey() != null
                && expected.fileKey().equals(current.fileKey())
                && expected.size() == current.size()
                && expected.lastModifiedTime() != null
                && expected.lastModifiedTime().equals(current.lastModifiedTime())
                && expected.creationTime() != null
                && expected.creationTime().equals(current.creationTime());
    }

    private void invoke(ResolutionCheckpoint checkpoint, String safePath)
            throws FixtureSelectionException {
        try {
            hook.reached(checkpoint, safePath);
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
    }

    private Path validateRelative(Path relativePath) throws FixtureSelectionException {
        if (relativePath == null
                || relativePath.isAbsolute()
                || relativePath.toString().isEmpty()
                || !relativePath.equals(relativePath.normalize())) {
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        }
        Path resolved = root.resolve(relativePath).normalize();
        if (!resolved.startsWith(root)) {
            throw failure(INCOMPLETE_CONTROL_INPUT, null);
        }
        return relativePath;
    }

    private void closeChannel(SeekableByteChannel channel, String safePath)
            throws FixtureSelectionException {
        try {
            channel.close();
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
    }

    private void closeDirectory(DirectoryStream<Path> directory, String safePath)
            throws FixtureSelectionException {
        try {
            directory.close();
        } catch (IOException | RuntimeException exception) {
            throw failure(INCOMPLETE_CONTROL_INPUT, safePath);
        }
    }

    private static void closeQuietly(SeekableByteChannel channel) {
        try {
            channel.close();
        } catch (IOException | RuntimeException ignored) {
            // The public failure remains fixed and cause-free.
        }
    }

    private static void closeQuietly(DirectoryStream<Path> directory) {
        try {
            directory.close();
        } catch (IOException | RuntimeException ignored) {
            // The public failure remains fixed and cause-free.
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
    interface ControlParser<T> {
        T parse(byte[] encoded) throws ControlDocumentException;
    }

    @FunctionalInterface
    interface ReservationValidator {
        void validate(ControlReservation reservation) throws FixtureSelectionException;
    }

    @FunctionalInterface
    private interface ParentOperation<T> {
        T apply(
                        SecureDirectoryStream<Path> directory,
                        Path name,
                        String safePath)
                throws FixtureSelectionException, ControlDocumentException;
    }

    record ParsedControl<T>(T value, ControlReservation reservation) {
        ParsedControl {
            Objects.requireNonNull(value, "value");
            Objects.requireNonNull(reservation, "reservation");
        }
    }
}
