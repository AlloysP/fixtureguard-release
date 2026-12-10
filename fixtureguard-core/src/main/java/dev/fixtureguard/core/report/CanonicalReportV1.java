package dev.fixtureguard.core.report;

import dev.fixtureguard.core.waiver.EvaluatedFinding;
import java.util.List;

/** An immutable semantic report over caller-supplied canonical evaluated findings. */
public final class CanonicalReportV1 {
    private final List<EvaluatedFinding> findings;

    private CanonicalReportV1(List<EvaluatedFinding> findings) {
        this.findings = findings;
    }

    public static CanonicalReportV1 create(List<EvaluatedFinding> findings) {
        if (findings == null) {
            throw new NullPointerException("findings are required");
        }
        for (EvaluatedFinding finding : findings) {
            if (finding == null) {
                throw new NullPointerException("finding is required");
            }
        }
        for (int index = 1; index < findings.size(); index++) {
            if (findings.get(index - 1).compareTo(findings.get(index)) > 0) {
                throw new IllegalArgumentException("findings must be in canonical order");
            }
        }
        return new CanonicalReportV1(List.copyOf(findings));
    }

    public String schema() {
        return "fixtureguard.report.v1";
    }

    public List<EvaluatedFinding> findings() {
        return findings;
    }

    public boolean isClean() {
        for (EvaluatedFinding finding : findings) {
            if (finding.waiverState() != EvaluatedFinding.WaiverState.ACTIVE) {
                return false;
            }
        }
        return true;
    }
}
