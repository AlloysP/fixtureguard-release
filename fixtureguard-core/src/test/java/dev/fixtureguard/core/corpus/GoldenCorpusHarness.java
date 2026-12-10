package dev.fixtureguard.core.corpus;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import dev.fixtureguard.core.detector.ExplicitFixtureBatchOrchestrator;
import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.report.CanonicalReportV1;
import dev.fixtureguard.core.report.CanonicalReportV1JsonRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1SarifRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1TextRenderer;
import dev.fixtureguard.core.report.ConfigurationResolvedJsonReportOrchestrator;
import dev.fixtureguard.core.report.ConfigurationResolvedReportOrchestrator;
import dev.fixtureguard.core.report.ConfigurationResolvedTextReportOrchestrator;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.selection.LoadedFixture;
import dev.fixtureguard.core.selection.ResolvedFixtureSelection;
import dev.fixtureguard.core.selection.ResolvedFixtureSelector;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiverEvaluator;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Test-only loader and exact oracle for the closed first-GA golden corpus. */
final class GoldenCorpusHarness {
    static final String FAILURE_CATEGORY = "golden-corpus-evidence-failure";
    static final String RESOURCE_ROOT = "golden-corpus";

    private static final String INVENTORY_HEADER = "path";
    private static final String MANIFEST_HEADER =
            "case_id|origin|config|date|detector_mode|detectors|outcome";
    private static final String SEMANTICS_HEADER =
            "detector_id|severity|path|line|column|fingerprint|waiver_state|message";
    private static final String INVENTORY_PATH = "inventory.txt";
    private static final String MANIFEST_PATH = "manifest.tsv";
    private static final String MISSING_PATH = "fixtures/required.txt";
    private static final LocalDate REFERENCE_DATE = LocalDate.of(2030, 1, 15);

    private static final List<String> CASE_IDS = List.of(
            "default-clean",
            "default-failing",
            "explicit-all-mixed",
            "missing-nomination");
    private static final List<String> EXPECTED_INVENTORY = List.of(
            "cases/default-clean/expected/report.json",
            "cases/default-clean/expected/report.sarif",
            "cases/default-clean/expected/report.txt",
            "cases/default-clean/expected/semantics.tsv",
            "cases/default-clean/repository/fixtureguard.yml",
            "cases/default-clean/repository/fixtures/01.json",
            "cases/default-clean/repository/fixtures/02.yaml",
            "cases/default-clean/repository/fixtures/03.yml",
            "cases/default-clean/repository/fixtures/04.xml",
            "cases/default-clean/repository/fixtures/05.properties",
            "cases/default-clean/repository/fixtures/06.csv",
            "cases/default-clean/repository/fixtures/07.txt",
            "cases/default-clean/repository/fixtures/08.http",
            "cases/default-clean/repository/fixtures/09.sql",
            "cases/default-failing/expected/report.json",
            "cases/default-failing/expected/report.sarif",
            "cases/default-failing/expected/report.txt",
            "cases/default-failing/expected/semantics.tsv",
            "cases/default-failing/repository/fixtureguard.yml",
            "cases/default-failing/repository/fixtures/a-first.json",
            "cases/default-failing/repository/fixtures/m-middle.csv",
            "cases/default-failing/repository/fixtures/z-last.txt",
            "cases/explicit-all-mixed/expected/report.json",
            "cases/explicit-all-mixed/expected/report.sarif",
            "cases/explicit-all-mixed/expected/report.txt",
            "cases/explicit-all-mixed/expected/semantics.tsv",
            "cases/explicit-all-mixed/repository/fixtureguard.yml",
            "cases/explicit-all-mixed/repository/fixtures/a-identifiers.yaml",
            "cases/explicit-all-mixed/repository/fixtures/m-numbers.sql",
            "cases/explicit-all-mixed/repository/fixtures/z-contact.http",
            "cases/explicit-all-mixed/repository/policy/waivers.yml",
            "cases/missing-nomination/repository/fixtureguard.yml",
            "manifest.tsv");
    private static final List<String> DEFAULT_DETECTORS =
            List.of("email", "payment_card", "iban");
    private static final List<String> ALL_DETECTORS = List.of(
            "email", "payment_card", "iban", "public_ipv4", "fr_phone");
    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of(
            ".json", ".yaml", ".yml", ".xml", ".properties", ".csv", ".txt", ".http", ".sql");
    private static final Pattern FINGERPRINT = Pattern.compile("fgfp1:[0-9a-f]{64}");
    private static final Map<String, String> MESSAGES = Map.of(
            "email", "Potential email candidate",
            "payment_card", "Potential payment-card candidate",
            "iban", "Potential IBAN candidate",
            "public_ipv4", "Potential public-IPv4 candidate",
            "fr_phone", "Potential French-phone candidate");

