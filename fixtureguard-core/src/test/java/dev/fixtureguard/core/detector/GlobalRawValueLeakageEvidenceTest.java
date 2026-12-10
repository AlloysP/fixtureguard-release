package dev.fixtureguard.core.detector;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.fixtureguard.core.config.ConfigurationV1;
import dev.fixtureguard.core.config.ControlDocumentError;
import dev.fixtureguard.core.config.ControlDocumentException;
import dev.fixtureguard.core.config.ControlDocumentParser;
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
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiverEvaluator;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** One explicit cross-surface core privacy evidence gate. */
class GlobalRawValueLeakageEvidenceTest {
    private static final String TEST_FAILURE_CATEGORY = "privacy-evidence-test-failure";
    private static final String ASSERTION_FAILURE_CATEGORY = "privacy-evidence-assertion";
    private static final String UNEXPECTED_FAILURE_CATEGORY = "privacy-evidence-unexpected";
    private static final String FIXTURE_PATH = "fixtures/evidence.txt";
    private static final Set<String> ALL_DETECTORS = Set.of(
            "email", "payment_card", "iban", "public_ipv4", "fr_phone");
    private static final LocalDate REFERENCE_DATE = LocalDate.of(2026, 8, 3);

    @TempDir
    Path temporaryDirectory;

    @Test
    void absenceHarnessRejectsLeakingCollaboratorWithCategoryOnlyFailure() {
        runPrivacySafe(() -> {
            String marker = runtimeMarker();
            List<String> prohibited = List.of(marker);
            RuntimeException direct = new RuntimeException(marker);
            RuntimeException throughCause =
                    new RuntimeException("test-only-cause", new RuntimeException(marker));
            RuntimeException throughSuppressed = new RuntimeException("test-only-suppressed");
            throughSuppressed.addSuppressed(new RuntimeException(marker));

            List<LeakingCollaborator> controls = List.of(
                    () -> marker,
                    () -> ("test-only-prefix" + marker + "test-only-suffix").getBytes(UTF_8),
                    () -> direct,
                    () -> throughCause,
                    () -> throughSuppressed,
                    () -> new Object() {
                        @Override
                        public String toString() {
                            throw new IllegalStateException(marker);
                        }
                    },
                    () -> new AbstractList<>() {
                        @Override
                        public Object get(int index) {
                            throw new IllegalStateException(marker);
                        }

                        @Override
                        public int size() {
                            return 1;
                        }
                    });
            for (LeakingCollaborator control : controls) {
                AssertionError detected = expect(
                        AssertionError.class,
                        () -> RawValueLeakageAssertions.assertAbsent(
                                prohibited, control.surface()));
                require(
                        RawValueLeakageAssertions.FAILURE_CATEGORY.equals(
                                detected.getMessage()));
                require(detected.getCause() == null);
                require(detected.getSuppressed().length == 0);
                RawValueLeakageAssertions.assertAbsent(prohibited, detected);
            }
        });
    }

    @Test
    void fiveDetectorPipelineExposesOnlySafeInvariantState() {
        runPrivacySafe(() -> {
            String marker = runtimeMarker();
            PipelineEvidence first = createPipelineEvidence(
                    temporaryDirectory.resolve("detectors-first"), marker, detectorValues(marker, 1));
            PipelineEvidence second = createPipelineEvidence(
                    temporaryDirectory.resolve("detectors-second"), marker, detectorValues(marker, 2));

            require(detectorCount(first.findings(), "email") == 1);
            require(detectorCount(first.findings(), "payment_card") == 1);
            require(detectorCount(first.findings(), "iban") == 1);
            require(detectorCount(first.findings(), "public_ipv4") == 1);
            require(detectorCount(first.findings(), "fr_phone") == 1);
            require(detectorCount(second.findings(), "email") == 1);
            require(detectorCount(second.findings(), "payment_card") == 1);
            require(detectorCount(second.findings(), "iban") == 1);
            require(detectorCount(second.findings(), "public_ipv4") == 1);
            require(detectorCount(second.findings(), "fr_phone") == 1);
            require(first.findings().equals(second.findings()));
            require(detectorIds(first.findings()).equals(List.of(
                    "email", "payment_card", "iban", "public_ipv4", "fr_phone")));
            require(first.batchFindings().equals(first.findings()));
            require(second.batchFindings().equals(second.findings()));
            require(first.candidateCount() == 5);
            require(second.candidateCount() == 5);

            List<String> prohibited = combined(first.prohibited(), second.prohibited());
            RawValueLeakageAssertions.assertAbsent(
                    prohibited,
                    findingSurfaces(first.findings()),
                    findingSurfaces(second.findings()),
                    first.candidateSurfaces(),
                    second.candidateSurfaces(),
                    first.stdout(),
                    first.stderr(),
                    second.stdout(),
                    second.stderr());
            require(first.stdout().length == 0);
            require(first.stderr().length == 0);
            require(second.stdout().length == 0);
            require(second.stderr().length == 0);
        });
    }

    @Test
    void differentCandidateAndNormalizedLengthsPreserveSafeOutputsAtOneCoordinate() {
        runPrivacySafe(() -> {
            String marker = runtimeMarker();
            String firstNormalized = validPaymentCard(13, 801);
            String secondNormalized = validPaymentCard(19, 802);
            String firstRaw = firstNormalized;
            String secondRaw = grouped(secondNormalized, ' ', 4, 4, 4, 4, 3);
            require(firstRaw.length() != secondRaw.length());
            require(firstNormalized.length() != secondNormalized.length());

            PaymentLengthEvidence first = paymentLengthEvidence(
                    temporaryDirectory.resolve("payment-length-first"),
                    marker,
                    firstRaw);
            PaymentLengthEvidence second = paymentLengthEvidence(
                    temporaryDirectory.resolve("payment-length-second"),
                    marker,
                    secondRaw);
            require(first.candidateLength() == firstRaw.length());
            require(second.candidateLength() == secondRaw.length());
            require(first.finding().repositoryRelativePath().equals(FIXTURE_PATH));
            require(second.finding().repositoryRelativePath().equals(FIXTURE_PATH));
            require(first.finding().line() == second.finding().line());
            require(first.finding().column() == second.finding().column());
            require(first.finding().equals(second.finding()));
            require(first.evaluated().equals(second.evaluated()));
            require(first.finding().fingerprint().equals(second.finding().fingerprint()));
            require(first.report().findings().equals(second.report().findings()));
            require(Arrays.equals(first.json(), second.json()));
            require(Arrays.equals(first.text(), second.text()));
            require(Arrays.equals(first.sarif(), second.sarif()));

            List<String> prohibited = List.of(
                    marker,
                    firstRaw,
                    firstNormalized,
                    secondRaw,
                    secondNormalized);
            RawValueLeakageAssertions.assertAbsent(
                    prohibited,
                    findingSurfaces(List.of(first.finding(), second.finding())),
                    evaluatedSurfaces(List.of(first.evaluated(), second.evaluated())),
                    first.report().toString(),
                    first.report().findings(),
                    first.json(),
                    first.text(),
                    first.sarif(),
                    first.stdout(),
                    first.stderr(),
                    second.report().toString(),
                    second.report().findings(),
                    second.json(),
                    second.text(),
                    second.sarif(),
                    second.stdout(),
                    second.stderr());
            require(first.stdout().length == 0);
            require(first.stderr().length == 0);
            require(second.stdout().length == 0);
            require(second.stderr().length == 0);
        });
    }

