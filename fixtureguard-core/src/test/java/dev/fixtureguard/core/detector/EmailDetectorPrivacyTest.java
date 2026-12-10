package dev.fixtureguard.core.detector;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class EmailDetectorPrivacyTest {
    @Test
    void candidateSurfaceContainsOnlyPrimitiveOffsets() {
        String canary = "controlled-canary-marigold-418";
        String content = canary + "@fixture.dev";

        EmailCandidate candidate = EmailDetector.detect(content).getFirst();
        RecordComponent[] components = EmailCandidate.class.getRecordComponents();
        Field[] fields = EmailCandidate.class.getDeclaredFields();

        assertTrue(components.length == 2);
        assertTrue("startInclusive".equals(components[0].getName()));
        assertTrue("endExclusive".equals(components[1].getName()));
        assertTrue(components[0].getType() == int.class);
        assertTrue(components[1].getType() == int.class);
        assertTrue(fields.length == 2);
        for (Field field : fields) {
            assertTrue(field.getType() == int.class);
            assertFalse(field.getType() == String.class);
            assertFalse(field.getType().isArray());
            assertFalse(field.getType() == Path.class);
        }
        for (Method method : EmailCandidate.class.getDeclaredMethods()) {
            if (method.getReturnType() == String.class) {
                assertTrue("toString".equals(method.getName()));
                assertTrue(method.getParameterCount() == 0);
            }
        }
        assertFalse(candidate.toString().contains(canary));
        assertFalse(candidate.toString().contains(canary.substring(0, 8)));
        assertTrue(candidate.toString().startsWith("EmailCandidate[startInclusive="));
    }

    @Test
    void detectorTypesExposeNoPublicOrRetainedMatchState() throws Exception {
        assertFalse(Modifier.isPublic(EmailDetector.class.getModifiers()));
        assertFalse(Modifier.isPublic(EmailCandidate.class.getModifiers()));
        assertFalse(Modifier.isPublic(ReservedEmailDomains.class.getModifiers()));

        Field[] detectorFields = EmailDetector.class.getDeclaredFields();
        assertTrue(detectorFields.length == 1);
        Field id = detectorFields[0];
        assertTrue("ID".equals(id.getName()));
        assertTrue(Modifier.isStatic(id.getModifiers()));
        assertTrue(Modifier.isFinal(id.getModifiers()));
        id.setAccessible(true);
        assertTrue("email".equals(id.get(null)));
        assertTrue(ReservedEmailDomains.class.getDeclaredFields().length == 0);
    }

    @Test
    void executionEmitsNothingAndRetainsNoContentReference() throws Exception {
        String canary = "controlled-canary-cobalt-926";
        String content = canary + "@fixture.dev";
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        List<EmailCandidate> candidates;

        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            candidates = EmailDetector.detect(content);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertTrue(candidates.size() == 1);
        for (Field field : candidates.getFirst().getClass().getDeclaredFields()) {
            assertTrue(field.getType().isPrimitive());
        }
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
        assertFalse(candidates.getFirst().toString().contains(canary));
    }

    @Test
    void nullInputFailureIsFixedAndPrivacySafe() {
        String canary = "controlled-canary-saffron-205";

        NullPointerException exception =
                assertThrows(NullPointerException.class, () -> EmailDetector.detect(null));

        assertTrue("content".equals(exception.getMessage()));
        assertFalse(exception.toString().contains(canary));
        assertFalse(exception.toString().contains("fixture.dev"));
        assertTrue(exception.getCause() == null);
        assertTrue(exception.getSuppressed().length == 0);
    }
}
