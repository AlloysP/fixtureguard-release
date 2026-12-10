package dev.fixtureguard.core.waiver;

import java.time.DateTimeException;
import java.time.LocalDate;

/** Validated exact-fingerprint waiver metadata for bounded core evaluation. */
public final class ExactFingerprintWaiver {
    private final String fingerprint;
    private final LocalDate expiry;

    private ExactFingerprintWaiver(String fingerprint, LocalDate expiry) {
        this.fingerprint = fingerprint;
        this.expiry = expiry;
    }

    public static ExactFingerprintWaiver create(
            String fingerprint, String reason, String expiry) {
        validateFingerprint(fingerprint);
        validateReason(reason);
        return new ExactFingerprintWaiver(fingerprint, parseExpiry(expiry));
    }

    String fingerprint() {
        return fingerprint;
    }

    LocalDate expiry() {
        return expiry;
    }

    private static void validateFingerprint(String fingerprint) {
        if (fingerprint == null) {
            throw new NullPointerException("waiver fingerprint is required");
        }
        if (fingerprint.length() != 70 || !fingerprint.startsWith("fgfp1:")) {
            throw new IllegalArgumentException("invalid waiver fingerprint");
        }
        for (int index = 6; index < fingerprint.length(); index++) {
            char character = fingerprint.charAt(index);
            if (!((character >= '0' && character <= '9')
                    || (character >= 'a' && character <= 'f'))) {
                throw new IllegalArgumentException("invalid waiver fingerprint");
            }
        }
    }

    private static void validateReason(String reason) {
        if (reason == null) {
            throw new NullPointerException("waiver reason is required");
        }
        if (reason.isBlank()) {
            throw new IllegalArgumentException("invalid waiver reason");
        }
    }

    private static LocalDate parseExpiry(String expiry) {
        if (expiry == null) {
            throw new NullPointerException("waiver expiry is required");
        }
        if (!hasCanonicalDateShape(expiry)) {
            throw new IllegalArgumentException("invalid waiver expiry");
        }
        try {
            return LocalDate.parse(expiry);
        } catch (DateTimeException exception) {
            throw new IllegalArgumentException("invalid waiver expiry");
        }
    }

    private static boolean hasCanonicalDateShape(String expiry) {
        if (expiry.length() != 10 || expiry.charAt(4) != '-' || expiry.charAt(7) != '-') {
            return false;
        }
        for (int index = 0; index < expiry.length(); index++) {
            if (index == 4 || index == 7) {
                continue;
            }
            char character = expiry.charAt(index);
            if (character < '0' || character > '9') {
                return false;
            }
        }
        return true;
    }
}