    @Test
    void waiverReportAndRenderersPreserveExactSafeSemantics() {
        runPrivacySafe(() -> {
            String marker = runtimeMarker();
            PipelineEvidence first = createPipelineEvidence(
                    temporaryDirectory.resolve("render-first"), marker, detectorValues(marker, 3));
            PipelineEvidence second = createPipelineEvidence(
                    temporaryDirectory.resolve("render-second"), marker, detectorValues(marker, 4));
            require(first.findings().equals(second.findings()));

            String activeReason = marker + "-active-reason";
            String expiredReason = marker + "-expired-reason";
            String activeExpiry = REFERENCE_DATE.plusDays(1).toString();
            String expiredExpiry = REFERENCE_DATE.minusDays(1).toString();
            List<ExactFingerprintWaiver> waivers = List.of(
                    ExactFingerprintWaiver.create(
                            first.findings().get(0).fingerprint(), activeReason, activeExpiry),
                    ExactFingerprintWaiver.create(
                            first.findings().get(1).fingerprint(), expiredReason, expiredExpiry));

            RenderedEvidence firstRendered = captureRendered(first.findings(), waivers);
            RenderedEvidence secondRendered = captureRendered(second.findings(), waivers);
            require(firstRendered.report().schema().equals("fixtureguard.report.v1"));
            require(!firstRendered.report().isClean());
            require(firstRendered.evaluated().equals(secondRendered.evaluated()));
            require(waiverStates(firstRendered.evaluated()).equals(List.of(
                    EvaluatedFinding.WaiverState.ACTIVE,
                    EvaluatedFinding.WaiverState.EXPIRED,
                    EvaluatedFinding.WaiverState.UNWAIVED,
                    EvaluatedFinding.WaiverState.UNWAIVED,
                    EvaluatedFinding.WaiverState.UNWAIVED)));
            require(fingerprints(first.findings()).equals(
                    fingerprints(firstRendered.evaluated())));
            require(Arrays.equals(firstRendered.json(), secondRendered.json()));
            require(Arrays.equals(firstRendered.text(), secondRendered.text()));
            require(Arrays.equals(firstRendered.sarif(), secondRendered.sarif()));

            List<String> prohibited = combined(
                    first.prohibited(),
                    second.prohibited(),
                    List.of(
                            activeReason,
                            expiredReason,
                            activeExpiry,
                            expiredExpiry,
                            REFERENCE_DATE.toString()));
            RawValueLeakageAssertions.assertAbsent(
                    prohibited,
                    findingSurfaces(first.findings()),
                    evaluatedSurfaces(firstRendered.evaluated()),
                    firstRendered.report().schema(),
                    firstRendered.report().toString(),
                    firstRendered.report().findings(),
                    firstRendered.json(),
                    firstRendered.text(),
                    firstRendered.sarif(),
                    firstRendered.stdout(),
                    firstRendered.stderr());
            require(firstRendered.stdout().length == 0);
            require(firstRendered.stderr().length == 0);
        });
    }

    @Test
    void configurationResolvedPipelineDropsControlAndWaiverInputs() {
        runPrivacySafe(() -> {
            String marker = runtimeMarker();
            DetectorValues values = detectorValues(marker, 5);
            ConfigurationScenario scenario = createConfigurationScenario(
                    temporaryDirectory.resolve("configuration-success"), marker, values);
            Captured<ConfigurationOutputs> captured = capture(() -> {
                ConfigurationV1 parsedConfiguration =
                        ControlDocumentParser.parseConfigurationV1(
                                Files.readAllBytes(scenario.configuration()));
                List<ExactFingerprintWaiver> parsedWaivers =
                        ControlDocumentParser.parseWaiverFileV1(
                                Files.readAllBytes(scenario.waiver()));
                CanonicalReportV1 report =
                        ConfigurationResolvedReportOrchestrator.createReport(
                                scenario.configuration(), REFERENCE_DATE);
                byte[] json = ConfigurationResolvedJsonReportOrchestrator.render(
                        scenario.configuration(), REFERENCE_DATE);
                byte[] text = ConfigurationResolvedTextReportOrchestrator.render(
                        scenario.configuration(), REFERENCE_DATE);
                byte[] directJson = CanonicalReportV1JsonRenderer.render(report);
                byte[] directText = CanonicalReportV1TextRenderer.render(report);
                byte[] sarif = CanonicalReportV1SarifRenderer.render(report);
                require(Arrays.equals(json, directJson));
                require(Arrays.equals(text, directText));
                return new ConfigurationOutputs(
                        parsedConfiguration, parsedWaivers, report, json, text, sarif);
            });
            ConfigurationV1 parsedConfiguration = captured.value().configuration();
            List<ExactFingerprintWaiver> parsedWaivers = captured.value().waivers();
            CanonicalReportV1 report = captured.value().report();
            require(report.findings().size() == 5);
            require(waiverStates(report.findings()).equals(List.of(
                    EvaluatedFinding.WaiverState.ACTIVE,
                    EvaluatedFinding.WaiverState.EXPIRED,
                    EvaluatedFinding.WaiverState.UNWAIVED,
                    EvaluatedFinding.WaiverState.UNWAIVED,
                    EvaluatedFinding.WaiverState.UNWAIVED)));
            require(parsedConfiguration.detectorIds().equals(ALL_DETECTORS));
            require(parsedConfiguration.paths().equals(List.of(FIXTURE_PATH)));
            require(parsedConfiguration.waiverFile().orElseThrow()
                    .equals("policy/evidence-waivers.yml"));
            require(parsedWaivers.size() == 2);

            RawValueLeakageAssertions.assertAbsent(
                    scenario.prohibited(),
                    parsedConfiguration.paths(),
                    parsedConfiguration.detectorIds(),
                    parsedConfiguration.waiverFile(),
                    parsedConfiguration.toString(),
                    parsedWaivers,
                    evaluatedSurfaces(report.findings()),
                    report.toString(),
                    captured.value().json(),
                    captured.value().text(),
                    captured.value().sarif(),
                    captured.stdout(),
                    captured.stderr());
            require(captured.stdout().length == 0);
            require(captured.stderr().length == 0);
        });
    }

