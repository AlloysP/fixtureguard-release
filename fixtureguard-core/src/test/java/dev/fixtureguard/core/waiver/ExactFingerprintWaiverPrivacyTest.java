package dev.fixtureguard.core.waiver;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.finding.SafeFindingFactory;
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExactFingerprintWaiverPrivacyTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void waiverTypeHasExactNarrowShapeAndRetainedState() {
        assertTrue(Modifier.isPublic(ExactFingerprintWaiver.class.getModifiers()));
        assertTrue(Modifier.isFinal(ExactFingerprintWaiver.class.getModifiers()));
        assertEquals(0, ExactFingerprintWaiver.class.getDeclaredClasses().length);

        Constructor<?>[] constructors = ExactFingerprintWaiver.class.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));

        Map<String, Class<?>> fields = Arrays.stream(
                        ExactFingerprintWaiver.class.getDeclaredFields())
                .collect(Collectors.toMap(Field::getName, Field::getType));
        assertEquals(Map.of("fingerprint", String.class, "expiry", LocalDate.class), fields);
        assertPrivateFinalFields(ExactFingerprintWaiver.class);

        List<Method> publicMethods = Arrays.stream(
                        ExactFingerprintWaiver.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toList();
        assertEquals(1, publicMethods.size());
        assertEquals("create", publicMethods.getFirst().getName());
        assertEquals(ExactFingerprintWaiver.class, publicMethods.getFirst().getReturnType());
        assertEquals(
                List.of(String.class, String.class, String.class),
                List.of(publicMethods.getFirst().getParameterTypes()));
        assertTrue(Modifier.isStatic(publicMethods.getFirst().getModifiers()));
    }

    @Test
    void evaluatedFindingHasExactAllowlistedShape() {
        assertTrue(Modifier.isPublic(EvaluatedFinding.class.getModifiers()));
        assertTrue(Modifier.isFinal(EvaluatedFinding.class.getModifiers()));
        assertEquals(List.of(Comparable.class), List.of(EvaluatedFinding.class.getInterfaces()));

        Map<String, Class<?>> fields = Arrays.stream(EvaluatedFinding.class.getDeclaredFields())
                .collect(Collectors.toMap(Field::getName, Field::getType));
        assertEquals(
                Map.of(
                        "finding", SafeFinding.class,
                        "waiverState", EvaluatedFinding.WaiverState.class),
                fields);
        assertPrivateFinalFields(EvaluatedFinding.class);

        Constructor<?>[] constructors = EvaluatedFinding.class.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertEquals(0, constructors[0].getModifiers());
        assertEquals(
                List.of(SafeFinding.class, EvaluatedFinding.WaiverState.class),
                List.of(constructors[0].getParameterTypes()));

        assertEquals(
                List.of(EvaluatedFinding.WaiverState.class),
                List.of(EvaluatedFinding.class.getDeclaredClasses()));
        assertTrue(Modifier.isPublic(EvaluatedFinding.WaiverState.class.getModifiers()));
        assertEquals(
                List.of("UNWAIVED", "ACTIVE", "EXPIRED"),
                Arrays.stream(EvaluatedFinding.WaiverState.values()).map(Enum::name).toList());

        Set<String> publicMethods = Arrays.stream(EvaluatedFinding.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .filter(method -> !method.isBridge())
                .map(Method::getName)
                .collect(Collectors.toSet());
        assertEquals(
                Set.of(
                        "detectorId",
                        "severity",
                        "repositoryRelativePath",
                        "line",
                        "column",
                        "fingerprint",
                        "waiverState",
                        "message",
                        "compareTo",
                        "equals",
                        "hashCode",
                        "toString"),
                publicMethods);
    }

    @Test
    void evaluatorHasOnePublicEntryPointAndNoState() {
        assertTrue(Modifier.isPublic(ExactFingerprintWaiverEvaluator.class.getModifiers()));
        assertTrue(Modifier.isFinal(ExactFingerprintWaiverEvaluator.class.getModifiers()));
        assertEquals(0, ExactFingerprintWaiverEvaluator.class.getDeclaredFields().length);
        assertEquals(0, ExactFingerprintWaiverEvaluator.class.getDeclaredClasses().length);

        Constructor<?>[] constructors =
                ExactFingerprintWaiverEvaluator.class.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertEquals(0, constructors[0].getParameterCount());

        List<Method> publicMethods = Arrays.stream(
                        ExactFingerprintWaiverEvaluator.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toList();
        assertEquals(1, publicMethods.size());
        Method evaluate = publicMethods.getFirst();
        assertEquals("evaluate", evaluate.getName());
        assertEquals(List.class, evaluate.getReturnType());
        assertEquals(
                List.of(List.class, List.class, LocalDate.class),
                List.of(evaluate.getParameterTypes()));
        assertTrue(Modifier.isStatic(evaluate.getModifiers()));
    }

    @Test
    void reasonAndExpirySourceAreNotRetainedOrExposed() throws Exception {
        String controlledReason = "controlled-policy-marker-juniper";
        String expirySource = new String("2026-04-30");
        ExactFingerprintWaiver waiver = ExactFingerprintWaiver.create(
                "fgfp1:" + "0".repeat(64), controlledReason, expirySource);

        assertFalse(waiver.toString().contains(controlledReason));
        assertFalse(waiver.toString().contains(expirySource));
        for (Field field : ExactFingerprintWaiver.class.getDeclaredFields()) {
            field.setAccessible(true);
            Object retained = field.get(waiver);
            assertFalse(retained == controlledReason);
            assertFalse(retained == expirySource);
            assertFalse(field.getName().toLowerCase().contains("reason"));
            assertFalse(field.getName().toLowerCase().contains("source"));
        }
    }

    @Test
    void evaluatedSurfacesContainOnlySafeFindingAndState() throws Exception {
        String controlledContent = "controlled-fixture-marker-maple";
        String controlledReason = "controlled-policy-marker-spruce";
        SafeFinding finding = finding("fixtures/item.txt", controlledContent);
        ExactFingerprintWaiver waiver = ExactFingerprintWaiver.create(
                finding.fingerprint(), controlledReason, "2026-04-30");
        EvaluatedFinding evaluated = ExactFingerprintWaiverEvaluator.evaluate(
                        List.of(finding),
                        List.of(waiver),
                        LocalDate.parse("2026-04-30"))
                .getFirst();

        List<String> surfaces = List.of(
                evaluated.detectorId(),
                evaluated.severity(),
                evaluated.repositoryRelativePath(),
                evaluated.fingerprint(),
                evaluated.waiverState().name(),
                evaluated.message(),
                evaluated.toString());
        for (String surface : surfaces) {
            assertFalse(surface.contains(controlledContent));
            assertFalse(surface.contains(controlledReason));
            assertFalse(surface.contains(temporaryDirectory.toAbsolutePath().toString()));
        }
        assertEquals(finding.fingerprint(), evaluated.fingerprint());
    }

    @Test
    void fingerprintIsUnchangedAcrossEveryWaiverState() throws Exception {
        SafeFinding finding = finding("fixtures/item.txt", "placeholder");
        ExactFingerprintWaiver active = ExactFingerprintWaiver.create(
                finding.fingerprint(), "reviewed", "2026-04-30");
        ExactFingerprintWaiver expired = ExactFingerprintWaiver.create(
                finding.fingerprint(), "reviewed", "2026-04-28");

        List<String> fingerprints = List.of(
                ExactFingerprintWaiverEvaluator.evaluate(
                                List.of(finding),
                                List.of(),
                                LocalDate.parse("2026-04-29"))
                        .getFirst()
                        .fingerprint(),
                ExactFingerprintWaiverEvaluator.evaluate(
                                List.of(finding),
                                List.of(active),
                                LocalDate.parse("2026-04-29"))
                        .getFirst()
                        .fingerprint(),
                ExactFingerprintWaiverEvaluator.evaluate(
                                List.of(finding),
                                List.of(expired),
                                LocalDate.parse("2026-04-29"))
                        .getFirst()
                        .fingerprint());

        assertEquals(
                List.of(finding.fingerprint(), finding.fingerprint(), finding.fingerprint()),
                fingerprints);
    }

    @Test
    void evaluationProducesNoConsoleOutput() throws Exception {
        SafeFinding finding = finding("fixtures/item.txt", "placeholder");
        ExactFingerprintWaiver waiver = ExactFingerprintWaiver.create(
                finding.fingerprint(), "reviewed", "2026-04-30");
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            ExactFingerprintWaiverEvaluator.evaluate(
                    List.of(finding), List.of(waiver), LocalDate.parse("2026-04-30"));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void failuresAreFixedAndCarryNoCausesOrInputData() throws Exception {
        SafeFinding finding = finding("fixtures/item.txt", "placeholder");
        String suppliedValue = "controlled-input-marker-ash";
        List<Throwable> failures = List.of(
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ExactFingerprintWaiver.create(
                                suppliedValue, "reviewed", "2026-04-30")),
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ExactFingerprintWaiver.create(
                                finding.fingerprint(), suppliedValue, suppliedValue)),
                assertThrows(
                        IllegalArgumentException.class,
                        () -> {
                            ExactFingerprintWaiver waiver = ExactFingerprintWaiver.create(
                                    finding.fingerprint(), "reviewed", "2026-04-30");
                            ExactFingerprintWaiverEvaluator.evaluate(
                                    List.of(finding),
                                    List.of(waiver, waiver),
                                    LocalDate.parse("2026-04-30"));
                        }));

        for (Throwable failure : failures) {
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
            assertFalse(failure.toString().contains(suppliedValue));
            assertFalse(failure.toString().contains(finding.repositoryRelativePath()));
            assertFalse(failure.toString().contains(finding.fingerprint()));
        }
    }

    @Test
    void evaluatedFindingRetainsNoInputBearingTypes() {
        Set<Class<?>> forbidden = Set.of(
                Path.class,
                LocalDate.class,
                Throwable.class,
                java.time.Clock.class,
                java.time.Instant.class,
                java.time.ZoneId.class,
                java.util.Locale.class,
                java.util.Collection.class,
                java.util.Map.class);

        for (Field field : EvaluatedFinding.class.getDeclaredFields()) {
            assertFalse(field.getType().isArray());
            for (Class<?> type : forbidden) {
                assertFalse(type.isAssignableFrom(field.getType()));
            }
        }
        assertEquals(0, ExactFingerprintWaiverEvaluator.class.getDeclaredFields().length);
    }

    private SafeFinding finding(String relativePath, String content) throws Exception {
        Path root = Files.createTempDirectory(temporaryDirectory, "repository-");
        Path path = root.resolve(relativePath);
        Files.createDirectories(path.getParent());
        Files.writeString(path, content, UTF_8);
        LoadedFixture fixture =
                FixtureSelector.selectAndLoad(root, List.of(Path.of(relativePath))).getFirst();
        return SafeFindingFactory.create(fixture, "email", 0);
    }

    private static void assertPrivateFinalFields(Class<?> type) {
        for (Field field : type.getDeclaredFields()) {
            assertTrue(Modifier.isPrivate(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
            assertFalse(Modifier.isStatic(field.getModifiers()));
        }
    }
}
