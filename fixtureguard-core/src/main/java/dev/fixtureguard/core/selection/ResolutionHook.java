package dev.fixtureguard.core.selection;

import java.io.IOException;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Set;

/** Package-private deterministic seam for capability and observable-race tests. */
interface ResolutionHook {
    ResolutionHook NONE = new ResolutionHook() {};

    default DirectoryStream<Path> openRoot(Path root) throws IOException {
        return Files.newDirectoryStream(root);
    }

    default boolean secureDirectoryAvailable(
            DirectoryStream<Path> openedRoot,
            SecureDirectoryStream<Path> secureRoot)
            throws IOException {
        return true;
    }

    default SeekableByteChannel openControl(
            SecureDirectoryStream<Path> directory,
            Path name,
            Set<? extends OpenOption> options)
            throws IOException {
        return directory.newByteChannel(name, options);
    }

    default SecureDirectoryStream<Path> openDirectory(
            SecureDirectoryStream<Path> directory,
            Path name,
            LinkOption... options)
            throws IOException {
        return directory.newDirectoryStream(name, options);
    }

    default void reached(ResolutionCheckpoint checkpoint, String safePath) throws IOException {}

    default BasicFileAttributes observed(
            ResolutionCheckpoint checkpoint,
            String safePath,
            BasicFileAttributes attributes)
            throws IOException {
        return attributes;
    }
}

enum ResolutionCheckpoint {
    ROOT_RESOLVED,
    ROOT_OPENED,
    CONTROL_OBSERVED,
    CONTROL_OPENED,
    CONTROL_BEFORE_READ,
    CONTROL_AFTER_READ,
    CONTROL_BEFORE_PARSE,
    CONTROL_AFTER_PARSE,
    SELECTION_BEFORE_DIRECT_CLASSIFICATION,
    SELECTION_AFTER_DIRECT_VALIDATION,
    SELECTION_BEFORE_COLLECTION,
    SELECTION_BEFORE_TRANSITIVE_CLASSIFICATION,
    SELECTION_AFTER_COLLECTION,
    BEFORE_SELECTION,
    AFTER_SELECTION
}
