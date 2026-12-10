package dev.fixtureguard.core.finding;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

final class FingerprintV1 {
    private FingerprintV1() {}

    static String compute(
            String detectorId, String repositoryRelativePath, int line, int column) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw algorithmUnavailable();
        }

        digest.update((byte) 0x01);
        updateLengthPrefixed(digest, detectorId);
        updateLengthPrefixed(digest, repositoryRelativePath);
        updateBigEndianInt(digest, line);
        updateBigEndianInt(digest, column);
        return "fgfp1:" + lowercaseHex(digest.digest());
    }

    static IllegalStateException algorithmUnavailable() {
        return new IllegalStateException("fingerprint algorithm unavailable");
    }

    private static void updateLengthPrefixed(MessageDigest digest, String value) {
        byte[] utf8 = value.getBytes(StandardCharsets.UTF_8);
        updateBigEndianInt(digest, utf8.length);
        digest.update(utf8);
    }

    private static void updateBigEndianInt(MessageDigest digest, int value) {
        digest.update((byte) (value >>> 24));
        digest.update((byte) (value >>> 16));
        digest.update((byte) (value >>> 8));
        digest.update((byte) value);
    }

    private static String lowercaseHex(byte[] bytes) {
        char[] encoded = new char[bytes.length * 2];
        int index = 0;
        for (byte value : bytes) {
            int unsigned = value & 0xff;
            encoded[index++] = Character.forDigit(unsigned >>> 4, 16);
            encoded[index++] = Character.forDigit(unsigned & 0x0f, 16);
        }
        return new String(encoded);
    }
}
