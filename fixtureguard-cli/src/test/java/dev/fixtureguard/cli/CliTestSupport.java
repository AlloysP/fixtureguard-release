package dev.fixtureguard.cli;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

final class CliTestSupport {
    private CliTestSupport() {}

    static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    static void assertFalse(boolean condition, String message) {
        assertTrue(!condition, message);
    }

    static void assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(
                    message + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    static void assertSame(Object expected, Object actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message);
        }
    }

    static void assertNotSame(Object first, Object second, String message) {
        if (first == second) {
            throw new AssertionError(message);
        }
    }

    static void assertBytes(String expected, byte[] actual, String message) {
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        if (!Arrays.equals(expectedBytes, actual)) {
            throw new AssertionError(message);
        }
    }

    static void assertArrayEquals(byte[] expected, byte[] actual, String message) {
        if (!Arrays.equals(expected, actual)) {
            throw new AssertionError(message);
        }
    }

    static <T extends Throwable> T assertThrows(
            Class<T> expectedType, ThrowingRunnable operation, String message) {
        try {
            operation.run();
        } catch (Throwable failure) {
            if (expectedType.isInstance(failure)) {
                return expectedType.cast(failure);
            }
            throw new AssertionError(message + " (unexpected failure type)", failure);
        }
        throw new AssertionError(message + " (no failure)");
    }

    @FunctionalInterface
    interface ThrowingRunnable {
        void run() throws Throwable;
    }
}