    @Test
    void parserSelectionDetectorReportAndRendererFailuresRemainCategoryOnly() {
        runPrivacySafe(() -> {
            String marker = runtimeMarker();
            List<String> prohibited = new ArrayList<>();
            prohibited.add(marker);

            String invalidConfiguration = """
                    schema: fixtureguard.config.v1
                    paths: [fixtures]
                    %s: "%s"
                    """.formatted(marker, marker);
            Captured<ControlDocumentException> parserConfigurationFailure = capture(() -> expect(
                    ControlDocumentException.class,
                    () -> ControlDocumentParser.parseConfigurationV1(
                            invalidConfiguration.getBytes(UTF_8))));
            require(parserConfigurationFailure.value().error()
                    == ControlDocumentError.INVALID_CONFIGURATION);

            String invalidWaiver = """
                    schema: fixtureguard.waivers.v1
                    waivers:
                      - fingerprint: "fgfp1:%s"
                        reason: "%s"
                        expiry: "%s"
                    """.formatted("a".repeat(64), marker, marker);
            Captured<ControlDocumentException> parserWaiverFailure = capture(() -> expect(
                    ControlDocumentException.class,
                    () -> ControlDocumentParser.parseWaiverFileV1(
                            invalidWaiver.getBytes(UTF_8))));
            require(parserWaiverFailure.value().error() == ControlDocumentError.INVALID_WAIVER);

            Path invalidRoot = temporaryDirectory.resolve("invalid-configuration");
            Files.createDirectories(invalidRoot);
            Path invalidConfigurationPath = invalidRoot.resolve("fixtureguard.yml");
            Files.writeString(invalidConfigurationPath, invalidConfiguration, UTF_8);
            prohibited.add(invalidRoot.toAbsolutePath().toString());
            Captured<FixtureSelectionException> selectionConfigurationFailure = capture(() ->
                    expect(
                            FixtureSelectionException.class,
                            () -> ConfigurationResolvedReportOrchestrator.createReport(
                                    invalidConfigurationPath, REFERENCE_DATE)));
            require(selectionConfigurationFailure.value().error()
                    == FixtureSelectionError.INVALID_CONFIGURATION);

            Path invalidUtf8Root = temporaryDirectory.resolve("invalid-fixture");
            Files.createDirectories(invalidUtf8Root.resolve("fixtures"));
            Path invalidUtf8Configuration = writeConfiguration(
                    invalidUtf8Root, marker, false);
            byte[] markerBytes = marker.getBytes(UTF_8);
            byte[] invalidBytes = Arrays.copyOf(markerBytes, markerBytes.length + 2);
            invalidBytes[invalidBytes.length - 2] = (byte) 0xc3;
            invalidBytes[invalidBytes.length - 1] = (byte) 0x28;
            Files.write(invalidUtf8Root.resolve(FIXTURE_PATH), invalidBytes);
            prohibited.add(invalidUtf8Root.toAbsolutePath().toString());
            Captured<FixtureSelectionException> invalidUtf8Failure = capture(() -> expect(
                    FixtureSelectionException.class,
                    () -> ConfigurationResolvedReportOrchestrator.createReport(
                            invalidUtf8Configuration, REFERENCE_DATE)));
            require(invalidUtf8Failure.value().error() == FixtureSelectionError.INVALID_UTF8);

            Path invalidWaiverRoot = temporaryDirectory.resolve("invalid-waiver");
            Files.createDirectories(invalidWaiverRoot.resolve("fixtures"));
            Files.createDirectories(invalidWaiverRoot.resolve("policy"));
            Files.writeString(
                    invalidWaiverRoot.resolve(FIXTURE_PATH), "placeholder only", UTF_8);
            Files.writeString(
                    invalidWaiverRoot.resolve("policy/evidence-waivers.yml"),
                    invalidWaiver,
                    UTF_8);
            Path invalidWaiverConfiguration = writeConfiguration(
                    invalidWaiverRoot, marker, true);
            prohibited.add(invalidWaiverRoot.toAbsolutePath().toString());
            Captured<FixtureSelectionException> selectionWaiverFailure = capture(() -> expect(
                    FixtureSelectionException.class,
                    () -> ConfigurationResolvedReportOrchestrator.createReport(
                            invalidWaiverConfiguration, REFERENCE_DATE)));
            require(selectionWaiverFailure.value().error()
                    == FixtureSelectionError.INVALID_WAIVER);

            PipelineEvidence pipeline = createPipelineEvidence(
                    temporaryDirectory.resolve("failure-pipeline"),
                    marker,
                    detectorValues(marker, 6));
            Captured<IllegalArgumentException> detectorFailure = capture(() -> expect(
                    IllegalArgumentException.class,
                    () -> ExplicitDetectorOrchestrator.createFindings(
                            pipeline.fixture(), Set.of(marker))));
            List<EvaluatedFinding> evaluated = ExactFingerprintWaiverEvaluator.evaluate(
                    pipeline.findings(), List.of(), REFERENCE_DATE);
            List<EvaluatedFinding> reversed = new ArrayList<>(evaluated);
            Collections.reverse(reversed);
            Captured<IllegalArgumentException> reportFailure = capture(() -> expect(
                    IllegalArgumentException.class,
                    () -> CanonicalReportV1.create(reversed)));

            String malformedPathMarker = marker + "-malformed-path";
            CanonicalReportV1 malformedReport = malformedReport(malformedPathMarker);
            Captured<IllegalArgumentException> jsonFailure = capture(() -> expect(
                    IllegalArgumentException.class,
                    () -> CanonicalReportV1JsonRenderer.render(malformedReport)));
            Captured<IllegalArgumentException> textFailure = capture(() -> expect(
                    IllegalArgumentException.class,
                    () -> CanonicalReportV1TextRenderer.render(malformedReport)));
            Captured<IllegalArgumentException> sarifFailure = capture(() -> expect(
                    IllegalArgumentException.class,
                    () -> CanonicalReportV1SarifRenderer.render(malformedReport)));

            String causeMarker = marker + "-sensitive-cause";
            CanonicalReportV1 hostileReport = hostileReport(causeMarker);
            Captured<IllegalArgumentException> translatedFailure = capture(() -> expect(
                    IllegalArgumentException.class,
                    () -> CanonicalReportV1SarifRenderer.render(hostileReport)));
            require(translatedFailure.value().getCause() == null);
            require(translatedFailure.value().getSuppressed().length == 0);

            requireCauseFree(
                    parserConfigurationFailure.value(),
                    parserWaiverFailure.value(),
                    selectionConfigurationFailure.value(),
                    invalidUtf8Failure.value(),
                    selectionWaiverFailure.value(),
                    detectorFailure.value(),
                    reportFailure.value(),
                    jsonFailure.value(),
                    textFailure.value(),
                    sarifFailure.value(),
                    translatedFailure.value());

            FixtureSelectionException causeFree = selectionConfigurationFailure.value();
            expect(
                    IllegalStateException.class,
                    () -> causeFree.initCause(new IllegalStateException(causeMarker)));
            causeFree.addSuppressed(new IllegalStateException(causeMarker));
            require(causeFree.getCause() == null);
            require(causeFree.getSuppressed().length == 0);

            prohibited.addAll(pipeline.prohibited());
            prohibited.add(malformedPathMarker);
            prohibited.add(causeMarker);
            RawValueLeakageAssertions.assertAbsent(
                    prohibited,
                    parserConfigurationFailure.value(),
                    parserWaiverFailure.value(),
                    selectionConfigurationFailure.value(),
                    invalidUtf8Failure.value(),
                    selectionWaiverFailure.value(),
                    detectorFailure.value(),
                    reportFailure.value(),
                    jsonFailure.value(),
                    textFailure.value(),
                    sarifFailure.value(),
                    translatedFailure.value(),
                    parserConfigurationFailure.stdout(),
                    parserConfigurationFailure.stderr(),
                    parserWaiverFailure.stdout(),
                    parserWaiverFailure.stderr(),
                    selectionConfigurationFailure.stdout(),
                    selectionConfigurationFailure.stderr(),
                    invalidUtf8Failure.stdout(),
                    invalidUtf8Failure.stderr(),
                    selectionWaiverFailure.stdout(),
                    selectionWaiverFailure.stderr(),
                    detectorFailure.stdout(),
                    detectorFailure.stderr(),
                    reportFailure.stdout(),
                    reportFailure.stderr(),
                    jsonFailure.stdout(),
                    jsonFailure.stderr(),
                    textFailure.stdout(),
                    textFailure.stderr(),
                    sarifFailure.stdout(),
                    sarifFailure.stderr(),
                    translatedFailure.stdout(),
                    translatedFailure.stderr());
            require(allCapturedOutputIsEmpty(List.of(
                    parserConfigurationFailure,
                    parserWaiverFailure,
                    selectionConfigurationFailure,
                    invalidUtf8Failure,
                    selectionWaiverFailure,
                    detectorFailure,
                    reportFailure,
                    jsonFailure,
                    textFailure,
                    sarifFailure,
                    translatedFailure)));
        });
    }

