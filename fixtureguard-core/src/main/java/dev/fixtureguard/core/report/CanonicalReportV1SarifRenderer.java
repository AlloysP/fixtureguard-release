package dev.fixtureguard.core.report;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.fixtureguard.core.waiver.EvaluatedFinding;
import java.util.List;

/** Renders one complete canonical report as FixtureGuard SARIF mapping v1 bytes. */
public final class CanonicalReportV1SarifRenderer {
    private CanonicalReportV1SarifRenderer() {}

    public static byte[] render(CanonicalReportV1 report) {
        if (report == null) {
            throw new NullPointerException("report is required");
        }

        try {
            List<EvaluatedFinding> findings = report.findings();
            boolean[] emittedRules = preflight(report, findings);

            StringBuilder json = new StringBuilder();
            json.append("{\"version\":\"2.1.0\",\"$schema\":");
            appendJsonString(
                    json,
                    "https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/"
                            + "schemas/sarif-schema-2.1.0.json");
            json.append(",\"runs\":[{\"tool\":{\"driver\":{\"name\":\"FixtureGuard\",\"rules\":[");
            appendRules(json, emittedRules);
            json.append("],\"isComprehensive\":")
                    .append(allRulesEmitted(emittedRules))
                    .append(",\"properties\":{\"fixtureguardSarifMapping\":")
                    .append("\"fixtureguard.sarif.v1\"}}},")
                    .append("\"newlineSequences\":[\"\\r\\n\",\"\\r\",\"\\n\"],")
                    .append("\"columnKind\":\"unicodeCodePoints\",\"results\":[");
            appendResults(json, findings, emittedRules);
            json.append("]}]}\n");
            return json.toString().getBytes(UTF_8);
        } catch (RuntimeException failure) {
            throw invalidReport();
        }
    }

    private static boolean[] preflight(
            CanonicalReportV1 report, List<EvaluatedFinding> findings) {
        if (!"fixtureguard.report.v1".equals(report.schema()) || findings == null) {
            throw invalidReport();
        }

        boolean[] emittedRules = new boolean[5];
        EvaluatedFinding previous = null;
        for (EvaluatedFinding finding : findings) {
            validateFinding(finding);
            int ordinal = ruleOrdinal(finding.detectorId());
            emittedRules[ordinal] = true;
            if (previous != null && compareCanonical(previous, finding) > 0) {
                throw invalidReport();
            }
            previous = finding;
        }

        for (EvaluatedFinding finding : findings) {
            if (filteredRuleIndex(emittedRules, ruleOrdinal(finding.detectorId())) < 0) {
                throw invalidReport();
            }
        }
        return emittedRules;
    }

    private static void validateFinding(EvaluatedFinding finding) {
        if (finding == null
                || finding.detectorId() == null
                || finding.severity() == null
                || finding.repositoryRelativePath() == null
                || finding.fingerprint() == null
                || finding.waiverState() == null
                || finding.message() == null) {
            throw invalidReport();
        }

        int ordinal = ruleOrdinal(finding.detectorId());
        if (ordinal < 0
                || !"error".equals(finding.severity())
                || !ruleMessage(ordinal).equals(finding.message())
                || !isNormalizedRelativePath(finding.repositoryRelativePath())
                || finding.line() <= 0
                || finding.column() <= 0
                || !isFingerprint(finding.fingerprint())
                || !isWellFormedUnicode(finding.detectorId())
                || !isWellFormedUnicode(finding.severity())
                || !isWellFormedUnicode(finding.repositoryRelativePath())
                || !isWellFormedUnicode(finding.fingerprint())
                || !isWellFormedUnicode(finding.message())) {
            throw invalidReport();
        }
    }

    private static int compareCanonical(EvaluatedFinding left, EvaluatedFinding right) {
        int comparison = left.repositoryRelativePath().compareTo(right.repositoryRelativePath());
        if (comparison != 0) {
            return comparison;
        }
        comparison = Integer.compare(left.line(), right.line());
        if (comparison != 0) {
            return comparison;
        }
        comparison = Integer.compare(left.column(), right.column());
        if (comparison != 0) {
            return comparison;
        }
        comparison = left.detectorId().compareTo(right.detectorId());
        if (comparison != 0) {
            return comparison;
        }
        return left.fingerprint().compareTo(right.fingerprint());
    }

