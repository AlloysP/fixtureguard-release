package dev.fixtureguard.cli;

import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

final class RawValueLeakageTestSupport {
    static final String FAILURE_CATEGORY =
            "fixtureguard.test.privacy.v1 category=prohibited-input-leakage";

    private RawValueLeakageTestSupport() {}

    static String runtimeMarker() {
        return String.join(
                "-",
                "runtime",
                "privacy",
                "evidence",
                Integer.toString(126 * 37));
    }

    static void assertAbsent(String prohibited, Object... surfaces) {
        if (prohibited == null || prohibited.isEmpty() || surfaces == null) {
            throw categoryFailure();
        }
        byte[] prohibitedBytes = prohibited.getBytes(StandardCharsets.UTF_8);
        IdentityHashMap<Object, Boolean> observed = new IdentityHashMap<>();
        try {
            for (Object surface : surfaces) {
                inspect(prohibited, prohibitedBytes, surface, observed);
            }
        } catch (AssertionError failure) {
            if (FAILURE_CATEGORY.equals(failure.getMessage())
                    && failure.getCause() == null
                    && failure.getSuppressed().length == 0) {
                throw failure;
            }
            throw categoryFailure();
        } catch (RuntimeException failure) {
            throw categoryFailure();
        }
    }

    static AssertionError categoryFailure() {
        AssertionError failure = new AssertionError(FAILURE_CATEGORY);
        failure.setStackTrace(new StackTraceElement[0]);
        return failure;
    }

    private static void inspect(
            String prohibited,
            byte[] prohibitedBytes,
            Object surface,
            IdentityHashMap<Object, Boolean> observed) {
        if (surface == null) {
            return;
        }
        if (surface instanceof byte[] bytes) {
            if (contains(bytes, prohibitedBytes)) {
                throw categoryFailure();
            }
            return;
        }
        if (surface instanceof CharSequence text) {
            if (text.toString().contains(prohibited)) {
                throw categoryFailure();
            }
            return;
        }
        if (observed.put(surface, Boolean.TRUE) != null) {
            return;
        }
        if (surface instanceof Throwable failure) {
            inspect(prohibited, prohibitedBytes, failure.getMessage(), observed);
            inspect(prohibited, prohibitedBytes, failure.getLocalizedMessage(), observed);
            inspect(prohibited, prohibitedBytes, failure.toString(), observed);
            for (StackTraceElement element : failure.getStackTrace()) {
                inspect(prohibited, prohibitedBytes, element.toString(), observed);
            }
            inspect(prohibited, prohibitedBytes, failure.getCause(), observed);
            for (Throwable suppressed : failure.getSuppressed()) {
                inspect(prohibited, prohibitedBytes, suppressed, observed);
            }
            return;
        }
        if (surface instanceof Optional<?> optional) {
            if (optional.isPresent()) {
                inspect(prohibited, prohibitedBytes, optional.orElseThrow(), observed);
            }
            return;
        }
        if (surface instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                inspect(prohibited, prohibitedBytes, entry.getKey(), observed);
                inspect(prohibited, prohibitedBytes, entry.getValue(), observed);
            }
            return;
        }
        if (surface instanceof Iterable<?> iterable) {
            for (Object element : iterable) {
                inspect(prohibited, prohibitedBytes, element, observed);
            }
            return;
        }
        if (surface instanceof Object[] array) {
            for (Object element : array) {
                inspect(prohibited, prohibitedBytes, element, observed);
            }
            return;
        }
        inspect(prohibited, prohibitedBytes, surface.toString(), observed);
    }

    private static boolean contains(byte[] bytes, byte[] prohibited) {
        if (prohibited.length > bytes.length) {
            return false;
        }
        int finalStart = bytes.length - prohibited.length;
        for (int start = 0; start <= finalStart; start++) {
            int offset = 0;
            while (offset < prohibited.length
                    && bytes[start + offset] == prohibited[offset]) {
                offset++;
            }
            if (offset == prohibited.length) {
                return true;
            }
        }
        return false;
    }
}