    @Test
    void representativeEvidenceIsAmbientIndependent() {
        runPrivacySafe(() -> {
            String marker = runtimeMarker();
            ConfigurationScenario scenario = createConfigurationScenario(
                    temporaryDirectory.resolve("ambient"), marker, detectorValues(marker, 7));
            String firstUnrelated = marker + "-ambient-first";
            String secondUnrelated = marker + "-ambient-second";
            Locale originalLocale = Locale.getDefault();
            TimeZone originalTimeZone = TimeZone.getDefault();
            String originalUserDirectory = System.getProperty("user.dir");
            String originalUnrelated = System.getProperty("fixtureguard.evidence.unrelated");
            AmbientResult first;
            AmbientResult second;
            try {
                Locale.setDefault(Locale.JAPAN);
                TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Auckland"));
                System.setProperty("user.dir", temporaryDirectory.resolve("ambient-a").toString());
                System.setProperty("fixtureguard.evidence.unrelated", firstUnrelated);
                first = ambientResult(scenario.configuration());

                Locale.setDefault(Locale.FRANCE);
                TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
                System.setProperty("user.dir", temporaryDirectory.resolve("ambient-b").toString());
                System.setProperty("fixtureguard.evidence.unrelated", secondUnrelated);
                second = ambientResult(scenario.configuration());
            } finally {
                Locale.setDefault(originalLocale);
                TimeZone.setDefault(originalTimeZone);
                restoreProperty("user.dir", originalUserDirectory);
                restoreProperty("fixtureguard.evidence.unrelated", originalUnrelated);
            }

            require(first.findings().equals(second.findings()));
            require(Arrays.equals(first.json(), second.json()));
            require(Arrays.equals(first.text(), second.text()));
            require(Arrays.equals(first.sarif(), second.sarif()));
            List<String> prohibited = combined(
                    scenario.prohibited(), List.of(firstUnrelated, secondUnrelated));
            RawValueLeakageAssertions.assertAbsent(
                    prohibited,
                    evaluatedSurfaces(first.findings()),
                    first.json(),
                    first.text(),
                    first.sarif(),
                    first.stdout(),
                    first.stderr(),
                    evaluatedSurfaces(second.findings()),
                    second.json(),
                    second.text(),
                    second.sarif(),
                    second.stdout(),
                    second.stderr());
            require(first.stdout().length == 0);
            require(first.stderr().length == 0);
            require(second.stdout().length == 0);
            require(second.stderr().length == 0);
        });
    }

