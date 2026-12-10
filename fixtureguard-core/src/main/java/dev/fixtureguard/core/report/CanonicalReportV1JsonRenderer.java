package dev.fixtureguard.core.report;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.fixtureguard.core.waiver.EvaluatedFinding;

/** Renders the canonical report v1 JSON byte representation. */
public final class CanonicalReportV1JsonRenderer {
    private CanonicalReportV1JsonRenderer() {}

    public static byte[] render(CanonicalReportV1 report) {
        if (report == null) {
            throw new NullPointerException("report is required");
        }
        validateUnicode(report);

        StringBuilder json = new StringBuilder();
        json.append("{\"schema\":");
        appendJsonString(json, report.schema());
        json.append(",\"findings\":[");
        boolean first = true;
        for (EvaluatedFinding finding : report.findings()) {
            if (!first) {
                json.append(',');
            }
            first = false;
            json.append("{\"detectorId\":");
            appendJsonString(json, finding.detectorId());
            json.append(",\"severity\":");
            appendJsonString(json, finding.severity());
            json.append(",\"path\":");
            appendJsonString(json, finding.repositoryRelativePath());
            json.append(",\"line\":").append(finding.line());
            json.append(",\"column\":").append(finding.column());
            json.append(",\"fingerprint\":");
            appendJsonString(json, finding.fingerprint());
            json.append(",\"waiverState\":");
            appendJsonString(json, waiverStateToken(finding.waiverState()));
            json.append(",\"message\":");
            appendJsonString(json, finding.message());
            json.append('}');
        }
        json.append("]}\n");
        return json.toString().getBytes(UTF_8);
    }

    private static void validateUnicode(CanonicalReportV1 report) {
        validateUnicode(report.schema());
        for (EvaluatedFinding finding : report.findings()) {
            validateUnicode(finding.detectorId());
            validateUnicode(finding.severity());
            validateUnicode(finding.repositoryRelativePath());
            validateUnicode(finding.fingerprint());
            validateUnicode(finding.message());
        }
    }

    private static void validateUnicode(String value) {
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (Character.isHighSurrogate(character)) {
                if (index + 1 >= value.length()
                        || !Character.isLowSurrogate(value.charAt(index + 1))) {
                    throw invalidUnicode();
                }
                index++;
            } else if (Character.isLowSurrogate(character)) {
                throw invalidUnicode();
            }
        }
    }

    private static IllegalArgumentException invalidUnicode() {
        return new IllegalArgumentException("report contains invalid Unicode");
    }

    private static void appendJsonString(StringBuilder json, String value) {
        json.append('"');
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\b' -> json.append("\\b");
                case '\t' -> json.append("\\t");
                case '\n' -> json.append("\\n");
                case '\f' -> json.append("\\f");
                case '\r' -> json.append("\\r");
                default -> {
                    if (character <= 0x1f) {
                        json.append("\\u00");
                        json.append(hexDigit(character >>> 4));
                        json.append(hexDigit(character & 0x0f));
                    } else {
                        json.append(character);
                    }
                }
            }
        }
        json.append('"');
    }

    private static char hexDigit(int value) {
        return (char) (value < 10 ? '0' + value : 'a' + value - 10);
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
