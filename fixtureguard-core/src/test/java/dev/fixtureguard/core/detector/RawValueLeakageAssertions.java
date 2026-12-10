package dev.fixtureguard.core.detector;

import java.lang.reflect.Array;
import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Test-only absence checks whose failure surface is always category-only. */
final class RawValueLeakageAssertions {
    static final String FAILURE_CATEGORY = "raw-value-leakage";

    private RawValueLeakageAssertions() {}

    static void assertAbsent(List<String> prohibitedValues, Object... surfaces) {
        try {
            if (prohibitedValues == null || surfaces == null) {
                throw failure();
            }
            for (String prohibited : prohibitedValues) {
                if (prohibited == null || prohibited.isEmpty()) {
                    throw failure();
                }
            }

            IdentityHashMap<Object, Boolean> visited = new IdentityHashMap<>();
            for (Object surface : surfaces) {
                inspect(prohibitedValues, surface, visited);
            }
        } catch (AssertionError ignored) {
            throw failure();
        } catch (Error fatal) {
            throw fatal;
        } catch (Throwable ignored) {
            throw failure();
        }
    }

    private static void inspect(
            List<String> prohibitedValues,
            Object surface,
            IdentityHashMap<Object, Boolean> visited) {
        if (surface == null) {
            return;
        }
        if (surface instanceof String value) {
            inspectString(prohibitedValues, value);
            return;
        }
        if (surface instanceof CharSequence value) {
            inspectString(prohibitedValues, value.toString());
            return;
        }
        if (surface instanceof byte[] value) {
            inspectBytes(prohibitedValues, value);
            return;
        }
        if (surface instanceof char[] value) {
            inspectString(prohibitedValues, new String(value));
            return;
        }
        if (visited.put(surface, Boolean.TRUE) != null) {
            return;
        }
        if (surface instanceof Throwable failure) {
            inspect(prohibitedValues, failure.getMessage(), visited);
            inspect(prohibitedValues, failure.getLocalizedMessage(), visited);
            inspect(prohibitedValues, failure.toString(), visited);
            inspect(prohibitedValues, failure.getStackTrace(), visited);
            inspect(prohibitedValues, failure.getCause(), visited);
            inspect(prohibitedValues, failure.getSuppressed(), visited);
            return;
        }
        if (surface instanceof StackTraceElement frame) {
            inspectString(prohibitedValues, frame.toString());
            return;
        }
        if (surface instanceof Optional<?> optional) {
            optional.ifPresent(value -> inspect(prohibitedValues, value, visited));
            return;
        }
        if (surface instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                inspect(prohibitedValues, entry.getKey(), visited);
                inspect(prohibitedValues, entry.getValue(), visited);
            }
            return;
        }
        if (surface instanceof Iterable<?> iterable) {
            for (Object value : iterable) {
                inspect(prohibitedValues, value, visited);
            }
            return;
        }
        if (surface.getClass().isArray()) {
            int length = Array.getLength(surface);
            for (int index = 0; index < length; index++) {
                inspect(prohibitedValues, Array.get(surface, index), visited);
            }
            return;
        }
        inspectString(prohibitedValues, surface.toString());
    }

    private static void inspectString(List<String> prohibitedValues, String surface) {
        for (String prohibited : prohibitedValues) {
            if (surface.contains(prohibited)) {
                throw failure();
            }
        }
    }

    private static void inspectBytes(List<String> prohibitedValues, byte[] surface) {
        for (String prohibited : prohibitedValues) {
            byte[] needle = prohibited.getBytes(StandardCharsets.UTF_8);
            if (contains(surface, needle)) {
                throw failure();
            }
        }
    }

    private static boolean contains(byte[] surface, byte[] needle) {
        if (needle.length > surface.length) {
            return false;
        }
        int finalStart = surface.length - needle.length;
        for (int start = 0; start <= finalStart; start++) {
            int offset = 0;
            while (offset < needle.length && surface[start + offset] == needle[offset]) {
                offset++;
            }
            if (offset == needle.length) {
                return true;
            }
        }
        return false;
    }

    private static AssertionError failure() {
        return new AssertionError(FAILURE_CATEGORY);
    }
}