    private static void appendRules(StringBuilder json, boolean[] emittedRules) {
        boolean first = true;
        for (int ordinal = 0; ordinal < emittedRules.length; ordinal++) {
            if (!emittedRules[ordinal]) {
                continue;
            }
            if (!first) {
                json.append(',');
            }
            first = false;
            json.append("{\"id\":");
            appendJsonString(json, ruleId(ordinal));
            json.append(",\"shortDescription\":{\"text\":");
            appendJsonString(json, ruleMessage(ordinal));
            json.append("},\"defaultConfiguration\":{\"enabled\":true,\"level\":\"error\"}}");
        }
    }

    private static void appendResults(
            StringBuilder json,
            List<EvaluatedFinding> findings,
            boolean[] emittedRules) {
        boolean first = true;
        for (EvaluatedFinding finding : findings) {
            if (!first) {
                json.append(',');
            }
            first = false;
            int ordinal = ruleOrdinal(finding.detectorId());
            json.append("{\"ruleId\":");
            appendJsonString(json, finding.detectorId());
            json.append(",\"ruleIndex\":")
                    .append(filteredRuleIndex(emittedRules, ordinal))
                    .append(",\"level\":\"error\",\"message\":{\"text\":");
            appendJsonString(json, finding.message());
            json.append("},\"locations\":[{\"physicalLocation\":{\"artifactLocation\":{\"uri\":");
            appendUriString(json, finding.repositoryRelativePath());
            json.append("},\"region\":{\"startLine\":")
                    .append(finding.line())
                    .append(",\"startColumn\":")
                    .append(finding.column())
                    .append(",\"endColumn\":")
                    .append(finding.column())
                    .append("}}}],\"partialFingerprints\":{\"fixtureguard/fgfp/v1\":");
            appendJsonString(json, finding.fingerprint());
            json.append("},\"suppressions\":");
            if (finding.waiverState() == EvaluatedFinding.WaiverState.ACTIVE) {
                json.append("[{\"kind\":\"external\",\"status\":\"accepted\"}]");
            } else {
                json.append("[]");
            }
            json.append(",\"properties\":{\"fixtureguardWaiverState\":");
            appendJsonString(json, waiverStateToken(finding.waiverState()));
            json.append("}}");
        }
    }