    private GoldenCorpusHarness() {}

    static Corpus load(Path suppliedRoot) throws Exception {
        require(suppliedRoot != null);
        Path root = suppliedRoot.toAbsolutePath().normalize();
        BasicFileAttributes rootAttributes =
                Files.readAttributes(root, BasicFileAttributes.class, NOFOLLOW_LINKS);
        require(rootAttributes.isDirectory() && !rootAttributes.isSymbolicLink());

        List<String> inventoryLines = strictLines(root.resolve(INVENTORY_PATH));
        require(!inventoryLines.isEmpty() && INVENTORY_HEADER.equals(inventoryLines.getFirst()));
        List<String> inventoryPaths = List.copyOf(inventoryLines.subList(1, inventoryLines.size()));
        require(!inventoryPaths.isEmpty());
        require(isStrictlySorted(inventoryPaths));
        require(inventoryPaths.equals(EXPECTED_INVENTORY));
        require(!inventoryPaths.contains(INVENTORY_PATH));
        require(inventoryPaths.contains(MANIFEST_PATH));
        for (String path : inventoryPaths) {
            require(isSafeRelativePath(path));
        }

        TreeSet<String> actualFiles = new TreeSet<>();
        TreeSet<String> actualDirectories = new TreeSet<>();
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.toList()) {
                BasicFileAttributes attributes =
                        Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
                require(!attributes.isSymbolicLink());
                String relative = portable(root.relativize(path));
                if (relative.isEmpty()) {
                    require(attributes.isDirectory());
                } else if (attributes.isDirectory()) {
                    require(actualDirectories.add(relative));
                } else {
                    require(attributes.isRegularFile());
                    require(actualFiles.add(relative));
                }
            }
        }

        TreeSet<String> expectedFiles = new TreeSet<>(inventoryPaths);
        expectedFiles.add(INVENTORY_PATH);
        require(expectedFiles.equals(actualFiles));
        require(expectedDirectories(expectedFiles).equals(actualDirectories));
        for (String path : actualFiles) {
            strictBytes(root.resolve(path));
        }

        List<GoldenCorpusCase> cases = parseManifest(root, inventoryPaths);
        require(cases.stream().map(GoldenCorpusCase::id).toList().equals(CASE_IDS));
        validateCaseArtifacts(inventoryPaths, cases);
        return new Corpus(root, cases, Set.copyOf(inventoryPaths));
    }

    static void verifyAll(Corpus corpus) throws Exception {
        require(corpus != null);
        validateSemanticCoverage(corpus);
        Set<String> observedExtensions = new HashSet<>();
        for (GoldenCorpusCase goldenCase : corpus.cases()) {
            if (goldenCase.outcome() == GoldenCorpusCase.Outcome.MISSING_NOMINATION) {
                verifyWrongGreen(corpus, goldenCase);
            } else {
                verifySuccessful(corpus, goldenCase, observedExtensions);
            }
        }
        require(observedExtensions.equals(SUPPORTED_EXTENSIONS));
    }

    static void copyCorpus(Path source, Path target) throws Exception {
        require(source != null && target != null);
        Path normalizedSource = source.toAbsolutePath().normalize();
        Path normalizedTarget = target.toAbsolutePath().normalize();
        require(!normalizedTarget.startsWith(normalizedSource));
        try (Stream<Path> paths = Files.walk(normalizedSource)) {
            for (Path path : paths.toList()) {
                BasicFileAttributes attributes =
                        Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
                require(!attributes.isSymbolicLink());
                Path destination = normalizedTarget.resolve(normalizedSource.relativize(path));
                if (attributes.isDirectory()) {
                    Files.createDirectories(destination);
                } else {
                    require(attributes.isRegularFile());
                    Files.copy(path, destination, StandardCopyOption.COPY_ATTRIBUTES);
                }
            }
        }
    }

    static void expectCategoryFailure(ThrowingRunnable action) {
        try {
            guarded(action);
        } catch (AssertionError failure) {
            require(FAILURE_CATEGORY.equals(failure.getMessage()));
            require(failure.getCause() == null);
            require(failure.getSuppressed().length == 0);
            return;
        }
        throw failure();
    }

    static void requireEvidence(boolean condition) {
        require(condition);
    }

    static void guarded(ThrowingRunnable action) {
        try {
            action.run();
        } catch (AssertionError failure) {
            if (FAILURE_CATEGORY.equals(failure.getMessage())
                    && failure.getCause() == null
                    && failure.getSuppressed().length == 0) {
                throw failure;
            }
            throw failure();
        } catch (Throwable ignored) {
            throw failure();
        }
    }

    static AssertionError failure() {
        return new AssertionError(FAILURE_CATEGORY);
    }

    private static void verifySuccessful(
            Corpus corpus,
            GoldenCorpusCase goldenCase,
            Set<String> observedExtensions)
            throws Exception {
        Captured<SuccessfulEvidence> captured = capture(() -> {
            Path configuration = corpus.root().resolve(goldenCase.configuration());
            ResolvedFixtureSelection resolved =
                    ResolvedFixtureSelector.resolveAndLoad(configuration);
            require(List.copyOf(resolved.detectorIds()).equals(goldenCase.detectorIds()));

            List<String> expectedFixturePaths = expectedFixturePaths(corpus, goldenCase);
            List<String> actualFixturePaths =
                    resolved.fixtures().stream().map(LoadedFixture::relativePath).toList();
            require(actualFixturePaths.equals(expectedFixturePaths));
            for (String path : actualFixturePaths) {
                observedExtensions.add(extension(path));
            }

            List<SafeFinding> safeFindings = ExplicitFixtureBatchOrchestrator.createFindings(
                    resolved.fixtures(), resolved.detectorIds());
            List<EvaluatedFinding> evaluated = ExactFingerprintWaiverEvaluator.evaluate(
                    safeFindings, resolved.waivers(), goldenCase.referenceDate());
            CanonicalReportV1 manualReport = CanonicalReportV1.create(evaluated);
            CanonicalReportV1 facadeReport =
                    ConfigurationResolvedReportOrchestrator.createReport(
                            configuration, goldenCase.referenceDate());

            List<ExpectedFinding> expected = expectedSemantics(corpus, goldenCase);
            compareSafeFindings(expected, safeFindings);
            require(expected.equals(expectedFindings(manualReport)));
            require(expected.equals(expectedFindings(facadeReport)));
            require(manualReport.isClean() == facadeReport.isClean());
            require(manualReport.isClean()
                    == (goldenCase.outcome() == GoldenCorpusCase.Outcome.CLEAN));

            byte[] expectedJson = expectedBytes(corpus, goldenCase, "report.json");
            byte[] expectedText = expectedBytes(corpus, goldenCase, "report.txt");
            byte[] expectedSarif = expectedBytes(corpus, goldenCase, "report.sarif");
            byte[] directJson = CanonicalReportV1JsonRenderer.render(facadeReport);
            byte[] directText = CanonicalReportV1TextRenderer.render(facadeReport);
            byte[] directSarif = CanonicalReportV1SarifRenderer.render(facadeReport);
            require(Arrays.equals(expectedJson, directJson));
            require(Arrays.equals(expectedText, directText));
            require(Arrays.equals(expectedSarif, directSarif));

            byte[] facadeJson = ConfigurationResolvedJsonReportOrchestrator.render(
                    configuration, goldenCase.referenceDate());
            byte[] facadeText = ConfigurationResolvedTextReportOrchestrator.render(
                    configuration, goldenCase.referenceDate());
            require(Arrays.equals(expectedJson, facadeJson));
            require(Arrays.equals(expectedText, facadeText));

            byte[] repeatedJson = CanonicalReportV1JsonRenderer.render(facadeReport);
            byte[] repeatedText = CanonicalReportV1TextRenderer.render(facadeReport);
            byte[] repeatedSarif = CanonicalReportV1SarifRenderer.render(facadeReport);
            require(directJson != repeatedJson && Arrays.equals(directJson, repeatedJson));
            require(directText != repeatedText && Arrays.equals(directText, repeatedText));
            require(directSarif != repeatedSarif && Arrays.equals(directSarif, repeatedSarif));

            assertInputValuesAbsent(
                    configuration.getParent(),
                    resolved.fixtures(),
                    safeFindings,
                    evaluated,
                    manualReport,
                    facadeReport,
                    expected,
                    directJson,
                    directText,
                    directSarif);
            return new SuccessfulEvidence(
                    expected, directJson, directText, directSarif, manualReport.isClean());
        });
        require(captured.stdout().length == 0 && captured.stderr().length == 0);

        Captured<SuccessfulEvidence> repeated = capture(() ->
                executeSuccessfulWithoutExtensionCollection(corpus, goldenCase));
        require(repeated.stdout().length == 0 && repeated.stderr().length == 0);
        require(captured.value().sameValue(repeated.value()));
    }

    private static SuccessfulEvidence executeSuccessfulWithoutExtensionCollection(
            Corpus corpus, GoldenCorpusCase goldenCase) throws Exception {
        Path configuration = corpus.root().resolve(goldenCase.configuration());
        CanonicalReportV1 report = ConfigurationResolvedReportOrchestrator.createReport(
                configuration, goldenCase.referenceDate());
        List<ExpectedFinding> findings = expectedFindings(report);
        return new SuccessfulEvidence(
                findings,
                CanonicalReportV1JsonRenderer.render(report),
                CanonicalReportV1TextRenderer.render(report),
                CanonicalReportV1SarifRenderer.render(report),
                report.isClean());
    }

    private static void verifyWrongGreen(Corpus corpus, GoldenCorpusCase goldenCase)
            throws Exception {
        Captured<Boolean> captured = capture(() -> {
            Path configuration = corpus.root().resolve(goldenCase.configuration());
            CanonicalReportV1 report = null;
            byte[] json = null;
            byte[] text = null;
            byte[] sarif = null;
            FixtureSelectionException failure;
            try {
                report = ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, goldenCase.referenceDate());
                json = CanonicalReportV1JsonRenderer.render(report);
                text = CanonicalReportV1TextRenderer.render(report);
                sarif = CanonicalReportV1SarifRenderer.render(report);
                throw failure();
            } catch (FixtureSelectionException expected) {
                failure = expected;
            }
            require(failure.error() == FixtureSelectionError.MISSING_NOMINATION);
            require(failure.relativePath().filter(MISSING_PATH::equals).isPresent());
            require(("MISSING_NOMINATION at " + MISSING_PATH).equals(failure.getMessage()));
            require(failure.getCause() == null && failure.getSuppressed().length == 0);
            require(report == null && json == null && text == null && sarif == null);
            expectMissing(() -> ConfigurationResolvedJsonReportOrchestrator.render(
                    configuration, goldenCase.referenceDate()));
            expectMissing(() -> ConfigurationResolvedTextReportOrchestrator.render(
                    configuration, goldenCase.referenceDate()));
            return Boolean.TRUE;
        });
        require(captured.value());
        require(captured.stdout().length == 0 && captured.stderr().length == 0);
    }

    private static void expectMissing(SelectionOperation operation) throws Exception {
        FixtureSelectionException failure;
        try {
            operation.run();
            throw failure();
        } catch (FixtureSelectionException expected) {
            failure = expected;
        }
        require(failure.error() == FixtureSelectionError.MISSING_NOMINATION);
        require(failure.relativePath().filter(MISSING_PATH::equals).isPresent());
        require(("MISSING_NOMINATION at " + MISSING_PATH).equals(failure.getMessage()));
        require(failure.getCause() == null && failure.getSuppressed().length == 0);
    }

    private static List<GoldenCorpusCase> parseManifest(
            Path root, List<String> inventoryPaths) throws Exception {
        List<String> lines = strictLines(root.resolve(MANIFEST_PATH));
        require(lines.size() == CASE_IDS.size() + 1);
        require(MANIFEST_HEADER.equals(lines.getFirst()));
        List<GoldenCorpusCase> cases = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        for (int index = 1; index < lines.size(); index++) {
            String[] fields = lines.get(index).split("\\|", -1);
            require(fields.length == 7);
            String id = fields[0];
            require(id.equals(CASE_IDS.get(index - 1)) && ids.add(id));
            require("synthetic".equals(fields[1]));
            require(isSafeRelativePath(fields[2]));
            Path configuration = Path.of(fields[2]);
            require(fields[2].equals(portable(configuration)));
            require(fields[2].equals("cases/" + id + "/repository/fixtureguard.yml"));
            require(inventoryPaths.contains(fields[2]));
            LocalDate date = parseDate(fields[3]);
            require(REFERENCE_DATE.equals(date));
            GoldenCorpusCase.DetectorMode detectorMode = switch (fields[4]) {
                case "default" -> GoldenCorpusCase.DetectorMode.DEFAULT;
                case "explicit" -> GoldenCorpusCase.DetectorMode.EXPLICIT;
                default -> throw failure();
            };
            List<String> detectors = List.of(fields[5].split(",", -1));
            GoldenCorpusCase.Outcome outcome = switch (fields[6]) {
                case "clean" -> GoldenCorpusCase.Outcome.CLEAN;
                case "failing" -> GoldenCorpusCase.Outcome.FAILING;
                case "error:MISSING_NOMINATION" ->
                        GoldenCorpusCase.Outcome.MISSING_NOMINATION;
                default -> throw failure();
            };
            GoldenCorpusCase goldenCase = new GoldenCorpusCase(
                    id,
                    fields[1],
                    configuration,
                    date,
                    detectorMode,
                    List.copyOf(detectors),
                    outcome);
            validateDescriptor(goldenCase, root);
            cases.add(goldenCase);
        }
        return List.copyOf(cases);
    }

    private static void validateDescriptor(GoldenCorpusCase goldenCase, Path root)
            throws Exception {
        require("synthetic".equals(goldenCase.origin()));
        boolean expectedDefault = !"explicit-all-mixed".equals(goldenCase.id());
        require((goldenCase.detectorMode() == GoldenCorpusCase.DetectorMode.DEFAULT)
                == expectedDefault);
        require(goldenCase.detectorIds().equals(
                expectedDefault ? DEFAULT_DETECTORS : ALL_DETECTORS));
        GoldenCorpusCase.Outcome expectedOutcome = switch (goldenCase.id()) {
            case "default-clean" -> GoldenCorpusCase.Outcome.CLEAN;
            case "default-failing", "explicit-all-mixed" ->
                    GoldenCorpusCase.Outcome.FAILING;
            case "missing-nomination" -> GoldenCorpusCase.Outcome.MISSING_NOMINATION;
            default -> throw failure();
        };
        require(goldenCase.outcome() == expectedOutcome);
        List<String> configurationLines =
                strictLines(root.resolve(goldenCase.configuration()));
        require(configurationLines.contains("detectors:")
                == (goldenCase.detectorMode() == GoldenCorpusCase.DetectorMode.EXPLICIT));
    }

    private static void validateCaseArtifacts(
            List<String> inventoryPaths, List<GoldenCorpusCase> cases) {
        for (GoldenCorpusCase goldenCase : cases) {
            String expectedPrefix = "cases/" + goldenCase.id() + "/expected/";
            if (goldenCase.outcome() == GoldenCorpusCase.Outcome.MISSING_NOMINATION) {
                require(inventoryPaths.stream().noneMatch(path -> path.startsWith(expectedPrefix)));
                continue;
            }
            require(inventoryPaths.contains(expectedPrefix + "semantics.tsv"));
            require(inventoryPaths.contains(expectedPrefix + "report.json"));
            require(inventoryPaths.contains(expectedPrefix + "report.txt"));
            require(inventoryPaths.contains(expectedPrefix + "report.sarif"));
            require(inventoryPaths.stream().filter(path -> path.startsWith(expectedPrefix)).count()
                    == 4);
        }
    }

    private static void validateSemanticCoverage(Corpus corpus) throws Exception {
        GoldenCorpusCase cleanCase = corpus.cases().get(0);
        List<ExpectedFinding> clean = expectedSemantics(corpus, cleanCase);
        require(clean.isEmpty());

        GoldenCorpusCase defaultsCase = corpus.cases().get(1);
        List<ExpectedFinding> defaults = expectedSemantics(corpus, defaultsCase);
        require(new HashSet<>(defaults.stream().map(ExpectedFinding::detectorId).toList())
                .equals(Set.copyOf(DEFAULT_DETECTORS)));
        require(defaults.size() > DEFAULT_DETECTORS.size());
        require(defaults.stream().map(ExpectedFinding::path).distinct().count() >= 3);
        require(defaults.stream().allMatch(finding ->
                finding.waiverState() == EvaluatedFinding.WaiverState.UNWAIVED));

        GoldenCorpusCase explicitCase = corpus.cases().get(2);
        List<ExpectedFinding> explicit = expectedSemantics(corpus, explicitCase);
        require(new HashSet<>(explicit.stream().map(ExpectedFinding::detectorId).toList())
                .equals(Set.copyOf(ALL_DETECTORS)));
        require(explicit.stream().map(ExpectedFinding::path).distinct().count() >= 3);
        require(new HashSet<>(explicit.stream().map(ExpectedFinding::waiverState).toList())
                .equals(Set.of(
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.EXPIRED,
                        EvaluatedFinding.WaiverState.UNWAIVED)));
    }

    private static List<String> expectedFixturePaths(
            Corpus corpus, GoldenCorpusCase goldenCase) {
        String prefix = "cases/" + goldenCase.id() + "/repository/";
        List<String> fixtures = corpus.inventory().stream()
                .filter(path -> path.startsWith(prefix))
                .map(path -> path.substring(prefix.length()))
                .filter(path -> !"fixtureguard.yml".equals(path))
                .filter(path -> !"policy/waivers.yml".equals(path))
                .filter(path -> SUPPORTED_EXTENSIONS.contains(extension(path)))
                .sorted()
                .toList();
        require(!fixtures.isEmpty());
        if ("default-clean".equals(goldenCase.id())) {
            require(fixtures.size() == SUPPORTED_EXTENSIONS.size());
            require(new HashSet<>(fixtures.stream().map(GoldenCorpusHarness::extension).toList())
                    .equals(SUPPORTED_EXTENSIONS));
        }
        return fixtures;
    }

    private static List<ExpectedFinding> expectedSemantics(
            Corpus corpus, GoldenCorpusCase goldenCase) throws Exception {
        String path = "cases/" + goldenCase.id() + "/expected/semantics.tsv";
        List<String> lines = strictLines(corpus.root().resolve(path));
        require(!lines.isEmpty() && SEMANTICS_HEADER.equals(lines.getFirst()));
        List<ExpectedFinding> findings = new ArrayList<>();
        for (int index = 1; index < lines.size(); index++) {
            String[] fields = lines.get(index).split("\\|", -1);
            require(fields.length == 8);
            require(ALL_DETECTORS.contains(fields[0]));
            require("error".equals(fields[1]));
            require(isSafeRelativePath(fields[2]));
            int line = parsePositiveInteger(fields[3]);
            int column = parsePositiveInteger(fields[4]);
            require(FINGERPRINT.matcher(fields[5]).matches());
            EvaluatedFinding.WaiverState state = switch (fields[6]) {
                case "active" -> EvaluatedFinding.WaiverState.ACTIVE;
                case "expired" -> EvaluatedFinding.WaiverState.EXPIRED;
                case "unwaived" -> EvaluatedFinding.WaiverState.UNWAIVED;
                default -> throw failure();
            };
            require(MESSAGES.get(fields[0]).equals(fields[7]));
            findings.add(new ExpectedFinding(
                    fields[0], fields[1], fields[2], line, column, fields[5], state, fields[7]));
        }
        require(isCanonical(findings));
        return List.copyOf(findings);
    }

    private static List<ExpectedFinding> expectedFindings(CanonicalReportV1 report) {
        List<ExpectedFinding> values = new ArrayList<>();
        for (EvaluatedFinding finding : report.findings()) {
            values.add(new ExpectedFinding(
                    finding.detectorId(),
                    finding.severity(),
                    finding.repositoryRelativePath(),
                    finding.line(),
                    finding.column(),
                    finding.fingerprint(),
                    finding.waiverState(),
                    finding.message()));
        }
        return List.copyOf(values);
    }

    private static void compareSafeFindings(
            List<ExpectedFinding> expected, List<SafeFinding> actual) {
        require(expected.size() == actual.size());
        for (int index = 0; index < expected.size(); index++) {
            ExpectedFinding expectedFinding = expected.get(index);
            SafeFinding actualFinding = actual.get(index);
            require(expectedFinding.detectorId().equals(actualFinding.detectorId()));
            require(expectedFinding.severity().equals(actualFinding.severity()));
            require(expectedFinding.path().equals(actualFinding.repositoryRelativePath()));
            require(expectedFinding.line() == actualFinding.line());
            require(expectedFinding.column() == actualFinding.column());
            require(expectedFinding.fingerprint().equals(actualFinding.fingerprint()));
            require(expectedFinding.message().equals(actualFinding.message()));
        }
    }

    private static byte[] expectedBytes(
            Corpus corpus, GoldenCorpusCase goldenCase, String fileName) throws Exception {
        return strictBytes(corpus.root().resolve(
                "cases/" + goldenCase.id() + "/expected/" + fileName));
    }

    private static void assertInputValuesAbsent(
            Path repository,
            List<LoadedFixture> fixtures,
            List<SafeFinding> safeFindings,
            List<EvaluatedFinding> evaluatedFindings,
            CanonicalReportV1 manualReport,
            CanonicalReportV1 facadeReport,
            List<ExpectedFinding> findings,
            byte[] json,
            byte[] text,
            byte[] sarif)
            throws Exception {
        List<String> surfaces = new ArrayList<>();
        surfaces.add(findings.toString());
        surfaces.add(safeFindings.toString());
        surfaces.add(evaluatedFindings.toString());
        surfaces.add(manualReport.toString());
        surfaces.add(manualReport.findings().toString());
        surfaces.add(facadeReport.toString());
        surfaces.add(facadeReport.findings().toString());
        surfaces.add(new String(json, UTF_8));
        surfaces.add(new String(text, UTF_8));
        surfaces.add(new String(sarif, UTF_8));
        for (LoadedFixture fixture : fixtures) {
            surfaces.add(fixture.toString());
        }
        for (SafeFinding finding : safeFindings) {
            surfaces.add(finding.toString());
        }
        for (EvaluatedFinding finding : evaluatedFindings) {
            surfaces.add(finding.toString());
        }

        List<String> prohibited = new ArrayList<>();
        for (LoadedFixture fixture : fixtures) {
            String content = fixture.content();
            if (!content.isBlank()) {
                prohibited.add(content);
            }
            for (String line : content.split("\\R", -1)) {
                String value = line.strip();
                if (value.length() >= 4) {
                    prohibited.add(value);
                }
            }
        }
        Path waiver = repository.resolve("policy/waivers.yml");
        if (Files.exists(waiver, NOFOLLOW_LINKS)) {
            for (String line : strictLines(waiver)) {
                String sourceLine = line.strip();
                if (sourceLine.startsWith("reason:") || sourceLine.startsWith("expiry:")) {
                    prohibited.add(sourceLine);
                    String scalar = sourceLine.substring(sourceLine.indexOf(':') + 1).strip();
                    if (scalar.length() >= 2
                            && scalar.charAt(0) == '"'
                            && scalar.charAt(scalar.length() - 1) == '"') {
                        scalar = scalar.substring(1, scalar.length() - 1);
                    }
                    if (scalar.length() >= 4) {
                        prohibited.add(scalar);
                    }
                }
            }
        }
        for (String value : prohibited) {
            require(value != null && !value.isEmpty());
            for (String surface : surfaces) {
                require(!surface.contains(value));
            }
        }
    }

    private static <T> Captured<T> capture(ThrowingSupplier<T> action) throws Exception {
        synchronized (GoldenCorpusHarness.class) {
            PrintStream originalOut = System.out;
            PrintStream originalErr = System.err;
            ByteArrayOutputStream stdout = new ByteArrayOutputStream();
            ByteArrayOutputStream stderr = new ByteArrayOutputStream();
            try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                    PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
                System.setOut(capturedOut);
                System.setErr(capturedErr);
                T value = action.get();
                capturedOut.flush();
                capturedErr.flush();
                return new Captured<>(value, stdout.toByteArray(), stderr.toByteArray());
            } finally {
                System.setOut(originalOut);
                System.setErr(originalErr);
            }
        }
    }

    private static byte[] strictBytes(Path path) throws Exception {
        BasicFileAttributes attributes =
                Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
        require(attributes.isRegularFile() && !attributes.isSymbolicLink());
        byte[] bytes = Files.readAllBytes(path);
        require(bytes.length > 0);
        require(!(bytes.length >= 3
                && (bytes[0] & 0xff) == 0xef
                && (bytes[1] & 0xff) == 0xbb
                && (bytes[2] & 0xff) == 0xbf));
        try {
            UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes));
        } catch (CharacterCodingException ignored) {
            throw failure();
        }
        require(bytes[bytes.length - 1] == (byte) '\n');
        for (byte value : bytes) {
            require(value != (byte) '\r');
        }
        return bytes;
    }

    private static List<String> strictLines(Path path) throws Exception {
        String value = new String(strictBytes(path), UTF_8);
        return List.of(value.substring(0, value.length() - 1).split("\\n", -1));
    }

    private static LocalDate parseDate(String value) {
        try {
            LocalDate parsed = LocalDate.parse(value);
            require(parsed.toString().equals(value));
            return parsed;
        } catch (DateTimeParseException ignored) {
            throw failure();
        }
    }

    private static int parsePositiveInteger(String value) {
        try {
            int parsed = Integer.parseInt(value);
            require(parsed > 0 && Integer.toString(parsed).equals(value));
            return parsed;
        } catch (NumberFormatException ignored) {
            throw failure();
        }
    }

    private static boolean isCanonical(List<ExpectedFinding> findings) {
        for (int index = 1; index < findings.size(); index++) {
            if (findings.get(index - 1).compareTo(findings.get(index)) > 0) {
                return false;
            }
        }
        return true;
    }

    private static boolean isStrictlySorted(List<String> values) {
        if (new HashSet<>(values).size() != values.size()) {
            return false;
        }
        List<String> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return sorted.equals(values);
    }

    private static boolean isSafeRelativePath(String value) {
        if (value == null
                || value.isEmpty()
                || value.startsWith("/")
                || value.endsWith("/")
                || value.contains("//")
                || value.contains("\\")
                || value.contains(":")) {
            return false;
        }
        String[] segments = value.split("/", -1);
        for (String segment : segments) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                return false;
            }
        }
        return true;
    }

    private static TreeSet<String> expectedDirectories(Set<String> files) {
        TreeSet<String> directories = new TreeSet<>();
        for (String file : files) {
            int slash = file.lastIndexOf('/');
            while (slash > 0) {
                String directory = file.substring(0, slash);
                directories.add(directory);
                slash = directory.lastIndexOf('/');
            }
        }
        return directories;
    }

    private static String portable(Path path) {
        String value = path.toString();
        return path.getFileSystem().getSeparator().equals("/")
                ? value
                : value.replace(path.getFileSystem().getSeparator(), "/");
    }

    private static String extension(String path) {
        for (String extension : SUPPORTED_EXTENSIONS) {
            if (path.endsWith(extension)) {
                return extension;
            }
        }
        return "";
    }

    private static void require(boolean condition) {
        if (!condition) {
            throw failure();
        }
    }

    record Corpus(Path root, List<GoldenCorpusCase> cases, Set<String> inventory) {}

    private record ExpectedFinding(
            String detectorId,
            String severity,
            String path,
            int line,
            int column,
            String fingerprint,
            EvaluatedFinding.WaiverState waiverState,
            String message)
            implements Comparable<ExpectedFinding> {
        @Override
        public int compareTo(ExpectedFinding other) {
            int comparison = path.compareTo(other.path);
            if (comparison != 0) {
                return comparison;
            }
            comparison = Integer.compare(line, other.line);
            if (comparison != 0) {
                return comparison;
            }
            comparison = Integer.compare(column, other.column);
            if (comparison != 0) {
                return comparison;
            }
            comparison = detectorId.compareTo(other.detectorId);
            if (comparison != 0) {
                return comparison;
            }
            return fingerprint.compareTo(other.fingerprint);
        }
    }

    private record SuccessfulEvidence(
            List<ExpectedFinding> findings,
            byte[] json,
            byte[] text,
            byte[] sarif,
            boolean clean) {
        private boolean sameValue(SuccessfulEvidence other) {
            return findings.equals(other.findings)
                    && Arrays.equals(json, other.json)
                    && Arrays.equals(text, other.text)
                    && Arrays.equals(sarif, other.sarif)
                    && clean == other.clean;
        }
    }

    private record Captured<T>(T value, byte[] stdout, byte[] stderr) {}

    @FunctionalInterface
    interface ThrowingRunnable {
        void run() throws Exception;
    }

    @FunctionalInterface
    private interface ThrowingSupplier<T> {
        T get() throws Exception;
    }

    @FunctionalInterface
    private interface SelectionOperation {
        void run() throws Exception;
    }
}
