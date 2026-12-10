package dev.fixtureguard.core.selection;

import static dev.fixtureguard.core.selection.FixtureSelectionError.INCOMPLETE_IO;
import static dev.fixtureguard.core.selection.FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FixtureSelectionPrivacyTest {
    private static final String CONTROLLED_MARKER = "controlled-fixture-marker-rosewood-731";
    private static final long UNSUPPORTED_ENCODED_BYTES = 8_388_609L;

    @TempDir
    Path temporaryDirectory;

    @Test
    void loadedFixtureStringAndSelectorOutputDoNotExposeContent() throws Exception {
        Path root = Files.createDirectory(temporaryDirectory.resolve("repository"));
        Path file = root.resolve("fixtures/item.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, CONTROLLED_MARKER, UTF_8);

        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        List<LoadedFixture> loaded = null;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            loaded = FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures/item.txt")));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        assertNotNull(loaded);
        assertTrue(loaded.size() == 1);
        LoadedFixture fixture = loaded.getFirst();
        assertTrue(CONTROLLED_MARKER.equals(fixture.content()));
        assertTrue("fixtures/item.txt".equals(fixture.relativePath()));
        assertFalse(fixture.toString().contains(CONTROLLED_MARKER));
        assertFalse(fixture.toString().contains(root.toAbsolutePath().toString()));
        assertTrue("LoadedFixture[relativePath=fixtures/item.txt]".equals(fixture.toString()));
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void exceptionSurfaceDoesNotExposeContentPathsCausesOrOutput() throws Exception {
        Path root = Files.createDirectory(temporaryDirectory.resolve("repository"));
        Path malformed = root.resolve("fixtures/bad.txt");
        Files.createDirectories(malformed.getParent());
        byte[] marker = CONTROLLED_MARKER.getBytes(UTF_8);
        byte[] bytes = Arrays.copyOf(marker, marker.length + 2);
        bytes[marker.length] = (byte) 0xc3;
        bytes[marker.length + 1] = (byte) 0x28;
        Files.write(malformed, bytes);

        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        FixtureSelectionException exception;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            exception = assertThrows(
                    FixtureSelectionException.class,
                    () -> FixtureSelector.selectAndLoad(root, List.of(Path.of("fixtures/bad.txt"))));
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }

        String message = exception.getMessage();
        String exceptionText = exception.toString();
        String absoluteRoot = root.toAbsolutePath().toString();
        assertTrue("INVALID_UTF8 at fixtures/bad.txt".equals(message));
        assertTrue(Optional.of("fixtures/bad.txt").equals(exception.relativePath()));
        assertFalse(message.contains(CONTROLLED_MARKER));
        assertFalse(exceptionText.contains(CONTROLLED_MARKER));
        assertFalse(message.contains(absoluteRoot));
        assertFalse(exceptionText.contains(absoluteRoot));
        assertFalse(message.contains("MalformedInputException"));
        assertTrue(exception.getCause() == null);
        assertTrue(exception.getSuppressed().length == 0);
        assertTrue(stdout.toString(UTF_8).isEmpty());
        assertTrue(stderr.toString(UTF_8).isEmpty());
    }

    @Test
    void missingInputDiagnosticContainsOnlyCategoryAndSafeRelativePath() throws Exception {
        Path root = Files.createDirectory(temporaryDirectory.resolve("repository"));

        FixtureSelectionException exception = assertThrows(
                FixtureSelectionException.class,
                () -> FixtureSelector.selectAndLoad(root, List.of(Path.of("absent.txt"))));

        String message = exception.getMessage();
        assertTrue("MISSING_NOMINATION at absent.txt".equals(message));
        assertFalse(message.contains(root.toAbsolutePath().toString()));
        assertFalse(message.contains("No such file"));
        assertFalse(message.contains("cannot find"));
        assertFalse(message.contains("Access is denied"));
        assertTrue(exception.getCause() == null);
        assertTrue(exception.getSuppressed().length == 0);
    }

    @Test
    void oversizedDiagnosticContainsOnlyCategoryAndSafeRelativePath() throws Exception {
        Path root = Files.createDirectory(temporaryDirectory.resolve("repository"));
        Path file = root.resolve("fixtures/oversized.txt");
        writeOversizedMalformedFile(file);

        CapturedFailure captured = captureFailure(
                () -> FixtureSelector.selectAndLoad(
                        root, List.of(Path.of("fixtures/oversized.txt"))));

        FixtureSelectionException exception = captured.exception();
        String message = exception.getMessage();
        String exceptionText = exception.toString();
        String absoluteRoot = root.toAbsolutePath().toString();
        String observedSize = Long.toString(UNSUPPORTED_ENCODED_BYTES);
        assertEquals(UNSUPPORTED_OVERSIZED_INPUT, exception.error());
        assertTrue("UNSUPPORTED_OVERSIZED_INPUT at fixtures/oversized.txt".equals(message));
        assertTrue(Optional.of("fixtures/oversized.txt").equals(exception.relativePath()));
        for (String prohibited : List.of(
                CONTROLLED_MARKER,
                absoluteRoot,
                observedSize,
                "8,388,609",
                "MalformedInputException")) {
            assertFalse(message.contains(prohibited));
            assertFalse(exceptionText.contains(prohibited));
            assertFalse(captured.stdout().contains(prohibited));
            assertFalse(captured.stderr().contains(prohibited));
        }
        assertTrue(exception.getCause() == null);
        assertTrue(exception.getSuppressed().length == 0);
        assertTrue(captured.stdout().isEmpty());
        assertTrue(captured.stderr().isEmpty());
    }

    @Test
    void raceDiagnosticContainsOnlyIncompleteCategoryAndSafeRelativePath() throws Exception {
        Path root = Files.createDirectory(temporaryDirectory.resolve("repository"));

        CapturedFailure captured = captureFailure(
                () -> {
                    throw FixtureSelectorTest.triggerIdentityRace(root);
                });

        FixtureSelectionException exception = captured.exception();
        String message = exception.getMessage();
        String exceptionText = exception.toString();
        assertEquals(INCOMPLETE_IO, exception.error());
        assertTrue("INCOMPLETE_IO at fixture.txt".equals(message));
        assertTrue(Optional.of("fixture.txt").equals(exception.relativePath()));
        assertFalse(message.contains(root.toAbsolutePath().toString()));
        assertFalse(exceptionText.contains(root.toAbsolutePath().toString()));
        assertTrue(exception.getCause() == null);
        assertTrue(exception.getSuppressed().length == 0);
        assertTrue(captured.stdout().isEmpty());
        assertTrue(captured.stderr().isEmpty());
    }

    @Test
    void selectorExposesNoThresholdConfigurationOrRetainedInputState() throws Exception {
        Field threshold =
                FixtureSelector.class.getDeclaredField("MAX_SUPPORTED_FILE_SIZE_BYTES");
        threshold.setAccessible(true);
        assertTrue(threshold.getType() == long.class);
        assertTrue(Modifier.isPrivate(threshold.getModifiers()));
        assertTrue(Modifier.isStatic(threshold.getModifiers()));
        assertTrue(Modifier.isFinal(threshold.getModifiers()));
        assertEquals(8_388_608L, threshold.getLong(null));

        List<Method> publicDeclaredMethods = Arrays.stream(FixtureSelector.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .toList();
        assertEquals(1, publicDeclaredMethods.size());
        Method selector = publicDeclaredMethods.getFirst();
        assertTrue("selectAndLoad".equals(selector.getName()));
        assertTrue(Arrays.equals(
                new Class<?>[] {Path.class, List.class}, selector.getParameterTypes()));

        Constructor<?>[] constructors = FixtureSelector.class.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Modifier.isPrivate(constructors[0].getModifiers()));
        assertEquals(0, constructors[0].getParameterCount());

        Set<Class<?>> prohibitedFieldTypes = Set.of(
                Path.class,
                java.nio.channels.Channel.class,
                java.nio.ByteBuffer.class,
                java.nio.CharBuffer.class,
                StringBuilder.class,
                Throwable.class);
        for (Field field : FixtureSelector.class.getDeclaredFields()) {
            assertTrue(Modifier.isStatic(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
            assertFalse(prohibitedFieldTypes.stream()
                    .anyMatch(type -> type.isAssignableFrom(field.getType())));
        }
    }

    private static CapturedFailure captureFailure(ThrowingSelection selection) throws Exception {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        FixtureSelectionException exception;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            exception = assertThrows(FixtureSelectionException.class, selection::run);
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        return new CapturedFailure(
                exception, stdout.toString(UTF_8), stderr.toString(UTF_8));
    }

    private static void writeOversizedMalformedFile(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        byte[] marker = CONTROLLED_MARKER.getBytes(UTF_8);
        byte[] buffer = new byte[8192];
        Arrays.fill(buffer, (byte) 'x');
        long remaining = UNSUPPORTED_ENCODED_BYTES - marker.length - 2L;
        try (OutputStream output = Files.newOutputStream(file)) {
            output.write(marker);
            while (remaining > 0L) {
                int count = (int) Math.min((long) buffer.length, remaining);
                output.write(buffer, 0, count);
                remaining -= count;
            }
            output.write(new byte[] {(byte) 0xc3, (byte) 0x28});
        }
    }

    @FunctionalInterface
    private interface ThrowingSelection {
        void run() throws Exception;
    }

    private record CapturedFailure(
            FixtureSelectionException exception, String stdout, String stderr) {}
}
