package dev.fixtureguard.core.detector;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class PaymentCardDetectorPrivacyTest {
    @Test
    void candidateSurfaceContainsOnlyPrimitiveOffsets() {
        String canary = validValue(16);
        PaymentCardCandidate candidate = PaymentCardDetector.detect(canary).getFirst();
        RecordComponent[] components = PaymentCardCandidate.class.getRecordComponents();
        Field[] fields = PaymentCardCandidate.class.getDeclaredFields();

        assertTrue(components.length == 2);
        assertTrue("startInclusive".equals(components[0].getName()));
        assertTrue("endExclusive".equals(components[1].getName()));
        assertTrue(components[0].getType() == int.class);
        assertTrue(components[1].getType() == int.class);
        assertTrue(fields.length == 2);
        for (Field field : fields) {
            assertTrue(field.getType() == int.class);
            assertTrue(Modifier.isPrivate(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
            assertFalse(field.getType() == String.class);
            assertFalse(field.getType().isArray());
            assertFalse(field.getType() == Path.class);
        }
        for (Method method : PaymentCardCandidate.class.getDeclaredMethods()) {
            if (method.getReturnType() == String.class) {
                assertTrue("toString".equals(method.getName()));
                assertTrue(method.getParameterCount() == 0);
            } else {
                assertTrue(method.getReturnType().isPrimitive());
            }
        }
        assertFalse(candidate.toString().contains(canary));
        assertFalse(candidate.toString().contains(canary.substring(0, 8)));
        assertTrue(candidate.toString().startsWith("PaymentCardCandidate[startInclusive="));
    }

    @Test
    void detectorTypesExposeOnlyApprovedImmutableState() throws Exception {
        assertFalse(Modifier.isPublic(PaymentCardDetector.class.getModifiers()));
        assertFalse(Modifier.isPublic(PaymentCardCandidate.class.getModifiers()));
        assertFalse(Modifier.isPublic(SyntheticPaymentCards.class.getModifiers()));
        assertTrue(Modifier.isFinal(PaymentCardDetector.class.getModifiers()));
        assertTrue(Modifier.isFinal(PaymentCardCandidate.class.getModifiers()));
        assertTrue(Modifier.isFinal(SyntheticPaymentCards.class.getModifiers()));

        Field[] detectorFields = PaymentCardDetector.class.getDeclaredFields();
        assertTrue(detectorFields.length == 1);
        Field id = detectorFields[0];
        assertTrue("ID".equals(id.getName()));
        assertTrue(Modifier.isStatic(id.getModifiers()));
        assertTrue(Modifier.isFinal(id.getModifiers()));
        id.setAccessible(true);
        assertTrue("payment_card".equals(id.get(null)));

        Field[] referenceFields = SyntheticPaymentCards.class.getDeclaredFields();
        assertTrue(referenceFields.length == 12);
        for (Field field : referenceFields) {
            assertTrue(field.getName().startsWith("REFERENCE_"));
            assertTrue(field.getType() == String.class);
            assertTrue(Modifier.isPrivate(field.getModifiers()));
            assertTrue(Modifier.isStatic(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
        }
        Constructor<?>[] constructors = SyntheticPaymentCards.class.getDeclaredConstructors();
        assertTrue(constructors.length == 1);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        Method[] helperMethods = SyntheticPaymentCards.class.getDeclaredMethods();
        assertTrue(helperMethods.length == 2);
        for (Method method : helperMethods) {
            assertTrue(Modifier.isStatic(method.getModifiers()));
            assertFalse(Modifier.isPublic(method.getModifiers()));
            assertFalse(Modifier.isProtected(method.getModifiers()));
            assertTrue(method.getReturnType() == boolean.class);
            assertFalse(method.getReturnType() == String.class);
            assertFalse(method.getReturnType().isArray());
            assertFalse(List.class.isAssignableFrom(method.getReturnType()));
            for (Class<?> parameterType : method.getParameterTypes()) {
                assertTrue(parameterType == String.class || parameterType.isPrimitive());
            }
        }
    }

    @Test
    void executionEmitsNothingAndRetainsNoContentReference() throws Exception {
        String canary = validValue(16);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        List<PaymentCardCandidate> candidates;

        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            candidates = PaymentCardDetector.detect(canary);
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
        String canary = validValue(16);

        NullPointerException exception =
                assertThrows(NullPointerException.class, () -> PaymentCardDetector.detect(null));

        assertTrue("content".equals(exception.getMessage()));
        assertFalse(exception.toString().contains(canary));
        assertFalse(exception.toString().contains(canary.substring(0, 8)));
        assertTrue(exception.getCause() == null);
        assertTrue(exception.getSuppressed().length == 0);
    }

    private static String validValue(int length) {
        StringBuilder body = new StringBuilder(length - 1);
        for (int index = 0; index < length - 1; index++) {
            body.append((char) ('0' + (index == 0 ? 8 : (index * 7 + 3) % 10)));
        }

        int sum = 0;
        int fullLength = body.length() + 1;
        for (int index = 0; index < body.length(); index++) {
            int digit = body.charAt(index) - '0';
            if (((fullLength - 1 - index) & 1) == 1) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
        }
        return body + String.valueOf((char) ('0' + (10 - sum % 10) % 10));
    }
}
