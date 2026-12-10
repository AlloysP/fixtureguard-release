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
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class IbanDetectorPrivacyTest {
    @Test
    void candidateSurfaceContainsOnlyPrimitiveOffsets() throws Exception {
        String canary = validValue(22);
        IbanCandidate candidate = IbanDetector.detect(canary).getFirst();
        RecordComponent[] components = IbanCandidate.class.getRecordComponents();
        Field[] fields = IbanCandidate.class.getDeclaredFields();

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
        Constructor<?>[] constructors = IbanCandidate.class.getDeclaredConstructors();
        assertTrue(constructors.length == 1);
        assertPackagePrivate(constructors[0].getModifiers());
        assertTrue(
                Arrays.equals(
                        constructors[0].getParameterTypes(),
                        new Class<?>[] {int.class, int.class}));

        Method[] methods = IbanCandidate.class.getDeclaredMethods();
        assertTrue(methods.length == 5);
        assertMethod("toString", String.class);
        assertMethod("hashCode", int.class);
        assertMethod("equals", boolean.class, Object.class);
        assertMethod("startInclusive", int.class);
        assertMethod("endExclusive", int.class);
        assertFalse(candidate.toString().contains(canary));
        assertFalse(candidate.toString().contains(canary.substring(0, 8)));
        assertTrue(candidate.toString().startsWith("IbanCandidate[startInclusive="));
    }

    @Test
    void detectorAndChecksumHelperExposeOnlyApprovedState() throws Exception {
        assertFalse(Modifier.isPublic(IbanDetector.class.getModifiers()));
        assertFalse(Modifier.isPublic(IbanCandidate.class.getModifiers()));
        assertFalse(Modifier.isPublic(IbanMod97.class.getModifiers()));
        assertTrue(Modifier.isFinal(IbanDetector.class.getModifiers()));
        assertTrue(Modifier.isFinal(IbanCandidate.class.getModifiers()));
        assertTrue(Modifier.isFinal(IbanMod97.class.getModifiers()));

        Constructor<?>[] detectorConstructors = IbanDetector.class.getDeclaredConstructors();
        assertTrue(detectorConstructors.length == 1);
        assertTrue(Modifier.isPrivate(detectorConstructors[0].getModifiers()));
        assertTrue(detectorConstructors[0].getParameterCount() == 0);

        Field[] detectorFields = IbanDetector.class.getDeclaredFields();
        assertTrue(detectorFields.length == 1);
        Field id = detectorFields[0];
        assertTrue("ID".equals(id.getName()));
        assertTrue(id.getType() == String.class);
        assertTrue(Modifier.isStatic(id.getModifiers()));
        assertTrue(Modifier.isFinal(id.getModifiers()));
        assertPackagePrivate(id.getModifiers());
        id.setAccessible(true);
        assertTrue("iban".equals(id.get(null)));

        int detectorEntryPoints = 0;
        for (Method method : IbanDetector.class.getDeclaredMethods()) {
            assertTrue(Modifier.isStatic(method.getModifiers()));
            if ("detect".equals(method.getName())) {
                detectorEntryPoints++;
                assertPackagePrivate(method.getModifiers());
                assertTrue(method.getReturnType() == List.class);
                assertTrue(
                        Arrays.equals(
                                method.getParameterTypes(), new Class<?>[] {String.class}));
            } else {
                assertTrue(Modifier.isPrivate(method.getModifiers()));
                assertTrue(method.getReturnType().isPrimitive());
            }
        }
        assertTrue(detectorEntryPoints == 1);

        assertTrue(IbanMod97.class.getDeclaredFields().length == 0);
        Constructor<?>[] constructors = IbanMod97.class.getDeclaredConstructors();
        assertTrue(constructors.length == 1);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertTrue(constructors[0].getParameterCount() == 0);

        int checksumEntryPoints = 0;
        for (Method method : IbanMod97.class.getDeclaredMethods()) {
            assertTrue(Modifier.isStatic(method.getModifiers()));
            if ("isValid".equals(method.getName())) {
                checksumEntryPoints++;
                assertPackagePrivate(method.getModifiers());
                assertTrue(method.getReturnType() == boolean.class);
                assertTrue(
                        Arrays.equals(
                                method.getParameterTypes(),
                                new Class<?>[] {String.class, int.class, int.class}));
            } else {
                assertTrue(Modifier.isPrivate(method.getModifiers()));
            }
            assertTrue(method.getReturnType().isPrimitive());
            assertFalse(method.getReturnType() == String.class);
            assertFalse(method.getReturnType().isArray());
            assertFalse(List.class.isAssignableFrom(method.getReturnType()));
            for (Class<?> parameterType : method.getParameterTypes()) {
                assertTrue(parameterType == String.class || parameterType.isPrimitive());
            }
        }
        assertTrue(checksumEntryPoints == 1);
    }

    @Test
    void executionEmitsNothingAndRetainsNoContentReference() throws Exception {
        String canary = validValue(22);
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        List<IbanCandidate> candidates;

        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            candidates = IbanDetector.detect(canary);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertTrue(candidates.size() == 1);
        for (Field field : candidates.getFirst().getClass().getDeclaredFields()) {
            assertTrue(field.getType().isPrimitive());
        }
        assertTrue(IbanDetector.class.getDeclaredFields().length == 1);
        assertTrue(IbanMod97.class.getDeclaredFields().length == 0);
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
        assertFalse(candidates.getFirst().toString().contains(canary));
        assertFalse(candidates.getFirst().toString().contains(canary.substring(0, 8)));
    }

    @Test
    void nullInputFailureIsFixedAndPrivacySafe() {
        String canary = validValue(22);

        NullPointerException first =
                assertThrows(NullPointerException.class, () -> IbanDetector.detect(null));
        NullPointerException second =
                assertThrows(NullPointerException.class, () -> IbanDetector.detect(null));

        assertTrue("content".equals(first.getMessage()));
        assertTrue(first.getMessage().equals(second.getMessage()));
        assertFalse(first.toString().contains(canary));
        assertFalse(first.toString().contains(canary.substring(0, 8)));
        assertTrue(first.getCause() == null);
        assertTrue(first.getSuppressed().length == 0);
        assertTrue(second.getCause() == null);
        assertTrue(second.getSuppressed().length == 0);
    }

    private static String validValue(int length) {
        String prefix = "QX";
        StringBuilder bban = new StringBuilder(length - 4);
        for (int index = 0; index < length - 4; index++) {
            if ((index & 1) == 0) {
                bban.append((char) ('A' + Math.floorMod(index * 5 + 7, 26)));
            } else {
                bban.append((char) ('0' + Math.floorMod(index * 3 + 2, 10)));
            }
        }

        String placeholder = prefix + "00" + bban;
        int checkDigits = 98 - referenceRemainder(placeholder);
        String candidate = prefix
                + (char) ('0' + checkDigits / 10)
                + (char) ('0' + checkDigits % 10)
                + bban;
        assertTrue(referenceRemainder(candidate) == 1);
        return candidate;
    }

    private static int referenceRemainder(String value) {
        String rotated = value.substring(4) + value.substring(0, 4);
        StringBuilder decimal = new StringBuilder(rotated.length() * 2);
        for (int index = 0; index < rotated.length(); index++) {
            char character = rotated.charAt(index);
            if (character >= '0' && character <= '9') {
                decimal.append(character);
            } else {
                decimal.append(character - 'A' + 10);
            }
        }

        int remainder = 0;
        for (int index = 0; index < decimal.length(); index++) {
            remainder = (remainder * 10 + decimal.charAt(index) - '0') % 97;
        }
        return remainder;
    }

    private static void assertMethod(
            String name, Class<?> returnType, Class<?>... parameterTypes) throws Exception {
        Method method = IbanCandidate.class.getDeclaredMethod(name, parameterTypes);
        assertTrue(method.getReturnType() == returnType);
    }

    private static void assertPackagePrivate(int modifiers) {
        assertFalse(Modifier.isPublic(modifiers));
        assertFalse(Modifier.isProtected(modifiers));
        assertFalse(Modifier.isPrivate(modifiers));
    }
}
