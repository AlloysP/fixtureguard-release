package dev.fixtureguard.maven;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.lang.reflect.Array;
import java.nio.CharBuffer;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** Category-only assertions for prohibited runtime values on Maven evidence surfaces. */
public final class RawValueLeakageAssertions {
    public static final String FAILURE_CATEGORY =
            "FixtureGuard privacy evidence detected prohibited data";

    private RawValueLeakageAssertions() {}

    public static String commonMarker() {
        return String.join(
                "-", "runtime", "privacy", "evidence", Integer.toString(126 * 37));
    }

    public static byte[] commonMarkerBytes() {
        return commonMarker().getBytes(UTF_8);
    }

    public static void assertAbsent(String prohibited, Object... surfaces) {
        byte[] prohibitedBytes = null;
        try {
            if (prohibited == null || prohibited.isEmpty()) {
                fail();
            }
            prohibitedBytes = prohibited.getBytes(UTF_8);
            assertAbsent(prohibited, prohibitedBytes, surfaces);
        } catch (AssertionError failure) {
            fail();
        } catch (Error fatal) {
            throw fatal;
        } catch (Throwable failure) {
            fail();
        } finally {
            if (prohibitedBytes != null) {
                java.util.Arrays.fill(prohibitedBytes, (byte) 0);
            }
        }
    }

    public static void assertAbsent(byte[] prohibited, byte[] surface) {
        try {
            if (prohibited == null || prohibited.length == 0 || surface == null) {
                fail();
            }
            if (contains(surface, prohibited)) {
                fail();
            }
        } catch (AssertionError failure) {
            fail();
        } catch (Error fatal) {
            throw fatal;
        } catch (Throwable failure) {
            fail();
        }
    }

    private static void assertAbsent(
            String prohibited, byte[] prohibitedBytes, Object... surfaces) {
        if (surfaces == null) {
            fail();
        }
        Set<Object> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Object surface : surfaces) {
            inspect(prohibited, prohibitedBytes, surface, visited);
        }
    }

    private static void inspect(
            String prohibited,
            byte[] prohibitedBytes,
            Object surface,
            Set<Object> visited) {
        if (surface == null) {
            return;
        }
        if (surface instanceof String string) {
            if (string.contains(prohibited)) {
                fail();
            }
            return;
        }
        if (surface instanceof CharSequence sequence) {
            if (sequence.toString().contains(prohibited)) {
                fail();
            }
            return;
        }
        if (surface instanceof char[] characters) {
            if (CharBuffer.wrap(characters).toString().contains(prohibited)) {
                fail();
            }
            return;
        }
        if (surface instanceof byte[] bytes) {
            if (contains(bytes, prohibitedBytes)) {
                fail();
            }
            return;
        }
        if (!visited.add(surface)) {
            return;
        }
        if (surface instanceof Throwable failure) {
            inspect(prohibited, prohibitedBytes, failure.getMessage(), visited);
            inspect(prohibited, prohibitedBytes, failure.getLocalizedMessage(), visited);
            inspect(prohibited, prohibitedBytes, failure.toString(), visited);
            inspect(prohibited, prohibitedBytes, failure.getCause(), visited);
            inspect(prohibited, prohibitedBytes, failure.getSuppressed(), visited);
            inspect(prohibited, prohibitedBytes, failure.getStackTrace(), visited);
            return;
        }
        if (surface instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                inspect(prohibited, prohibitedBytes, entry.getKey(), visited);
                inspect(prohibited, prohibitedBytes, entry.getValue(), visited);
            }
            return;
        }
        if (surface instanceof Iterable<?> iterable) {
            for (Object member : iterable) {
                inspect(prohibited, prohibitedBytes, member, visited);
            }
            return;
        }
        if (surface.getClass().isArray()) {
            for (int index = 0; index < Array.getLength(surface); index++) {
                inspect(prohibited, prohibitedBytes, Array.get(surface, index), visited);
            }
            return;
        }
        inspect(prohibited, prohibitedBytes, surface.toString(), visited);
    }

    private static boolean contains(byte[] surface, byte[] prohibited) {
        if (surface.length < prohibited.length) {
            return false;
        }
        int finalStart = surface.length - prohibited.length;
        for (int start = 0; start <= finalStart; start++) {
            int offset = 0;
            while (offset < prohibited.length
                    && surface[start + offset] == prohibited[offset]) {
                offset++;
            }
            if (offset == prohibited.length) {
                return true;
            }
        }
        return false;
    }

    private static void fail() {
        throw new AssertionError(FAILURE_CATEGORY);
    }
}
