package dev.fixtureguard.core.finding;

import dev.fixtureguard.core.selection.LoadedFixture;
import java.util.Objects;

/** Constructs privacy-safe pre-waiver findings from already selected fixtures. */
public final class SafeFindingFactory {
    private SafeFindingFactory() {}

    public static SafeFinding create(
            LoadedFixture fixture, String detectorId, int candidateStartUtf16Offset) {
        Objects.requireNonNull(fixture, "fixture is required");
        Objects.requireNonNull(detectorId, "detector ID is required");
        String message = messageFor(detectorId);
        String content = fixture.content();
        if (candidateStartUtf16Offset < 0
                || candidateStartUtf16Offset >= content.length()
                || splitsSurrogatePair(content, candidateStartUtf16Offset)) {
            throw new IllegalArgumentException("invalid candidate start");
        }

        int line = 1;
        int column = 1;
        int index = 0;
        while (index < candidateStartUtf16Offset) {
            char character = content.charAt(index);
            if (character == '\r') {
                line++;
                column = 1;
                if (index + 1 < candidateStartUtf16Offset
                        && content.charAt(index + 1) == '\n') {
                    index += 2;
                } else {
                    index++;
                }
            } else if (character == '\n') {
                line++;
                column = 1;
                index++;
            } else {
                column++;
                index += Character.charCount(content.codePointAt(index));
            }
        }

        String repositoryRelativePath = fixture.relativePath();
        String fingerprint =
                FingerprintV1.compute(detectorId, repositoryRelativePath, line, column);
        return new SafeFinding(
                detectorId,
                "error",
                repositoryRelativePath,
                line,
                column,
                fingerprint,
                message);
    }

    private static boolean splitsSurrogatePair(String content, int offset) {
        return offset > 0
                && Character.isHighSurrogate(content.charAt(offset - 1))
                && Character.isLowSurrogate(content.charAt(offset));
    }

    private static String messageFor(String detectorId) {
        return switch (detectorId) {
            case "email" -> "Potential email candidate";
            case "payment_card" -> "Potential payment-card candidate";
            case "iban" -> "Potential IBAN candidate";
            case "public_ipv4" -> "Potential public-IPv4 candidate";
            case "fr_phone" -> "Potential French-phone candidate";
            default -> throw new IllegalArgumentException("unsupported detector ID");
        };
    }
}
