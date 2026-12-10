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

class FrenchPhoneDetectorPrivacyTest {
    @Test
    void candidateSurfaceContainsOnlyPrimitiveOffsets() throws Exception {
        String canary = groupedNational(' ');
        String normalized = national();
        FrenchPhoneCandidate candidate = FrenchPhoneDetector.detect(canary).getFirst();
        RecordComponent[] components = FrenchPhoneCandidate.class.getRecordComponents();
        Field[] fields = FrenchPhoneCandidate.class.getDeclaredFields();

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

        Constructor<?>[] constructors = FrenchPhoneCandidate.class.getDeclaredConstructors();
        assertTrue(constructors.length == 1);
        assertPackagePrivate(constructors[0].getModifiers());
        assertTrue(
                Arrays.equals(
                        constructors[0].getParameterTypes(),
                        new Class<?>[] {int.class, int.class}));

        Method[] methods = FrenchPhoneCandidate.class.getDeclaredMethods();
        assertTrue(methods.length == 5);
        assertMethod("toString", String.class);
        assertMethod("hashCode", int.class);
        assertMethod("equals", boolean.class, Object.class);
        assertMethod("startInclusive", int.class);
        assertMethod("endExclusive", int.class);
        assertFalse(candidate.toString().contains(canary));
        assertFalse(candidate.toString().contains(normalized));
        assertFalse(candidate.toString().contains(canary.substring(0, 6)));
        assertTrue(candidate.toString().startsWith("FrenchPhoneCandidate[startInclusive="));
    }

    @Test
    void detectorExposesOnlyStableIdAndPrimitiveHelpers() throws Exception {
        assertFalse(Modifier.isPublic(FrenchPhoneDetector.class.getModifiers()));
        assertTrue(Modifier.isFinal(FrenchPhoneDetector.class.getModifiers()));

        Constructor<?>[] constructors = FrenchPhoneDetector.class.getDeclaredConstructors();
        assertTrue(constructors.length == 1);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertTrue(constructors[0].getParameterCount() == 0);

        Field[] fields = FrenchPhoneDetector.class.getDeclaredFields();
        assertTrue(fields.length == 1);
        Field id = fields[0];
        assertTrue("ID".equals(id.getName()));
        assertTrue(id.getType() == String.class);
        assertTrue(Modifier.isStatic(id.getModifiers()));
        assertTrue(Modifier.isFinal(id.getModifiers()));
        assertPackagePrivate(id.getModifiers());
        id.setAccessible(true);
        assertTrue("fr_phone".equals(id.get(null)));

        int entryPoints = 0;
        for (Method method : FrenchPhoneDetector.class.getDeclaredMethods()) {
            assertTrue(Modifier.isStatic(method.getModifiers()));
            if ("detect".equals(method.getName())) {
                entryPoints++;
                assertPackagePrivate(method.getModifiers());
                assertTrue(method.getReturnType() == List.class);
                assertTrue(
                        Arrays.equals(
                                method.getParameterTypes(), new Class<?>[] {String.class}));
            } else {
                assertTrue(Modifier.isPrivate(method.getModifiers()));
                assertTrue(method.getReturnType().isPrimitive());
                for (Class<?> parameterType : method.getParameterTypes()) {
                    assertTrue(parameterType == String.class || parameterType.isPrimitive());
                }
            }
        }
        assertTrue(entryPoints == 1);
    }

