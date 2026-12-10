package dev.fixtureguard.core.waiver;

import dev.fixtureguard.core.finding.SafeFinding;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Applies validated exact-fingerprint waivers to caller-supplied safe findings. */
public final class ExactFingerprintWaiverEvaluator {
    private ExactFingerprintWaiverEvaluator() {}

    public static List<EvaluatedFinding> evaluate(
            List<SafeFinding> findings,
            List<ExactFingerprintWaiver> waivers,
            LocalDate referenceDate) {
        validateListObjects(findings, waivers, referenceDate);
        validateFindings(findings);
        Map<String, ExactFingerprintWaiver> waiversByFingerprint = validateWaivers(waivers);

        List<EvaluatedFinding> evaluatedFindings = new ArrayList<>(findings.size());
        for (SafeFinding finding : findings) {
            ExactFingerprintWaiver waiver = waiversByFingerprint.get(finding.fingerprint());
            EvaluatedFinding.WaiverState state = stateFor(waiver, referenceDate);
            evaluatedFindings.add(new EvaluatedFinding(finding, state));
        }
        evaluatedFindings.sort(null);
        return List.copyOf(evaluatedFindings);
    }

    private static void validateListObjects(
            List<SafeFinding> findings,
            List<ExactFingerprintWaiver> waivers,
            LocalDate referenceDate) {
        if (findings == null) {
            throw new NullPointerException("findings are required");
        }
        if (waivers == null) {
            throw new NullPointerException("waivers are required");
        }
        if (referenceDate == null) {
            throw new NullPointerException("reference date is required");
        }
    }

    private static void validateFindings(List<SafeFinding> findings) {
        for (SafeFinding finding : findings) {
            if (finding == null) {
                throw new NullPointerException("finding is required");
            }
        }
    }

    private static Map<String, ExactFingerprintWaiver> validateWaivers(
            List<ExactFingerprintWaiver> waivers) {
        Map<String, ExactFingerprintWaiver> waiversByFingerprint = new HashMap<>();
        for (ExactFingerprintWaiver waiver : waivers) {
            if (waiver == null) {
                throw new NullPointerException("waiver is required");
            }
            if (waiversByFingerprint.putIfAbsent(waiver.fingerprint(), waiver) != null) {
                throw new IllegalArgumentException("duplicate waiver fingerprint");
            }
        }
        return waiversByFingerprint;
    }

    private static EvaluatedFinding.WaiverState stateFor(
            ExactFingerprintWaiver waiver, LocalDate referenceDate) {
        if (waiver == null) {
            return EvaluatedFinding.WaiverState.UNWAIVED;
        }
        if (referenceDate.isAfter(waiver.expiry())) {
            return EvaluatedFinding.WaiverState.EXPIRED;
        }
        return EvaluatedFinding.WaiverState.ACTIVE;
    }
}