    private PipelineEvidence createPipelineEvidence(
            Path root, String marker, DetectorValues values) throws Exception {
        Files.createDirectories(root.resolve("fixtures"));
        FixtureInput input = fixtureInput(root, marker, values);
        Files.writeString(root.resolve(FIXTURE_PATH), input.content(), UTF_8);

        Captured<DetectorPipeline> captured = capture(() -> {
            LoadedFixture fixture = FixtureSelector.selectAndLoad(
                            root, List.of(Path.of(FIXTURE_PATH)))
                    .getFirst();
            List<Object> candidates = candidateSurfaces(values);
            List<SafeFinding> findings =
                    ExplicitDetectorOrchestrator.createFindings(fixture, ALL_DETECTORS);
            List<SafeFinding> batchFindings = ExplicitFixtureBatchOrchestrator.createFindings(
                    List.of(fixture), ALL_DETECTORS);
            return new DetectorPipeline(fixture, candidates, findings, batchFindings);
        });
        List<String> prohibited = new ArrayList<>(input.prohibited());
        prohibited.add(root.toAbsolutePath().toString());
        RawValueLeakageAssertions.assertAbsent(
                prohibited,
                captured.value().candidates(),
                findingSurfaces(captured.value().findings()),
                findingSurfaces(captured.value().batchFindings()),
                captured.stdout(),
                captured.stderr());
        return new PipelineEvidence(
                captured.value().fixture(),
                captured.value().candidates(),
                captured.value().findings(),
                captured.value().batchFindings(),
                prohibited,
                captured.stdout(),
                captured.stderr());
    }

    private static PaymentLengthEvidence paymentLengthEvidence(
            Path root, String marker, String rawCandidate) throws Exception {
        Files.createDirectories(root.resolve("fixtures"));
        String prefix = String.join("-", "runtime", "length", "boundary") + ": ";
        String content = prefix + rawCandidate + "\n" + marker + "\n";
        Files.writeString(root.resolve(FIXTURE_PATH), content, UTF_8);
        Captured<PaymentLengthValues> captured = capture(() -> {
            LoadedFixture fixture = FixtureSelector.selectAndLoad(
                            root, List.of(Path.of(FIXTURE_PATH)))
                    .getFirst();
            List<PaymentCardCandidate> candidates = PaymentCardDetector.detect(content);
            require(candidates.size() == 1);
            PaymentCardCandidate candidate = candidates.getFirst();
            require(candidate.startInclusive() == prefix.length());
            require(candidate.endExclusive() - candidate.startInclusive()
                    == rawCandidate.length());
            List<SafeFinding> findings = ExplicitDetectorOrchestrator.createFindings(
                    fixture, Set.of("payment_card"));
            require(findings.size() == 1);
            SafeFinding finding = findings.getFirst();
            EvaluatedFinding evaluated = ExactFingerprintWaiverEvaluator.evaluate(
                            findings, List.of(), REFERENCE_DATE)
                    .getFirst();
            CanonicalReportV1 report = CanonicalReportV1.create(List.of(evaluated));
            return new PaymentLengthValues(
                    finding,
                    evaluated,
                    report,
                    candidate.endExclusive() - candidate.startInclusive(),
                    CanonicalReportV1JsonRenderer.render(report),
                    CanonicalReportV1TextRenderer.render(report),
                    CanonicalReportV1SarifRenderer.render(report));
        });
        return new PaymentLengthEvidence(
                captured.value().finding(),
                captured.value().evaluated(),
                captured.value().report(),
                captured.value().candidateLength(),
                captured.value().json(),
                captured.value().text(),
                captured.value().sarif(),
                captured.stdout(),
                captured.stderr());
    }

    private static List<Object> candidateSurfaces(DetectorValues values) {
        List<EmailCandidate> emails = EmailDetector.detect(values.email());
        List<PaymentCardCandidate> paymentCards =
                PaymentCardDetector.detect(values.paymentCard());
        List<IbanCandidate> ibans = IbanDetector.detect(values.iban());
        List<PublicIpv4Candidate> addresses = PublicIpv4Detector.detect(values.publicIpv4());
        List<FrenchPhoneCandidate> phones = FrenchPhoneDetector.detect(values.frenchPhone());
        requireCandidate(emails, values.email().length());
        requireCandidate(paymentCards, values.paymentCard().length());
        requireCandidate(ibans, values.iban().length());
        requireCandidate(addresses, values.publicIpv4().length());
        requireCandidate(phones, values.frenchPhone().length());
        return List.of(emails, paymentCards, ibans, addresses, phones);
    }

    private static void requireCandidate(List<?> candidates, int expectedLength) {
        require(candidates.size() == 1);
        Object candidate = candidates.getFirst();
        int start;
        int end;
        if (candidate instanceof EmailCandidate value) {
            start = value.startInclusive();
            end = value.endExclusive();
        } else if (candidate instanceof PaymentCardCandidate value) {
            start = value.startInclusive();
            end = value.endExclusive();
        } else if (candidate instanceof IbanCandidate value) {
            start = value.startInclusive();
            end = value.endExclusive();
        } else if (candidate instanceof PublicIpv4Candidate value) {
            start = value.startInclusive();
            end = value.endExclusive();
        } else if (candidate instanceof FrenchPhoneCandidate value) {
            start = value.startInclusive();
            end = value.endExclusive();
        } else {
            throw assertionFailure();
        }
        require(start == 0);
        require(end == expectedLength);
    }

    private static FixtureInput fixtureInput(
            Path root, String marker, DetectorValues values) {
        List<String> raw = List.of(
                values.email(),
                values.paymentCard(),
                values.iban(),
                values.publicIpv4(),
                values.frenchPhone());
        List<String> normalized = List.of(
                values.email(),
                values.paymentCardNormalized(),
                values.ibanNormalized(),
                values.publicIpv4(),
                values.frenchPhoneNormalized());
        List<String> lines = new ArrayList<>();
        List<String> prohibited = new ArrayList<>();
        prohibited.add(marker);
        prohibited.addAll(raw);
        prohibited.addAll(normalized);
        for (int index = 0; index < raw.size(); index++) {
            String indexToken = Character.toString((char) ('a' + index));
            String before = String.join(
                    "-", "runtime", "neighbor", "before", indexToken);
            String after = String.join(
                    "-", "runtime", "neighbor", "after", indexToken);
            String candidateLength = String.join(
                    "-", "runtime", "candidate", "length", Integer.toString(raw.get(index).length()));
            String normalizedLength = String.join(
                    "-",
                    "runtime",
                    "normalized",
                    "length",
                    Integer.toString(normalized.get(index).length()));
            String line = before
                    + " "
                    + raw.get(index)
                    + " "
                    + after
                    + " "
                    + candidateLength
                    + " "
                    + normalizedLength;
            lines.add(line);
            prohibited.add(before);
            prohibited.add(after);
            prohibited.add(candidateLength);
            prohibited.add(normalizedLength);
            prohibited.add(line);
        }
        String credential = marker + "-synthetic-credential-boundary";
        lines.add(credential);
        prohibited.add(credential);
        String content = String.join("\n", lines) + "\n";
        prohibited.add(content);
        prohibited.add(root.toAbsolutePath().toString());
        return new FixtureInput(content, List.copyOf(prohibited));
    }