    @Test
    void numberPlanContainsNoReferenceOrMutableState() throws Exception {
        assertFalse(Modifier.isPublic(FrenchPhoneNumberPlan.class.getModifiers()));
        assertTrue(Modifier.isFinal(FrenchPhoneNumberPlan.class.getModifiers()));

        Constructor<?>[] constructors =
                FrenchPhoneNumberPlan.class.getDeclaredConstructors();
        assertTrue(constructors.length == 1);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertTrue(constructors[0].getParameterCount() == 0);

        Field[] fields = FrenchPhoneNumberPlan.class.getDeclaredFields();
        for (Field field : fields) {
            assertTrue(field.getType().isPrimitive());
            assertTrue(Modifier.isPrivate(field.getModifiers()));
            assertTrue(Modifier.isStatic(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
            assertFalse(field.getType() == String.class);
            assertFalse(field.getType().isArray());
        }

        int entryPoints = 0;
        for (Method method : FrenchPhoneNumberPlan.class.getDeclaredMethods()) {
            assertTrue(Modifier.isStatic(method.getModifiers()));
            assertTrue(method.getReturnType().isPrimitive());
            assertTrue(Arrays.stream(method.getParameterTypes()).allMatch(Class::isPrimitive));
            if ("isEligible".equals(method.getName())) {
                entryPoints++;
                assertPackagePrivate(method.getModifiers());
                assertTrue(
                        Arrays.equals(
                                method.getParameterTypes(),
                                new Class<?>[] {int.class, int.class}));
            } else {
                assertTrue(Modifier.isPrivate(method.getModifiers()));
            }
        }
        assertTrue(entryPoints == 1);
    }

    @Test
    void executionEmitsNothingAndRetainsNoContentReference() throws Exception {
        String canary = groupedNational('-');
        String normalized = national();
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        List<FrenchPhoneCandidate> candidates;

        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            candidates = FrenchPhoneDetector.detect(canary);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertTrue(candidates.size() == 1);
        for (Field field : candidates.getFirst().getClass().getDeclaredFields()) {
            assertTrue(field.getType().isPrimitive());
        }
        assertTrue(FrenchPhoneDetector.class.getDeclaredFields().length == 1);
        for (Field field : FrenchPhoneNumberPlan.class.getDeclaredFields()) {
            assertTrue(field.getType().isPrimitive());
        }
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
        assertFalse(candidates.getFirst().toString().contains(canary));
        assertFalse(candidates.getFirst().toString().contains(normalized));
        assertFalse(candidates.getFirst().toString().contains(canary.substring(0, 6)));
    }

    @Test
    void nullInputFailureIsFixedAndPrivacySafe() {
        String canary = groupedNational('.');

        NullPointerException first =
                assertThrows(
                        NullPointerException.class,
                        () -> FrenchPhoneDetector.detect(null));
        NullPointerException second =
                assertThrows(
                        NullPointerException.class,
                        () -> FrenchPhoneDetector.detect(null));

        assertTrue("content".equals(first.getMessage()));
        assertTrue(first.getMessage().equals(second.getMessage()));
        assertFalse(first.toString().contains(canary));
        assertFalse(first.toString().contains(canary.substring(0, 6)));
        assertTrue(first.getCause() == null);
        assertTrue(first.getSuppressed().length == 0);
        assertTrue(second.getCause() == null);
        assertTrue(second.getSuppressed().length == 0);
    }

    private static String national() {
        return digits(0, 1, 2, 4, 5, 6, 7, 8, 9, 1);
    }

    private static String groupedNational(char separator) {
        String value = national();
        return value.substring(0, 2)
                + separator
                + value.substring(2, 4)
                + separator
                + value.substring(4, 6)
                + separator
                + value.substring(6, 8)
                + separator
                + value.substring(8);
    }

    private static String digits(int... digits) {
        StringBuilder value = new StringBuilder();
        for (int digit : digits) {
            value.append((char) ('0' + digit));
        }
        return value.toString();
    }

    private static void assertMethod(
            String name, Class<?> returnType, Class<?>... parameterTypes) throws Exception {
        Method method = FrenchPhoneCandidate.class.getDeclaredMethod(name, parameterTypes);
        assertTrue(method.getReturnType() == returnType);
    }

    private static void assertPackagePrivate(int modifiers) {
        assertFalse(Modifier.isPublic(modifiers));
        assertFalse(Modifier.isProtected(modifiers));
        assertFalse(Modifier.isPrivate(modifiers));
    }
}