    private static void appendJsonString(StringBuilder json, String value) {
        json.append('"');
        for (int index = 0; index < value.length(); ) {
            int codePoint = value.codePointAt(index);
            switch (codePoint) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\b' -> json.append("\\b");
                case '\t' -> json.append("\\t");
                case '\n' -> json.append("\\n");
                case '\f' -> json.append("\\f");
                case '\r' -> json.append("\\r");
                default -> {
                    if (codePoint <= 0x1f) {
                        json.append("\\u00")
                                .append(lowerHexDigit(codePoint >>> 4))
                                .append(lowerHexDigit(codePoint & 0x0f));
                    } else {
                        json.appendCodePoint(codePoint);
                    }
                }
            }
            index += Character.charCount(codePoint);
        }
        json.append('"');
    }

    private static void appendUriString(StringBuilder json, String path) {
        json.append('"');
        for (int index = 0; index < path.length(); ) {
            int codePoint = path.codePointAt(index);
            if (codePoint == '/' || isAsciiUnreserved(codePoint)) {
                json.appendCodePoint(codePoint);
            } else {
                appendPercentEncodedUtf8(json, codePoint);
            }
            index += Character.charCount(codePoint);
        }
        json.append('"');
    }

    private static void appendPercentEncodedUtf8(StringBuilder encoded, int codePoint) {
        if (codePoint <= 0x7f) {
            appendPercentByte(encoded, codePoint);
        } else if (codePoint <= 0x7ff) {
            appendPercentByte(encoded, 0xc0 | (codePoint >>> 6));
            appendPercentByte(encoded, 0x80 | (codePoint & 0x3f));
        } else if (codePoint <= 0xffff) {
            appendPercentByte(encoded, 0xe0 | (codePoint >>> 12));
            appendPercentByte(encoded, 0x80 | ((codePoint >>> 6) & 0x3f));
            appendPercentByte(encoded, 0x80 | (codePoint & 0x3f));
        } else {
            appendPercentByte(encoded, 0xf0 | (codePoint >>> 18));
            appendPercentByte(encoded, 0x80 | ((codePoint >>> 12) & 0x3f));
            appendPercentByte(encoded, 0x80 | ((codePoint >>> 6) & 0x3f));
            appendPercentByte(encoded, 0x80 | (codePoint & 0x3f));
        }
    }

    private static void appendPercentByte(StringBuilder encoded, int value) {
        encoded.append('%')
                .append(upperHexDigit((value >>> 4) & 0x0f))
                .append(upperHexDigit(value & 0x0f));
    }

    private static boolean isAsciiUnreserved(int codePoint) {
        return (codePoint >= 'A' && codePoint <= 'Z')
                || (codePoint >= 'a' && codePoint <= 'z')
                || (codePoint >= '0' && codePoint <= '9')
                || codePoint == '-'
                || codePoint == '.'
                || codePoint == '_'
                || codePoint == '~';
    }

    private static boolean isFingerprint(String value) {
        if (value.length() != 70 || !value.startsWith("fgfp1:")) {
            return false;
        }
        for (int index = 6; index < value.length(); index++) {
            char character = value.charAt(index);
            if (!((character >= '0' && character <= '9')
                    || (character >= 'a' && character <= 'f'))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isNormalizedRelativePath(String value) {
        if (value.isEmpty() || value.charAt(0) == '/' || value.charAt(value.length() - 1) == '/') {
            return false;
        }
        int segmentStart = 0;
        for (int index = 0; index <= value.length(); index++) {
            if (index != value.length() && value.charAt(index) != '/') {
                continue;
            }
            int segmentLength = index - segmentStart;
            if (segmentLength == 0
                    || (segmentLength == 1 && value.charAt(segmentStart) == '.')
                    || (segmentLength == 2
                            && value.charAt(segmentStart) == '.'
                            && value.charAt(segmentStart + 1) == '.')) {
                return false;
            }
            segmentStart = index + 1;
        }
        return true;
    }

    private static boolean isWellFormedUnicode(String value) {
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (Character.isHighSurrogate(character)) {
                if (index + 1 >= value.length()
                        || !Character.isLowSurrogate(value.charAt(index + 1))) {
                    return false;
                }
                index++;
            } else if (Character.isLowSurrogate(character)) {
                return false;
            }
        }
        return true;
    }

    private static int filteredRuleIndex(boolean[] emittedRules, int ordinal) {
        if (ordinal < 0 || ordinal >= emittedRules.length || !emittedRules[ordinal]) {
            return -1;
        }
        int index = 0;
        for (int current = 0; current < ordinal; current++) {
            if (emittedRules[current]) {
                index++;
            }
        }
        return index;
    }

    private static boolean allRulesEmitted(boolean[] emittedRules) {
        for (boolean emitted : emittedRules) {
            if (!emitted) {
                return false;
            }
        }
        return true;
    }

    private static int ruleOrdinal(String detectorId) {
        return switch (detectorId) {
            case "email" -> 0;
            case "payment_card" -> 1;
            case "iban" -> 2;
            case "public_ipv4" -> 3;
            case "fr_phone" -> 4;
            default -> -1;
        };
    }

    private static String ruleId(int ordinal) {
        return switch (ordinal) {
            case 0 -> "email";
            case 1 -> "payment_card";
            case 2 -> "iban";
            case 3 -> "public_ipv4";
            case 4 -> "fr_phone";
            default -> throw invalidReport();
        };
    }

    private static String ruleMessage(int ordinal) {
        return switch (ordinal) {
            case 0 -> "Potential email candidate";
            case 1 -> "Potential payment-card candidate";
            case 2 -> "Potential IBAN candidate";
            case 3 -> "Potential public-IPv4 candidate";
            case 4 -> "Potential French-phone candidate";
            default -> throw invalidReport();
        };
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
        throw invalidReport();
    }

    private static char lowerHexDigit(int value) {
        return (char) (value < 10 ? '0' + value : 'a' + value - 10);
    }

    private static char upperHexDigit(int value) {
        return (char) (value < 10 ? '0' + value : 'A' + value - 10);
    }

    private static IllegalArgumentException invalidReport() {
        return new IllegalArgumentException("report is invalid");
    }
}
