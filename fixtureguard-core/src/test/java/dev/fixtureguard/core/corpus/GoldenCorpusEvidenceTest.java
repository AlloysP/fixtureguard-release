package dev.fixtureguard.core.corpus;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.File;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** One explicit repository-local first-GA golden-corpus evidence gate. */
class GoldenCorpusEvidenceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void closedCorpusMatchesEverySafeOracleThroughTheRealPipeline() {
        GoldenCorpusHarness.guarded(() -> {
            GoldenCorpusHarness.Corpus corpus =
                    GoldenCorpusHarness.load(resourceRoot());
            GoldenCorpusHarness.verifyAll(corpus);
        });
    }

    @Test
    void closedLoaderAndOracleRejectEveryControlledExpectedRedMutation() {
        GoldenCorpusHarness.guarded(() -> {
            Path source = resourceRoot();
            GoldenCorpusHarness.load(source);

            Path missingInput = copy(source, "missing-input");
            Files.delete(missingInput.resolve(
                    "cases/default-clean/repository/fixtures/01.json"));
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(missingInput));

            Path missingOrigin = copy(source, "missing-origin");
            replace(
                    missingOrigin.resolve("manifest.tsv"),
                    "default-clean|synthetic|",
                    "default-clean||");
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(missingOrigin));

            Path duplicateId = copy(source, "duplicate-id");
            Path duplicateManifest = duplicateId.resolve("manifest.tsv");
            List<String> duplicateLines = Files.readAllLines(duplicateManifest, UTF_8);
            duplicateLines.add(duplicateLines.get(1));
            writeLines(duplicateManifest, duplicateLines);
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(duplicateId));

            Path unexpectedFile = copy(source, "unexpected-file");
            Files.writeString(
                    unexpectedFile.resolve("unexpected.txt"),
                    "synthetic placeholder\n",
                    UTF_8);
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(unexpectedFile));

            Path unexpectedUnsupportedFile = copy(source, "unexpected-unsupported-file");
            Files.writeString(
                    unexpectedUnsupportedFile.resolve("unexpected.bin"),
                    "synthetic placeholder\n",
                    UTF_8);
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(unexpectedUnsupportedFile));

            Path changedOracle = copy(source, "changed-oracle");
            Path changedText = changedOracle.resolve(
                    "cases/default-clean/expected/report.txt");
            byte[] changedBytes = Files.readAllBytes(changedText);
            GoldenCorpusHarness.requireEvidence(changedBytes.length > 1);
            changedBytes[0] = changedBytes[0] == 'f' ? (byte) 'g' : (byte) 'f';
            Files.write(changedText, changedBytes);
            GoldenCorpusHarness.expectCategoryFailure(() -> {
                GoldenCorpusHarness.Corpus corpus = GoldenCorpusHarness.load(changedOracle);
                GoldenCorpusHarness.verifyAll(corpus);
            });

            for (String fileName : List.of(
                    "semantics.tsv", "report.json", "report.sarif")) {
                Path changedExpected = copy(source, "changed-" + fileName.replace('.', '-'));
                Path expectedFile = changedExpected.resolve(
                        "cases/explicit-all-mixed/expected/" + fileName);
                mutateFirstByte(expectedFile);
                GoldenCorpusHarness.expectCategoryFailure(() -> {
                    GoldenCorpusHarness.Corpus corpus =
                            GoldenCorpusHarness.load(changedExpected);
                    GoldenCorpusHarness.verifyAll(corpus);
                });
            }

            Path removedWrongGreen = copy(source, "removed-wrong-green");
            Path removedManifest = removedWrongGreen.resolve("manifest.tsv");
            List<String> retainedLines = Files.readAllLines(removedManifest, UTF_8).stream()
                    .filter(line -> !line.startsWith("missing-nomination|"))
                    .toList();
            writeLines(removedManifest, retainedLines);
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(removedWrongGreen));

            Path malformedPath = copy(source, "malformed-path");
            replace(
                    malformedPath.resolve("manifest.tsv"),
                    "cases/default-clean/repository/fixtureguard.yml",
                    "../fixtureguard.yml");
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(malformedPath));

            Path nonregular = copy(source, "nonregular-input");
            Path replacedInput = nonregular.resolve(
                    "cases/default-clean/repository/fixtures/02.yaml");
            Files.delete(replacedInput);
            Files.createDirectory(replacedInput);
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(nonregular));

            Path escapingSymlink = copy(source, "escaping-symlink");
            Path outside = temporaryDirectory.resolve("outside-placeholder.txt");
            Files.writeString(outside, "synthetic placeholder\n", UTF_8);
            Files.createSymbolicLink(
                    escapingSymlink.resolve("unexpected-link"), outside);
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(escapingSymlink));

            Path malformedFraming = copy(source, "malformed-framing");
            Path framingManifest = malformedFraming.resolve("manifest.tsv");
            byte[] framingBytes = Files.readAllBytes(framingManifest);
            GoldenCorpusHarness.requireEvidence(
                    framingBytes.length > 1 && framingBytes[framingBytes.length - 1] == '\n');
            Files.write(framingManifest, java.util.Arrays.copyOf(
                    framingBytes, framingBytes.length - 1));
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(malformedFraming));

            Path bom = copy(source, "bom");
            Path bomManifest = bom.resolve("manifest.tsv");
            byte[] originalManifest = Files.readAllBytes(bomManifest);
            byte[] withBom = new byte[originalManifest.length + 3];
            withBom[0] = (byte) 0xef;
            withBom[1] = (byte) 0xbb;
            withBom[2] = (byte) 0xbf;
            System.arraycopy(originalManifest, 0, withBom, 3, originalManifest.length);
            Files.write(bomManifest, withBom);
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(bom));

            Path invalidUtf8 = copy(source, "invalid-utf8");
            Path invalidManifest = invalidUtf8.resolve("manifest.tsv");
            byte[] validManifest = Files.readAllBytes(invalidManifest);
            byte[] invalidBytes = new byte[validManifest.length + 2];
            invalidBytes[0] = (byte) 0xc3;
            invalidBytes[1] = (byte) 0x28;
            System.arraycopy(validManifest, 0, invalidBytes, 2, validManifest.length);
            Files.write(invalidManifest, invalidBytes);
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(invalidUtf8));

            Path malformedSemantics = copy(source, "malformed-semantics");
            Path semantics = malformedSemantics.resolve(
                    "cases/default-failing/expected/semantics.tsv");
            replace(semantics, "fgfp1:", "invalid:");
            GoldenCorpusHarness.expectCategoryFailure(() -> {
                GoldenCorpusHarness.Corpus corpus =
                        GoldenCorpusHarness.load(malformedSemantics);
                GoldenCorpusHarness.verifyAll(corpus);
            });

            Path removedCase = copy(source, "removed-case");
            deleteTree(removedCase.resolve("cases/missing-nomination"));
            Path removedCaseManifest = removedCase.resolve("manifest.tsv");
            writeLines(
                    removedCaseManifest,
                    Files.readAllLines(removedCaseManifest, UTF_8).stream()
                            .filter(line -> !line.startsWith("missing-nomination|"))
                            .toList());
            Path removedCaseInventory = removedCase.resolve("inventory.txt");
            writeLines(
                    removedCaseInventory,
                    Files.readAllLines(removedCaseInventory, UTF_8).stream()
                            .filter(line -> !line.startsWith(
                                    "cases/missing-nomination/"))
                            .toList());
            GoldenCorpusHarness.expectCategoryFailure(
                    () -> GoldenCorpusHarness.load(removedCase));
        });
    }

    @Test
    void sameLengthRuntimeCandidateMutationPreservesEveryFixedSafeOracle() {
        GoldenCorpusHarness.guarded(() -> {
            Path mutated = copy(resourceRoot(), "value-independent");
            Path fixture = mutated.resolve(
                    "cases/default-failing/repository/fixtures/a-first.json");
            byte[] bytes = Files.readAllBytes(fixture);
            boolean changed = false;
            for (int index = 1; index < bytes.length; index++) {
                if (bytes[index] == '@' && isAsciiLetter(bytes[index - 1])) {
                    bytes[index - 1] = bytes[index - 1] == 'a' ? (byte) 'b' : (byte) 'a';
                    changed = true;
                    break;
                }
            }
            GoldenCorpusHarness.requireEvidence(changed);
            Files.write(fixture, bytes);
            GoldenCorpusHarness.Corpus corpus = GoldenCorpusHarness.load(mutated);
            GoldenCorpusHarness.verifyAll(corpus);
        });
    }

    @Test
    void inProcessEvidenceIsStableAcrossChangedAmbientProperties() {
        GoldenCorpusHarness.guarded(() -> {
            Path source = resourceRoot();
            Path firstCorpus = copy(source, "ambient-corpus-first");
            Path secondCorpus = copy(source, "ambient-corpus-second");
            Locale originalLocale = Locale.getDefault();
            TimeZone originalTimeZone = TimeZone.getDefault();
            String originalUserDirectory = System.getProperty("user.dir");
            String originalUnrelated =
                    System.getProperty("fixtureguard.golden-corpus.unrelated");
            try {
                Locale.setDefault(Locale.forLanguageTag("tr-TR"));
                TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
                System.setProperty(
                        "user.dir",
                        Files.createDirectory(temporaryDirectory.resolve("ambient-first"))
                                .toString());
                System.setProperty("fixtureguard.golden-corpus.unrelated", "first");
                GoldenCorpusHarness.verifyAll(GoldenCorpusHarness.load(firstCorpus));

                Locale.setDefault(Locale.JAPAN);
                TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
                System.setProperty(
                        "user.dir",
                        Files.createDirectory(temporaryDirectory.resolve("ambient-second"))
                                .toString());
                System.setProperty("fixtureguard.golden-corpus.unrelated", "second");
                GoldenCorpusHarness.verifyAll(GoldenCorpusHarness.load(secondCorpus));
            } finally {
                Locale.setDefault(originalLocale);
                TimeZone.setDefault(originalTimeZone);
                restoreProperty("user.dir", originalUserDirectory);
                restoreProperty(
                        "fixtureguard.golden-corpus.unrelated", originalUnrelated);
            }
        });
    }

    @Test
    void subprocessProbeIsSilentAcrossDistinctAmbientAndWorkingDirectories() {
        GoldenCorpusHarness.guarded(() -> {
            Path firstWorkingDirectory =
                    Files.createDirectory(temporaryDirectory.resolve("working-first"));
            Path secondWorkingDirectory =
                    Files.createDirectory(temporaryDirectory.resolve("working-second"));
            runProbe(
                    resourceRoot(),
                    firstWorkingDirectory,
                    "tr",
                    "TR",
                    "Pacific/Kiritimati",
                    "first");
            runProbe(
                    resourceRoot(),
                    secondWorkingDirectory,
                    "ja",
                    "JP",
                    "America/Los_Angeles",
                    "second");
        });
    }

    private Path copy(Path source, String name) throws Exception {
        Path target = temporaryDirectory.resolve(name);
        GoldenCorpusHarness.copyCorpus(source, target);
        return target;
    }

    private static void replace(Path path, String expected, String replacement)
            throws Exception {
        String original = Files.readString(path, UTF_8);
        String changed = original.replace(expected, replacement);
        GoldenCorpusHarness.requireEvidence(!changed.equals(original));
        Files.writeString(path, changed, UTF_8);
    }

    private static void writeLines(Path path, List<String> lines) throws Exception {
        Files.writeString(path, String.join("\n", lines) + "\n", UTF_8);
    }

    private static void mutateFirstByte(Path path) throws Exception {
        byte[] bytes = Files.readAllBytes(path);
        GoldenCorpusHarness.requireEvidence(bytes.length > 1);
        bytes[0] = bytes[0] == 'f' ? (byte) 'g' : (byte) 'f';
        Files.write(path, bytes);
    }

    private static boolean isAsciiLetter(byte value) {
        return (value >= 'a' && value <= 'z') || (value >= 'A' && value <= 'Z');
    }

    private static void deleteTree(Path root) throws Exception {
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }

    private static void restoreProperty(String name, String value) {
        if (value == null) {
            System.clearProperty(name);
        } else {
            System.setProperty(name, value);
        }
    }

    private static void runProbe(
            Path corpus,
            Path workingDirectory,
            String language,
            String country,
            String timeZone,
            String unrelated)
            throws Exception {
        List<String> command = new ArrayList<>();
        command.add(javaExecutable().toString());
        command.add("-Duser.language=" + language);
        command.add("-Duser.country=" + country);
        command.add("-Duser.timezone=" + timeZone);
        command.add("-Dfixtureguard.golden-corpus.unrelated=" + unrelated);
        command.add("-cp");
        command.add(absoluteClasspath());
        command.add(GoldenCorpusSubprocessProbe.class.getName());
        command.add(corpus.toAbsolutePath().normalize().toString());
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(workingDirectory.toFile());
        builder.environment().put("FIXTUREGUARD_GOLDEN_CORPUS_UNRELATED", unrelated);
        Process process = builder.start();
        boolean completed = process.waitFor(30, TimeUnit.SECONDS);
        if (!completed) {
            process.destroyForcibly();
            process.waitFor();
            throw GoldenCorpusHarness.failure();
        }
        byte[] stdout = process.getInputStream().readAllBytes();
        byte[] stderr = process.getErrorStream().readAllBytes();
        GoldenCorpusHarness.requireEvidence(process.exitValue() == 0);
        GoldenCorpusHarness.requireEvidence(stdout.length == 0);
        GoldenCorpusHarness.requireEvidence(stderr.length == 0);
    }

    private static Path javaExecutable() {
        Path binary = Path.of(System.getProperty("java.home"), "bin", "java");
        if (Files.isExecutable(binary)) {
            return binary;
        }
        Path windowsBinary = binary.resolveSibling("java.exe");
        GoldenCorpusHarness.requireEvidence(Files.isExecutable(windowsBinary));
        return windowsBinary;
    }

    private static String absoluteClasspath() {
        String separator = System.getProperty("path.separator");
        String supplied = System.getProperty("surefire.test.class.path");
        GoldenCorpusHarness.requireEvidence(separator != null && !separator.isEmpty());
        GoldenCorpusHarness.requireEvidence(supplied != null && !supplied.isBlank());
        String[] entries = supplied.split(Pattern.quote(separator), -1);
        List<String> absolute = new ArrayList<>();
        for (String entry : entries) {
            Path path = entry.isEmpty() ? Path.of("") : Path.of(entry);
            absolute.add(path.toAbsolutePath().normalize().toString());
        }
        return String.join(File.pathSeparator, absolute);
    }

    private static Path resourceRoot() throws Exception {
        URL resource = GoldenCorpusEvidenceTest.class
                .getClassLoader()
                .getResource(GoldenCorpusHarness.RESOURCE_ROOT);
        if (resource == null || !"file".equals(resource.getProtocol())) {
            throw GoldenCorpusHarness.failure();
        }
        return Path.of(resource.toURI());
    }
}