    private static DetectorValues detectorValues(String marker, int variant) {
        String email = marker
                + '-'
                + Integer.toString(variant)
                + '@'
                + String.join(".", "fixture", "dev");
        String paymentCardNormalized = validPaymentCard(16, 100 + variant);
        String paymentCard = grouped(paymentCardNormalized, ' ', 4, 4, 4, 4);
        String ibanNormalized = validIban(22, variant);
        String iban = printForm(ibanNormalized);
        String publicIpv4 = address(
                11 + Math.floorMod(variant, 30),
                22 + Math.floorMod(variant, 30),
                123 + Math.floorMod(variant, 30),
                200 + Math.floorMod(variant, 30));
        String frenchPhoneNormalized = digits(
                0, 1, 2, 4, 5, 6, 7, 8, 9, Math.floorMod(variant, 10));
        String frenchPhone = grouped(frenchPhoneNormalized, '-', 2, 2, 2, 2, 2);
        return new DetectorValues(
                email,
                paymentCard,
                paymentCardNormalized,
                iban,
                ibanNormalized,
                publicIpv4,
                frenchPhone,
                frenchPhoneNormalized);
    }

    private static String validPaymentCard(int length, int seed) {
        StringBuilder body = new StringBuilder(length - 1);
        for (int index = 0; index < length - 1; index++) {
            int digit = index == 0 ? 8 : Math.floorMod(seed + index * 7, 10);
            body.append((char) ('0' + digit));
        }
        int fullLength = body.length() + 1;
        int sum = 0;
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

    private static String validIban(int length, int variant) {
        String prefix = new String(new char[] {'Q', 'X'});
        StringBuilder bban = new StringBuilder(length - 4);
        for (int index = 0; index < length - 4; index++) {
            if ((index & 1) == 0) {
                bban.append((char) ('A' + Math.floorMod(variant * 3 + index * 5 + 7, 26)));
            } else {
                bban.append((char) ('0' + Math.floorMod(variant * 7 + index * 3 + 2, 10)));
            }
        }
        String placeholder = prefix + "00" + bban;
        int checkDigits = 98 - ibanRemainder(placeholder);
        return prefix
                + (char) ('0' + checkDigits / 10)
                + (char) ('0' + checkDigits % 10)
                + bban;
    }

    private static int ibanRemainder(String value) {
        String rotated = value.substring(4) + value.substring(0, 4);
        int remainder = 0;
        for (int index = 0; index < rotated.length(); index++) {
            char character = rotated.charAt(index);
            if (character >= '0' && character <= '9') {
                remainder = (remainder * 10 + character - '0') % 97;
            } else {
                int expanded = character - 'A' + 10;
                remainder = (remainder * 10 + expanded / 10) % 97;
                remainder = (remainder * 10 + expanded % 10) % 97;
            }
        }
        return remainder;
    }

    private static String grouped(String value, char separator, int... groupSizes) {
        StringBuilder grouped = new StringBuilder(value.length() + groupSizes.length - 1);
        int start = 0;
        for (int index = 0; index < groupSizes.length; index++) {
            if (index > 0) {
                grouped.append(separator);
            }
            int end = start + groupSizes[index];
            grouped.append(value, start, end);
            start = end;
        }
        require(start == value.length());
        return grouped.toString();
    }

    private static String printForm(String value) {
        StringBuilder printed = new StringBuilder(value.length() + value.length() / 4);
        for (int index = 0; index < value.length(); index++) {
            if (index > 0 && index % 4 == 0) {
                printed.append(' ');
            }
            printed.append(value.charAt(index));
        }
        return printed.toString();
    }

    private static String address(int first, int second, int third, int fourth) {
        return Integer.toString(first)
                + '.'
                + second
                + '.'
                + third
                + '.'
                + fourth;
    }

    private static String digits(int... digits) {
        StringBuilder value = new StringBuilder(digits.length);
        for (int digit : digits) {
            value.append((char) ('0' + digit));
        }
        return value.toString();
    }

    private static RenderedEvidence captureRendered(
            List<SafeFinding> findings, List<ExactFingerprintWaiver> waivers) throws Exception {
        return capture(() -> {
                    List<EvaluatedFinding> evaluated =
                            ExactFingerprintWaiverEvaluator.evaluate(
                                    findings, waivers, REFERENCE_DATE);
                    CanonicalReportV1 report = CanonicalReportV1.create(evaluated);
                    byte[] json = CanonicalReportV1JsonRenderer.render(report);
                    byte[] text = CanonicalReportV1TextRenderer.render(report);
                    byte[] sarif = CanonicalReportV1SarifRenderer.render(report);
                    byte[] secondJson = CanonicalReportV1JsonRenderer.render(report);
                    byte[] secondText = CanonicalReportV1TextRenderer.render(report);
                    byte[] secondSarif = CanonicalReportV1SarifRenderer.render(report);
                    require(json != secondJson && Arrays.equals(json, secondJson));
                    require(text != secondText && Arrays.equals(text, secondText));
                    require(sarif != secondSarif && Arrays.equals(sarif, secondSarif));
                    return new RenderedValues(
                            report,
                            evaluated,
                            json,
                            text,
                            sarif);
                })
                .map((values, stdout, stderr) -> new RenderedEvidence(
                        values.report(),
                        values.evaluated(),
                        values.json(),
                        values.text(),
                        values.sarif(),
                        stdout,
                        stderr));
    }

    private ConfigurationScenario createConfigurationScenario(
            Path root, String marker, DetectorValues values) throws Exception {
        Files.createDirectories(root.resolve("fixtures"));
        FixtureInput fixture = fixtureInput(root, marker, values);
        Files.writeString(root.resolve(FIXTURE_PATH), fixture.content(), UTF_8);
        Path configuration = writeConfiguration(root, marker, false);
        Path initialConfiguration = configuration;
        Captured<CanonicalReportV1> initial = capture(() ->
                ConfigurationResolvedReportOrchestrator.createReport(
                        initialConfiguration, REFERENCE_DATE));
        CanonicalReportV1 unwaived = initial.value();
        require(unwaived.findings().size() == 5);
        List<String> initialProhibited = combined(
                fixture.prohibited(), List.of(marker, root.toAbsolutePath().toString()));
        RawValueLeakageAssertions.assertAbsent(
                initialProhibited,
                evaluatedSurfaces(unwaived.findings()),
                unwaived.toString(),
                initial.stdout(),
                initial.stderr());
        require(initial.stdout().length == 0);
        require(initial.stderr().length == 0);

        String activeReason = marker + "-configuration-active-reason";
        String expiredReason = marker + "-configuration-expired-reason";
        String activeExpiry = REFERENCE_DATE.plusDays(1).toString();
        String expiredExpiry = REFERENCE_DATE.minusDays(1).toString();
        Path waiver = root.resolve("policy/evidence-waivers.yml");
        Files.createDirectories(waiver.getParent());
        Files.writeString(
                waiver,
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "%s"
                    expiry: "%s"
                  - fingerprint: "%s"
                    reason: "%s"
                    expiry: "%s"
                """.formatted(
                        unwaived.findings().get(0).fingerprint(),
                        activeReason,
                        activeExpiry,
                        unwaived.findings().get(1).fingerprint(),
                        expiredReason,
                        expiredExpiry),
                UTF_8);
        configuration = writeConfiguration(root, marker, true);
        List<String> prohibited = combined(
                fixture.prohibited(),
                List.of(
                        marker,
                        activeReason,
                        expiredReason,
                        activeExpiry,
                        expiredExpiry,
                        REFERENCE_DATE.toString(),
                        root.toAbsolutePath().toString()));
        return new ConfigurationScenario(
                configuration, waiver, List.copyOf(prohibited));
    }

    private static Path writeConfiguration(Path root, String marker, boolean withWaiver)
            throws Exception {
        String waiver = withWaiver
                ? "waiverFile: \"policy/evidence-waivers.yml\"\n"
                : "";
        String configuration = """
                # %s
                schema: fixtureguard.config.v1
                paths: ["fixtures/evidence.txt"]
                detectors:
                  - email
                  - payment_card
                  - iban
                  - public_ipv4
                  - fr_phone
                %s""".formatted(marker, waiver);
        return Files.writeString(root.resolve("fixtureguard.yml"), configuration, UTF_8);
    }

    private static CanonicalReportV1 malformedReport(String pathMarker) throws Exception {
        Constructor<SafeFinding> findingConstructor = SafeFinding.class.getDeclaredConstructor(
                String.class,
                String.class,
                String.class,
                int.class,
                int.class,
                String.class,
                String.class);
        findingConstructor.setAccessible(true);
        SafeFinding finding = findingConstructor.newInstance(
                "email",
                "error",
                "fixtures/" + pathMarker + "-\uD800.txt",
                1,
                1,
                "fgfp1:" + "a".repeat(64),
                "Potential email candidate");
        Constructor<EvaluatedFinding> evaluatedConstructor =
                EvaluatedFinding.class.getDeclaredConstructor(
                        SafeFinding.class, EvaluatedFinding.WaiverState.class);
        evaluatedConstructor.setAccessible(true);
        EvaluatedFinding evaluated = evaluatedConstructor.newInstance(
                finding, EvaluatedFinding.WaiverState.UNWAIVED);
        return CanonicalReportV1.create(List.of(evaluated));
    }

    private static CanonicalReportV1 hostileReport(String causeMarker) throws Exception {
        IllegalStateException hostileFailure = new IllegalStateException(
                "test-only-source",
                new IllegalArgumentException(causeMarker));
        List<EvaluatedFinding> hostileFindings = new AbstractList<>() {
            @Override
            public EvaluatedFinding get(int index) {
                throw hostileFailure;
            }

            @Override
            public int size() {
                return 1;
            }
        };
        CanonicalReportV1 report = CanonicalReportV1.create(List.of());
        Field findings = CanonicalReportV1.class.getDeclaredField("findings");
        findings.setAccessible(true);
        findings.set(report, hostileFindings);
        return report;
    }

    private static AmbientResult ambientResult(Path configuration) throws Exception {
        Captured<RenderedValues> captured = capture(() -> {
            CanonicalReportV1 report =
                    ConfigurationResolvedReportOrchestrator.createReport(
                            configuration, REFERENCE_DATE);
            return new RenderedValues(
                    report,
                    report.findings(),
                    CanonicalReportV1JsonRenderer.render(report),
                    CanonicalReportV1TextRenderer.render(report),
                    CanonicalReportV1SarifRenderer.render(report));
        });
        return new AmbientResult(
                captured.value().evaluated(),
                captured.value().json(),
                captured.value().text(),
                captured.value().sarif(),
                captured.stdout(),
                captured.stderr());
    }

    private static List<Object> findingSurfaces(List<SafeFinding> findings) {
        List<Object> surfaces = new ArrayList<>();
        surfaces.add(findings);
        for (SafeFinding finding : findings) {
            surfaces.addAll(List.of(
                    finding.detectorId(),
                    finding.severity(),
                    finding.repositoryRelativePath(),
                    Integer.toString(finding.line()),
                    Integer.toString(finding.column()),
                    finding.fingerprint(),
                    finding.message(),
                    finding.toString()));
        }
        return surfaces;
    }

    private static List<Object> evaluatedSurfaces(List<EvaluatedFinding> findings) {
        List<Object> surfaces = new ArrayList<>();
        surfaces.add(findings);
        for (EvaluatedFinding finding : findings) {
            surfaces.addAll(List.of(
                    finding.detectorId(),
                    finding.severity(),
                    finding.repositoryRelativePath(),
                    Integer.toString(finding.line()),
                    Integer.toString(finding.column()),
                    finding.fingerprint(),
                    finding.waiverState().name(),
                    finding.message(),
                    finding.toString()));
        }
        return surfaces;
    }

    private static List<String> detectorIds(List<SafeFinding> findings) {
        return findings.stream().map(SafeFinding::detectorId).toList();
    }

    private static long detectorCount(List<SafeFinding> findings, String detectorId) {
        return findings.stream()
                .filter(finding -> detectorId.equals(finding.detectorId()))
                .count();
    }

    private static List<String> fingerprints(List<? extends Object> findings) {
        List<String> fingerprints = new ArrayList<>();
        for (Object finding : findings) {
            if (finding instanceof SafeFinding safe) {
                fingerprints.add(safe.fingerprint());
            } else if (finding instanceof EvaluatedFinding evaluated) {
                fingerprints.add(evaluated.fingerprint());
            } else {
                throw assertionFailure();
            }
        }
        return List.copyOf(fingerprints);
    }

    private static List<EvaluatedFinding.WaiverState> waiverStates(
            List<EvaluatedFinding> findings) {
        return findings.stream().map(EvaluatedFinding::waiverState).toList();
    }

    @SafeVarargs
    private static List<String> combined(List<String>... values) {
        LinkedHashSet<String> combined = new LinkedHashSet<>();
        for (List<String> value : values) {
            combined.addAll(value);
        }
        return List.copyOf(combined);
    }

    private static boolean allCapturedOutputIsEmpty(List<? extends Captured<?>> captured) {
        for (Captured<?> value : captured) {
            if (value.stdout().length != 0 || value.stderr().length != 0) {
                return false;
            }
        }
        return true;
    }

    private static void requireCauseFree(Throwable... failures) {
        for (Throwable failure : failures) {
            require(failure.getCause() == null);
            require(failure.getSuppressed().length == 0);
        }
    }

    private static void restoreProperty(String name, String value) {
        if (value == null) {
            System.clearProperty(name);
        } else {
            System.setProperty(name, value);
        }
    }

    private static String runtimeMarker() {
        return String.join(
                "-", "runtime", "privacy", "evidence", Integer.toString(126 * 37));
    }

    private static void runPrivacySafe(ThrowingAction action) {
        try {
            action.run();
        } catch (AssertionError failure) {
            if (isFixedHarnessFailure(failure)) {
                throw failure;
            }
            throw testFailure();
        } catch (Error fatal) {
            throw fatal;
        } catch (Throwable ignored) {
            throw testFailure();
        }
    }

    private static boolean isFixedHarnessFailure(AssertionError failure) {
        return failure.getCause() == null
                && failure.getSuppressed().length == 0
                && Set.of(
                                TEST_FAILURE_CATEGORY,
                                ASSERTION_FAILURE_CATEGORY,
                                UNEXPECTED_FAILURE_CATEGORY,
                                RawValueLeakageAssertions.FAILURE_CATEGORY)
                        .contains(failure.getMessage());
    }

    private static <T extends Throwable> T expect(
            Class<T> expectedType, ThrowingAction action) {
        try {
            action.run();
        } catch (Throwable actual) {
            if (expectedType.isInstance(actual)) {
                return expectedType.cast(actual);
            }
            if (actual instanceof Error fatal && !(actual instanceof AssertionError)) {
                throw fatal;
            }
            throw unexpectedFailure();
        }
        throw assertionFailure();
    }

    private static <T> Captured<T> capture(ThrowingSupplier<T> operation) throws Exception {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        T value;
        try (PrintStream capturedOut = new PrintStream(stdout, true, UTF_8);
                PrintStream capturedErr = new PrintStream(stderr, true, UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            value = operation.get();
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        return new Captured<>(value, stdout.toByteArray(), stderr.toByteArray());
    }

    private static void require(boolean condition) {
        if (!condition) {
            throw assertionFailure();
        }
    }

    private static AssertionError testFailure() {
        return new AssertionError(TEST_FAILURE_CATEGORY);
    }

    private static AssertionError assertionFailure() {
        return new AssertionError(ASSERTION_FAILURE_CATEGORY);
    }

    private static AssertionError unexpectedFailure() {
        return new AssertionError(UNEXPECTED_FAILURE_CATEGORY);
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run() throws Exception;
    }

    @FunctionalInterface
    private interface ThrowingSupplier<T> {
        T get() throws Exception;
    }

    @FunctionalInterface
    private interface LeakingCollaborator {
        Object surface();
    }

    private record DetectorValues(
            String email,
            String paymentCard,
            String paymentCardNormalized,
            String iban,
            String ibanNormalized,
            String publicIpv4,
            String frenchPhone,
            String frenchPhoneNormalized) {}

    private record FixtureInput(String content, List<String> prohibited) {}

    private record DetectorPipeline(
            LoadedFixture fixture,
            List<Object> candidates,
            List<SafeFinding> findings,
            List<SafeFinding> batchFindings) {}

    private record PipelineEvidence(
            LoadedFixture fixture,
            List<Object> candidateSurfaces,
            List<SafeFinding> findings,
            List<SafeFinding> batchFindings,
            List<String> prohibited,
            byte[] stdout,
            byte[] stderr) {
        int candidateCount() {
            int count = 0;
            for (Object surface : candidateSurfaces) {
                count += ((List<?>) surface).size();
            }
            return count;
        }
    }

    private record PaymentLengthValues(
            SafeFinding finding,
            EvaluatedFinding evaluated,
            CanonicalReportV1 report,
            int candidateLength,
            byte[] json,
            byte[] text,
            byte[] sarif) {}

    private record PaymentLengthEvidence(
            SafeFinding finding,
            EvaluatedFinding evaluated,
            CanonicalReportV1 report,
            int candidateLength,
            byte[] json,
            byte[] text,
            byte[] sarif,
            byte[] stdout,
            byte[] stderr) {}

    private record RenderedValues(
            CanonicalReportV1 report,
            List<EvaluatedFinding> evaluated,
            byte[] json,
            byte[] text,
            byte[] sarif) {}

    private record RenderedEvidence(
            CanonicalReportV1 report,
            List<EvaluatedFinding> evaluated,
            byte[] json,
            byte[] text,
            byte[] sarif,
            byte[] stdout,
            byte[] stderr) {}

    private record ConfigurationScenario(
            Path configuration, Path waiver, List<String> prohibited) {}

    private record ConfigurationOutputs(
            ConfigurationV1 configuration,
            List<ExactFingerprintWaiver> waivers,
            CanonicalReportV1 report,
            byte[] json,
            byte[] text,
            byte[] sarif) {}

    private record AmbientResult(
            List<EvaluatedFinding> findings,
            byte[] json,
            byte[] text,
            byte[] sarif,
            byte[] stdout,
            byte[] stderr) {}

    private record Captured<T>(T value, byte[] stdout, byte[] stderr) {
        <R> R map(CapturedMapper<T, R> mapper) {
            return mapper.map(value, stdout, stderr);
        }
    }

    @FunctionalInterface
    private interface CapturedMapper<T, R> {
        R map(T value, byte[] stdout, byte[] stderr);
    }
}
