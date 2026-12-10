package dev.fixtureguard.core.selection;

import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Ephemeral identity and named-entry state retained only through fixture selection. */
final class ControlReservation {
    private final Path relativePath;
    private final Object fileKey;
    private final long size;
    private final FileTime lastModifiedTime;
    private final FileTime creationTime;

    ControlReservation(Path relativePath, BasicFileAttributes attributes) {
        this.relativePath = Objects.requireNonNull(relativePath, "relativePath");
        this.fileKey = Objects.requireNonNull(attributes.fileKey(), "fileKey");
        this.size = attributes.size();
        this.lastModifiedTime =
                Objects.requireNonNull(attributes.lastModifiedTime(), "lastModifiedTime");
        this.creationTime = Objects.requireNonNull(attributes.creationTime(), "creationTime");
    }

    Path relativePath() {
        return relativePath;
    }

    boolean sameIdentity(BasicFileAttributes attributes) {
        return attributes.fileKey() != null && fileKey.equals(attributes.fileKey());
    }

    boolean sameIdentity(ControlReservation other) {
        return fileKey.equals(other.fileKey);
    }

    boolean sameState(BasicFileAttributes attributes) {
        return attributes.isRegularFile()
                && !attributes.isDirectory()
                && !attributes.isSymbolicLink()
                && !attributes.isOther()
                && attributes.size() == size
                && sameIdentity(attributes)
                && lastModifiedTime.equals(attributes.lastModifiedTime())
                && creationTime.equals(attributes.creationTime());
    }
}

/** The one or two control identities reserved during configuration-resolved selection. */
final class ControlReservations {
    private final List<ControlReservation> values;

    ControlReservations(ControlReservation configuration, ControlReservation waiver) {
        values = waiver == null
                ? List.of(Objects.requireNonNull(configuration, "configuration"))
                : List.of(
                        Objects.requireNonNull(configuration, "configuration"), waiver);
    }

    List<ControlReservation> values() {
        return values;
    }

    Optional<ControlReservation> atPath(Path relativePath) {
        return values.stream()
                .filter(reservation -> reservation.relativePath().equals(relativePath))
                .findFirst();
    }

    Optional<ControlReservation> withIdentity(BasicFileAttributes attributes) {
        return values.stream()
                .filter(reservation -> reservation.sameIdentity(attributes))
                .findFirst();
    }
}
