package dev.fixtureguard.core.waiver;

import dev.fixtureguard.core.finding.SafeFinding;
import java.util.Objects;

/** An immutable safe finding paired with its exact-fingerprint waiver state. */
public final class EvaluatedFinding implements Comparable<EvaluatedFinding> {
    private final SafeFinding finding;
    private final WaiverState waiverState;

    EvaluatedFinding(SafeFinding finding, WaiverState waiverState) {
        this.finding = Objects.requireNonNull(finding, "finding is required");
        this.waiverState = Objects.requireNonNull(waiverState, "waiver state is required");
    }

    public enum WaiverState {
        UNWAIVED,
        ACTIVE,
        EXPIRED
    }

    public String detectorId() {
        return finding.detectorId();
    }

    public String severity() {
        return finding.severity();
    }

    public String repositoryRelativePath() {
        return finding.repositoryRelativePath();
    }

    public int line() {
        return finding.line();
    }

    public int column() {
        return finding.column();
    }

    public String fingerprint() {
        return finding.fingerprint();
    }

    public WaiverState waiverState() {
        return waiverState;
    }

    public String message() {
        return finding.message();
    }

    @Override
    public int compareTo(EvaluatedFinding other) {
        Objects.requireNonNull(other, "evaluated finding is required");
        return finding.compareTo(other.finding);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof EvaluatedFinding evaluatedFinding)) {
            return false;
        }
        return finding.equals(evaluatedFinding.finding)
                && waiverState == evaluatedFinding.waiverState;
    }

    @Override
    public int hashCode() {
        return Objects.hash(finding, waiverState);
    }

    @Override
    public String toString() {
        return "EvaluatedFinding[detectorId="
                + detectorId()
                + ", severity="
                + severity()
                + ", repositoryRelativePath="
                + repositoryRelativePath()
                + ", line="
                + line()
                + ", column="
                + column()
                + ", fingerprint="
                + fingerprint()
                + ", waiverState="
                + waiverState
                + ", message="
                + message()
                + "]";
    }

}
