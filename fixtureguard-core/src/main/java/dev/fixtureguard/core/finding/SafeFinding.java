package dev.fixtureguard.core.finding;

import java.util.Objects;

/** An immutable pre-waiver finding containing only approved safe structural data. */
public final class SafeFinding implements Comparable<SafeFinding> {
    private final String detectorId;
    private final String severity;
    private final String repositoryRelativePath;
    private final int line;
    private final int column;
    private final String fingerprint;
    private final String message;

    SafeFinding(
            String detectorId,
            String severity,
            String repositoryRelativePath,
            int line,
            int column,
            String fingerprint,
            String message) {
        this.detectorId = Objects.requireNonNull(detectorId, "detector ID is required");
        this.severity = Objects.requireNonNull(severity, "severity is required");
        this.repositoryRelativePath =
                Objects.requireNonNull(repositoryRelativePath, "path is required");
        this.line = line;
        this.column = column;
        this.fingerprint = Objects.requireNonNull(fingerprint, "fingerprint is required");
        this.message = Objects.requireNonNull(message, "message is required");
    }

    public String detectorId() {
        return detectorId;
    }

    public String severity() {
        return severity;
    }

    public String repositoryRelativePath() {
        return repositoryRelativePath;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }

    public String fingerprint() {
        return fingerprint;
    }

    public String message() {
        return message;
    }

    @Override
    public int compareTo(SafeFinding other) {
        Objects.requireNonNull(other, "finding is required");
        int comparison = repositoryRelativePath.compareTo(other.repositoryRelativePath);
        if (comparison != 0) {
            return comparison;
        }
        comparison = Integer.compare(line, other.line);
        if (comparison != 0) {
            return comparison;
        }
        comparison = Integer.compare(column, other.column);
        if (comparison != 0) {
            return comparison;
        }
        comparison = detectorId.compareTo(other.detectorId);
        if (comparison != 0) {
            return comparison;
        }
        return fingerprint.compareTo(other.fingerprint);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SafeFinding finding)) {
            return false;
        }
        return line == finding.line
                && column == finding.column
                && detectorId.equals(finding.detectorId)
                && severity.equals(finding.severity)
                && repositoryRelativePath.equals(finding.repositoryRelativePath)
                && fingerprint.equals(finding.fingerprint)
                && message.equals(finding.message);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                detectorId,
                severity,
                repositoryRelativePath,
                line,
                column,
                fingerprint,
                message);
    }

    @Override
    public String toString() {
        return "SafeFinding[detectorId="
                + detectorId
                + ", severity="
                + severity
                + ", repositoryRelativePath="
                + repositoryRelativePath
                + ", line="
                + line
                + ", column="
                + column
                + ", fingerprint="
                + fingerprint
                + ", message="
                + message
                + "]";
    }
}
