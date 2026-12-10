package dev.fixtureguard.core.report;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.fixtureguard.core.waiver.EvaluatedFinding;
import java.util.List;

/** Renders the canonical report v1 text byte representation. */
public final class CanonicalReportV1TextRenderer {
    private CanonicalReportV1TextRenderer() {}

    public static byte[] render(CanonicalReportV1 report) {
        if (report == null) {
            throw new NullPointerException("report is required");
        }

        List<EvaluatedFinding> findings = report.findings();
        validateUnicode(report.schema(), findings);

        StringBuilder text = new StringBuilder();
        text.append("fixtureguard.text.v1 outcome=");
        text.append(report.isClean() ? "clean" : "failing");
        text.append('\n');
        for (EvaluatedFinding finding : findings) {
            text.append("finding detectorId=");
            CanonicalTextV1StringEncoder.appendQuotedValidated(text, finding.detectorId());
            text.append(" severity=");
            CanonicalTextV1StringEncoder.appendQuotedValidated(text, finding.severity());
            text.append(" path=");
            CanonicalTextV1StringEncoder.appendQuotedValidated(
                    text, finding.repositoryRelativePath());
            text.append(" line=").append(finding.line());
            text.append(" column=").append(finding.column());
            text.append(" fingerprint=");
            CanonicalTextV1StringEncoder.appendQuotedValidated(text, finding.fingerprint());
            text.append(" waiverState=");
            CanonicalTextV1StringEncoder.appendQuotedValidated(
                    text, waiverStateToken(finding.waiverState()));
            text.append(" message=");
            CanonicalTextV1StringEncoder.appendQuotedValidated(text, finding.message());
            text.append('\n');
        }
        return text.toString().getBytes(UTF_8);
    }

    private static void validateUnicode(String schema, List<EvaluatedFinding> findings) {
        validateUnicode(schema);
        for (EvaluatedFinding finding : findings) {
            validateUnicode(finding.detectorId());
            validateUnicode(finding.severity());
            validateUnicode(finding.repositoryRelativePath());
            validateUnicode(finding.fingerprint());
            validateUnicode(finding.message());
        }
    }

    private static void validateUnicode(String value) {
        if (!CanonicalTextV1StringEncoder.isWellFormedUnicode(value)) {
            throw invalidUnicode();
        }
    }

    private static IllegalArgumentException invalidUnicode() {
        return new IllegalArgumentException("report contains invalid Unicode");
    }

    private static String waiverStateToken(EvaluatedFinding.WaiverState waiverState) {
        if (waiverState == EvaluatedFinding.WaiverState.UNWAIVED) {
            return "unwaived";
        }
        if (waiverState == EvaluatedFinding.WaiverState.ACTIVE) {
            return "active";
        }
        if (waiverState == EvaluatedFinding.WaiverState.EXPIRED) {
            return "expired";
        }
        throw new IllegalStateException("unsupported waiver state");
    }
}
