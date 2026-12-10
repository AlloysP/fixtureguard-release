package dev.fixtureguard.core.detector;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.finding.SafeFindingFactory;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Creates safe findings for explicitly selected detectors over one already loaded fixture. */
public final class ExplicitDetectorOrchestrator {
    private ExplicitDetectorOrchestrator() {}

    public static List<SafeFinding> createFindings(
            LoadedFixture fixture, Set<String> detectorIds) {
        Objects.requireNonNull(fixture, "fixture is required");
        Objects.requireNonNull(detectorIds, "detector IDs are required");
        if (detectorIds.isEmpty()) {
            throw new IllegalArgumentException("at least one detector ID is required");
        }
        for (String detectorId : detectorIds) {
            validateDetectorId(detectorId);
        }

        String content = fixture.content();
        List<SafeFinding> findings = new ArrayList<>();
        if (detectorIds.contains(EmailDetector.ID)) {
            for (EmailCandidate candidate : EmailDetector.detect(content)) {
                findings.add(SafeFindingFactory.create(
                        fixture, EmailDetector.ID, candidate.startInclusive()));
            }
        }
        if (detectorIds.contains(PaymentCardDetector.ID)) {
            for (PaymentCardCandidate candidate : PaymentCardDetector.detect(content)) {
                findings.add(SafeFindingFactory.create(
                        fixture, PaymentCardDetector.ID, candidate.startInclusive()));
            }
        }
        if (detectorIds.contains(IbanDetector.ID)) {
            for (IbanCandidate candidate : IbanDetector.detect(content)) {
                findings.add(SafeFindingFactory.create(
                        fixture, IbanDetector.ID, candidate.startInclusive()));
            }
        }
        if (detectorIds.contains(PublicIpv4Detector.ID)) {
            for (PublicIpv4Candidate candidate : PublicIpv4Detector.detect(content)) {
                findings.add(SafeFindingFactory.create(
                        fixture, PublicIpv4Detector.ID, candidate.startInclusive()));
            }
        }
        if (detectorIds.contains(FrenchPhoneDetector.ID)) {
            for (FrenchPhoneCandidate candidate : FrenchPhoneDetector.detect(content)) {
                findings.add(SafeFindingFactory.create(
                        fixture, FrenchPhoneDetector.ID, candidate.startInclusive()));
            }
        }

        findings.sort(null);
        return List.copyOf(findings);
    }

    private static void validateDetectorId(String detectorId) {
        Objects.requireNonNull(detectorId, "detector ID is required");
        switch (detectorId) {
            case "email", "payment_card", "iban", "public_ipv4", "fr_phone" -> {
                // The complete explicit selection is validated before dispatch begins.
            }
            default -> throw new IllegalArgumentException("unsupported detector ID");
        }
    }
}
