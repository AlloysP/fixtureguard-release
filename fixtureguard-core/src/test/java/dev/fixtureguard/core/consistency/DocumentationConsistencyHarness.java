package dev.fixtureguard.core.consistency;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import dev.fixtureguard.core.config.ConfigurationV1;
import dev.fixtureguard.core.config.ControlDocumentError;
import dev.fixtureguard.core.config.ControlDocumentException;
import dev.fixtureguard.core.config.ControlDocumentParser;
import dev.fixtureguard.core.report.CanonicalReportV1;
import dev.fixtureguard.core.report.CanonicalReportV1JsonRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1SarifRenderer;
import dev.fixtureguard.core.report.CanonicalReportV1TextRenderer;
import dev.fixtureguard.core.report.ConfigurationResolvedJsonReportOrchestrator;
import dev.fixtureguard.core.report.ConfigurationResolvedReportOrchestrator;
import dev.fixtureguard.core.report.ConfigurationResolvedTextReportOrchestrator;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import dev.fixtureguard.core.selection.ResolvedFixtureSelection;
import dev.fixtureguard.core.selection.ResolvedFixtureSelector;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import dev.fixtureguard.core.waiver.ExactFingerprintWaiverEvaluator;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/** Test-only closed consistency inventory and production-path evidence. */
final class DocumentationConsistencyHarness {
    static final String FAILURE_CATEGORY = "documentation-consistency-evidence-failure";

    private static final String RESOURCE_ROOT = "documentation-consistency";
    private static final String MATRIX = "matrix.tsv";
    private static final String MATRIX_HEADER =
            "id|source|classification|kind|expectation|resource";
    private static final String MATRIX_SHA256 =
            "c6bed7fc2eff20ef136a99118267c30c7ef64e8509aba73157059093d309590f";
    private static final int CONTROL_LIMIT = 1_048_576;
    private static final int FIXTURE_LIMIT = 8_388_608;
    private static final LocalDate REFERENCE_DATE = LocalDate.of(2030, 1, 15);
    private static final String D024_HEADING =
            "## D024 — First-GA release and distribution contract";

    private static final List<String> DETECTORS = List.of(
            "email", "payment_card", "iban", "public_ipv4", "fr_phone");
    private static final List<String> DEFAULT_DETECTORS =
            List.of("email", "payment_card", "iban");
    private static final Set<String> EXTENSIONS = Set.of(
            ".json", ".yaml", ".yml", ".xml", ".properties",
            ".csv", ".txt", ".http", ".sql");
    private static final Set<String> CLASSIFICATIONS = Set.of(
            "authority", "navigation", "reference", "status", "normative-runnable",
            "illustrative-prose");
    private static final Set<String> KINDS = Set.of(
            "document", "component", "configuration", "waiver", "json", "text", "sarif");
    private static final Set<String> EXPECTATIONS = Set.of(
            "argument-array-grammar",
            "canonical-structural-copy",
            "canonical-current-status",
            "closed-token-inventory",
            "contract-not-installed",
            "dependency-direction",
            "exact-diagnostic-template",
            "exact-exception-template",
            "historical-command-grammar",
            "historical-commit-subject",
            "historical-probe-command",
            "illustrative-filename",
            "illustrative-flow",
            "illustrative-id-and-filename",
            "implemented-topology",
            "gate-definition",
            "monitored",
            "non-output-example",
            "non-output-fragment",
            "non-output-template",
            "non-runnable-fragments",
            "normative-binding-with-illustrative-values",
            "normative-parameter-with-illustrative-value",
            "normative-property-with-illustrative-value",
            "parse-empty",
            "parse-nonempty",
            "parse-resolve-default",
            "parse-resolve-explicit",
            "parse-resolve-root",
            "parse-resolver-direct-control",
            "public-api-signature",
            "public-form-grammar",
            "reject-invalid-configuration",
            "reject-invalid-control-yaml",
            "render-active",
            "render-empty",
            "render-expired",
            "render-mixed",
            "render-repeated-equal",
            "render-unwaived",
            "repository-local-commands",
            "substitution-template",
            "supported-extension-inventory");

    private static final Map<String, String> DOCUMENTS = documents();
    private static final Map<String, List<List<String>>> FENCE_SOURCES = fenceSources();
    private static final List<String> RESOURCE_PATHS = List.of(
            "matrix.tsv",
            "configuration/valid-minimal.yml",
            "configuration/valid-explicit.yml",
            "configuration/valid-root.yml",
            "configuration/invalid-unknown-key.yml",
            "configuration/invalid-duplicate-key.yml",
            "configuration/invalid-null-paths.yml",
            "configuration/invalid-empty-sequences.yml",
            "configuration/invalid-detectors.yml",
            "configuration/invalid-paths.yml",
            "configuration/invalid-no-substitution.yml",
            "configuration/invalid-direct-control.yml",
            "configuration/invalid-empty-waiver.yml",
            "configuration/invalid-waiver-suffix.yml",
            "configuration/invalid-anchor-alias.yml",
            "waiver/valid-nonempty.yml",
            "waiver/valid-empty.yml",
            "report/empty.json",
            "report/mixed.json",
            "report/empty.sarif",
            "report/mixed.sarif",
            "report/empty.txt",
            "report/active.txt",
            "report/unwaived.txt",
            "report/expired.txt",
            "report/mixed.txt",
            "report/repeated-equal.txt");

    private final Path repositoryRoot;
    private final Path resourceRoot;
    private final List<MatrixRow> rows;

    private DocumentationConsistencyHarness(
            Path repositoryRoot, Path resourceRoot, List<MatrixRow> rows) {
        this.repositoryRoot = repositoryRoot;
        this.resourceRoot = resourceRoot;
        this.rows = rows;
    }

    static DocumentationConsistencyHarness load() throws Exception {
        Path resources = classpathResourceRoot();
        return load(findRepositoryRoot(resources), resources);
    }

    private static DocumentationConsistencyHarness load(Path repository, Path resources)
            throws Exception {
        requireDirectory(repository);
        requireDirectory(resources);
        verifyResourceTree(resources);
        List<MatrixRow> matrixRows = parseMatrix(resources.resolve(MATRIX));
        DocumentationConsistencyHarness harness =
                new DocumentationConsistencyHarness(repository, resources, matrixRows);
        harness.verifyMatrixClosure();
        return harness;
    }

    void verifyClosedInventoryClassificationAndDocumentExamples() throws Exception {
        verifyDocumentTree();
        verifyMatrixClosure();
        verifyDocumentBindings();
        verifyDocumentClaims();
    }

    void verifyProductionControlParsersResolverAndBoundaries(Path root) throws Exception {
        Files.createDirectories(root);
        verifyConfigurationParserExamples();
        verifyWaiverParserExamples();
        verifyResolvedConfigurationExamples(root.resolve("examples"));
        verifyDetectorOrderAndExplicitLocation(root.resolve("selection"));
        verifyLimits(root.resolve("limits"));
        verifySupportedExtensions();
    }

    void verifyProductionJsonTextAndSarifRenderers(Path root) throws Exception {
        Files.createDirectories(root);
        ReportVectors vectors = createReportVectors(root.resolve("vectors"));
        verifyReportModel(vectors);
        verifyRendererOracles(vectors);
        verifyConfigurationResolvedFacades(vectors);
        verifyEscaping(root.resolve("escaping"));
        verifyFingerprintValueIndependence(
                root.resolve("fingerprint-value-independence"), vectors);
    }

    void verifyControlledExpectedRedFamilies(Path root) throws Exception {
        Files.createDirectories(root);
        expectMutationFailure(root, "missing", copy ->
                delete(copy.resources.resolve("report/empty.json")),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "bom", copy ->
                prependUtf8Bom(copy.resources.resolve("report/empty.txt")),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "invalid-utf8", copy ->
                writeInvalidUtf8(copy.resources.resolve("report/empty.txt")),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "carriage-return", copy ->
                insertCarriageReturn(copy.resources.resolve("report/empty.txt")),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "missing-final-lf", copy ->
                removeFinalLf(copy.resources.resolve("report/empty.txt")),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "duplicate", copy ->
                appendMatrixDuplicate(copy.resources.resolve(MATRIX)),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "schema", copy ->
                replace(copy.resources.resolve("report/empty.json"),
                        "fixtureguard.report.v1", "fixtureguard.report.v2"),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "configuration", copy ->
                replace(copy.resources.resolve("configuration/valid-minimal.yml"),
                        "schema: \"fixtureguard.config.v1\"", "schema: ["),
                copy -> copy.verifyProductionControlParsersResolverAndBoundaries(
                        root.resolve("configuration-run")));
        expectMutationFailure(root, "waiver", copy ->
                replace(copy.resources.resolve("waiver/valid-empty.yml"),
                        "{schema: \"fixtureguard.waivers.v1\", waivers: []}",
                        "{schema: ["),
                copy -> copy.verifyProductionControlParsersResolverAndBoundaries(
                        root.resolve("waiver-run")));
        expectMutationFailure(root, "detectors", copy ->
                replace(copy.repository.resolve("docs/reference/configuration-v1.md"),
                        "enabled set is exactly `email`,\n`payment_card`, and `iban`.",
                        "enabled set is exactly `email`,\n`iban`, and `payment_card`."),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "forbidden-field", copy ->
                replace(copy.resources.resolve("report/empty.json"),
                        "\"findings\":[]", "\"findings\":[],\"snippet\":\"forbidden\""),
                copy -> copy.verifyProductionJsonTextAndSarifRenderers(
                        root.resolve("forbidden-run")));
        expectMutationFailure(root, "renderer", copy ->
                mutateFirstByte(copy.resources.resolve("report/mixed.txt")),
                copy -> copy.verifyProductionJsonTextAndSarifRenderers(
                        root.resolve("renderer-run")));
        expectMutationFailure(root, "implemented-status", copy ->
                replace(copy.repository.resolve("docs/architecture.md"),
                        "- additional console behavior.",
                        "- additional console behavior; and\n- shaded-JAR packaging."),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "deferred-status", copy ->
                replace(copy.repository.resolve("docs/reference/text-report-v1.md"),
                        "No nominated canonical-text composition facade or\n"
                                + "installed-command launcher is implemented.",
                        "A nominated canonical-text composition facade and\n"
                                + "installed-command launcher are implemented."),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "false-clean", copy ->
                overwriteFile(
                        copy.resources.resolve("configuration/valid-minimal.yml"),
                        copy.resources.resolve("configuration/invalid-unknown-key.yml")),
                copy -> copy.verifyProductionControlParsersResolverAndBoundaries(
                        root.resolve("false-clean-run")));
        expectMutationFailure(root, "unauthorized", copy -> {
            Path unexpected = copy.repository.resolve("docs/reference/unexpected.md");
            Files.writeString(unexpected, "synthetic placeholder\n", UTF_8);
        }, DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "status-missing", copy ->
                delete(copy.repository.resolve("docs/current-status.md")),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectCurrentStatusMutation(root, "status-authoritative",
                "It is non-authoritative and subordinate",
                "It is authoritative and may override");
        expectCurrentStatusMutation(root, "status-implemented-contradiction",
                "implements only D024's credential-free, non-live",
                "does not implement D024's credential-free, non-live");
        expectCurrentStatusMutation(root, "status-staging-lifecycle-contradiction",
                "Issue #324 implements the bounded D030 staging-attempt lifecycle owner",
                "Issue #324 does not implement the bounded D030 staging-attempt lifecycle owner");
        expectCurrentStatusMutation(root, "status-deferred-contradiction",
                "validation remain unperformed.",
                "are implemented and complete.");
        expectCurrentStatusMutation(root, "status-recovery-contradiction",
                "recovery lifecycle and the subsequent reconciliation are\n  complete.",
                "recovery lifecycle and the subsequent reconciliation are\n  incomplete.");
        expectCurrentStatusMutation(root, "status-readiness-contradiction",
                "Repository-local or\nhosted-CI success likewise does not establish those states.",
                "Repository-local or\nhosted-CI success establishes release, publication, audit, readiness, and GA status.");
        expectMatrixRowMutationFailure(root, "status-duplicate-role", "document-readme", row ->
                new MatrixRow(
                        row.id(), row.source(), "status", row.kind(),
                        "canonical-current-status", row.resource()),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "status-shared-literal-dependency", copy ->
                append(copy.repository.resolve("docs/current-status.md"),
                        "D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice.\n"),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "decisions-status-ledger", copy ->
                append(copy.repository.resolve("docs/decisions.md"),
                        "# Current project status\n\nSynthetic placeholder mutable status ledger.\n"),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "milestone-status-ledger", copy ->
                append(copy.repository.resolve("docs/milestones/first-ga.md"),
                        "## Mutable completion status\n\nD024 is `CANDIDATE_FROZEN`.\n"),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "milestone-implementation-ledger", copy ->
                append(copy.repository.resolve("docs/milestones/first-ga.md"),
                        "## Implementation status\n\n"
                                + "Core implements a synthetic placeholder capability.\n"),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectMutationFailure(root, "d024-installed-row", copy ->
                replace(copy.repository.resolve("docs/milestones/first-ga.md"),
                        "- Installed-launcher integration tests are not applicable to first GA under\n"
                                + "  D024 and are non-blocking unless a later decision selects installed-command\n"
                                + "  delivery.",
                        "- Installed-launcher integration tests are complete."),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
        expectD024DecisionMutation(root, "d024-decision-evidence", "#### Previous decision",
                "#### Missing previous decision");
        expectD024DecisionMutation(root, "d024-family-a-installed",
                "Family A uses `0.1.0`, channel-minimum trust, repository public only for\n"
                        + "release, and no installed command.",
                "Family A requires an installed command.\n");
        expectD024DecisionMutation(root, "d024-identity-tag",
                "Git tag: unsigned annotated `v1.0.0`",
                "Git tag: moving lightweight `v1.0.0`");
        expectD024DecisionMutation(root, "d024-identity-asset",
                "`fixtureguard-cli-1.0.0.jar.sha256`, containing exactly",
                "`fixtureguard-cli-latest.jar.sha256`, approximately containing");
        expectD024DecisionMutation(root, "d024-central-closure",
                "`dev.fixtureguard:fixtureguard-parent:1.0.0` as the",
                "`dev.fixtureguard:fixtureguard-maven-plugin:1.0.0` as the only coordinate; the");
        expectD024DecisionMutation(root, "d024-external-parent-support",
                "Using `fixtureguard-parent` as another project's parent is unsupported.",
                "Using `fixtureguard-parent` as another project's parent is supported.");
        expectD024DecisionMutation(root, "d024-audit-inventory",
                "Actions workflows and the complete run history, logs, summaries, artifacts,",
                "current Actions workflows only,");
        expectD024DecisionMutation(root, "d024-attestation-exception",
                "unless execution independently proves private-repository\n"
                        + "attestation eligibility, exact-candidate provenance, and later public\n"
                        + "retrievability and verification",
                "before the repository becomes public");
        expectD024DecisionMutation(root, "d024-irreversible-gate",
                "The irreversible Central publish transition is forbidden unless all of the",
                "The irreversible Central publish transition is permitted before any of the");
        expectD024DecisionMutation(root, "d024-pgp-keyserver",
                "independently retrieve it from the recorded server into a clean keyring",
                "trust the upload response");
        expectD024DecisionMutation(root, "d024-full-fingerprint",
                "derive its normalized full public fingerprint, and require equality",
                "use a short key identifier without equality verification");
        expectD024DecisionMutation(root, "d024-pgp-backup-revocation",
                "A protected encrypted offline backup and a\n"
                        + "separately protected revocation certificate are created and verified before\n"
                        + "release.",
                "No offline backup or revocation certificate is required.\n");
        expectD024DecisionMutation(root, "d024-compromise-procedure",
                "Rotation or suspected compromise requires this sequence:",
                "Rotation or suspected compromise has no selected procedure:");
        expectD024DecisionMutation(root, "d024-state-published-pending",
                "`CENTRAL_PUBLISHED_RESOLUTION_PENDING`",
                "`CENTRAL_PUBLIC_VERIFIED`");
        expectD024DecisionMutation(root, "d024-local-candidate-products",
                "Credential-free local tooling can explicitly build and validate exact `1.0.0` candidate artifacts from actual reactor products",
                "Credentialed tooling fabricates component content");
        expectD024DecisionMutation(root, "d024-local-channel-separation",
                "separated Central Maven-layout archive and GitHub CLI pair with synthetic signature evidence",
                "one mixed Central and GitHub archive");
        expectD024DecisionMutation(root, "d024-no-state-transition",
                "makes no visibility, public-capability, candidate-freeze, credential, real-key, hosted-channel, external-validation, release, or GA transition",
                "advances directly to candidate freeze and GA");
        expectD024DecisionMutation(root, "d024-four-hour-threshold",
                "After a deployment reaches `PUBLISHED`, poll canonical Central resolution\n"
                        + "conservatively for up to the documented four-hour support threshold.",
                "After publication, use an unbounded observation interval.");
        expectD024DecisionMutation(root, "d024-no-apparent-missing-retry",
                "do not upload another deployment for the same version merely because a\n"
                        + "  coordinate or file appears missing.",
                "upload another deployment whenever a coordinate appears missing.\n");
        expectD024DecisionMutation(root, "d024-incomplete-observation-success",
                "Portal\n"
                        + "`PUBLISHED`, a webhook, search result, mirror, or one local resolution is not\n"
                        + "complete-publication evidence.",
                "A webhook, search result, or one local resolution proves complete publication.\n");
        expectD024DecisionMutation(root, "d024-support-exact-gavs",
                "written Central Support confirmation that those exact GAVs were not published\n"
                        + "and that a new deployment containing them will not conflict with Central\n"
                        + "immutability",
                "an informal assumption that a retry is safe");
        expectD024DecisionMutation(root, "d024-indeterminate-next-patch",
                "Freeze it permanently and recover through\n"
                        + "the next patch version.",
                "Reuse the same version in another deployment.\n");
        expectD024DecisionMutation(root, "d024-support-or-unresolved-ga",
                "Support contact alone does\n"
                        + "not complete publication, authorize mutation, or make the version GA.",
                "Support contact or unresolved public state makes the version GA.\n");
        expectD024DecisionMutation(root, "d024-adopted-lifecycle",
                "The change adopted by merging D024", "The proposal remains non-authoritative");
    }

    private void expectCurrentStatusMutation(
            Path root, String label, String existing, String replacement) throws Exception {
        expectMutationFailure(root, label, copy ->
                replace(copy.repository.resolve("docs/current-status.md"), existing, replacement),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
    }

    private void expectD024DecisionMutation(
            Path root, String label, String existing, String replacement) throws Exception {
        expectMutationFailure(root, label, copy ->
                replaceInD024Decision(
                        copy.repository.resolve("docs/decisions.md"), existing, replacement),
                DocumentationConsistencyHarness::verifyClosedInventoryClassificationAndDocumentExamples);
    }

    private static Map<String, String> documents() {
        LinkedHashMap<String, String> values = new LinkedHashMap<>();
        values.put("README.md", "navigation");
        values.put("CODEX.md", "navigation");
        values.put("docs/current-status.md", "status");
        values.put("docs/decisions.md", "authority");
        values.put("docs/architecture.md", "authority");
        values.put("docs/milestones/first-ga.md", "authority");
        values.put("docs/reference/scan-contract.md", "reference");
        values.put("docs/reference/public-contracts.md", "reference");
        values.put("docs/reference/privacy-and-fingerprints.md", "reference");
        values.put("docs/reference/configuration-v1.md", "reference");
        values.put("docs/reference/waiver-file-v1.md", "reference");
        values.put("docs/reference/report-schema-v1.md", "reference");
        values.put("docs/reference/text-report-v1.md", "reference");
        values.put("docs/reference/sarif-report-v1.md", "reference");
        values.put("docs/reference/cli.md", "reference");
        values.put("docs/reference/maven-plugin.md", "reference");
        return Map.copyOf(values);
    }

    private static Map<String, List<List<String>>> fenceSources() {
        LinkedHashMap<String, List<List<String>>> values = new LinkedHashMap<>();
        values.put("README.md", List.of(
                List.of("locked-command-surface"),
                List.of("build-and-local-validation-reactor"),
                List.of("build-and-local-validation-validation")));
        values.put("CODEX.md", List.of(List.of("common-local-validation")));
        values.put("docs/decisions.md", List.of(
                List.of("D002-planned-module-architecture"),
                List.of("D003-first-ga-input-boundary"),
                List.of("D007-cli-and-exit-behavior"),
                List.of("D013-implementation-status"),
                List.of("D014-synthetic-probe-build"),
                List.of("D014-synthetic-probe-compile"),
                List.of("D014-synthetic-probe-run"),
                List.of("D017-configuration-example"),
                List.of("D017-waiver-example"),
                List.of("D019-text-header-template"),
                List.of("D019-text-finding-template"),
                List.of("D020-version-template"),
                List.of("D020-diagnostic-template"),
                List.of("D020-diagnostic-categories"),
                List.of(
                        "D021-supported-lifecycle-binding",
                        "D021-supported-lifecycle-binding-values"),
                List.of("D021-config-parameter", "D021-config-parameter-value"),
                List.of("D021-config-property", "D021-config-property-value"),
                List.of("D021-runtime-ownership"),
                List.of("D021-finding-result"),
                List.of("D023-selected-command-grammar"),
                List.of("D023-selected-argument-arrays"),
                List.of("bootstrap-authority-boundary")));
        values.put("docs/architecture.md", List.of(
                List.of("dependency-direction"),
                List.of("processing-and-data-boundaries")));
        values.put("docs/reference/scan-contract.md", List.of(
                List.of("supported-text-formats")));
        values.put("docs/reference/public-contracts.md", List.of(
                List.of("cli-surface"),
                List.of("report-contract-model"),
                List.of("report-contract-json-renderer")));
        values.put("docs/reference/configuration-v1.md", List.of(
                List.of("command-grammar"),
                List.of("valid-examples-1"),
                List.of("valid-examples-2"),
                List.of("valid-examples-3"),
                List.of("invalid-examples-1"),
                List.of("invalid-examples-2"),
                List.of("invalid-examples-3"),
                List.of("invalid-examples-4"),
                List.of("invalid-examples-5"),
                List.of("invalid-examples-6"),
                List.of("invalid-examples-7"),
                List.of("invalid-examples-8"),
                List.of("invalid-examples-9"),
                List.of("invalid-examples-10"),
                List.of("invalid-examples-11")));
        values.put("docs/reference/waiver-file-v1.md", List.of(
                List.of("valid-examples-1"),
                List.of("valid-examples-2")));
        values.put("docs/reference/report-schema-v1.md", List.of(
                List.of("canonical-examples-empty"),
                List.of("canonical-examples-mixed")));
        values.put("docs/reference/text-report-v1.md", List.of(
                List.of("exact-line-grammar-header"),
                List.of("exact-line-grammar-finding"),
                List.of("exact-complete-outputs-empty"),
                List.of("exact-complete-outputs-active"),
                List.of("exact-complete-outputs-unwaived"),
                List.of("exact-complete-outputs-expired"),
                List.of("exact-complete-outputs-mixed"),
                List.of("exact-complete-outputs-repeated-equal")));
        values.put("docs/reference/sarif-report-v1.md", List.of(
                List.of("result-mapping"),
                List.of("canonical-examples-empty"),
                List.of("canonical-examples-mixed")));
        values.put("docs/reference/cli.md", List.of(
                List.of("commands"),
                List.of("version-output"),
                List.of("diagnostic-byte-grammar"),
                List.of("diagnostic-category-inventory")));
        values.put("docs/reference/maven-plugin.md", List.of(
                List.of(
                        "supported-lifecycle-binding",
                        "supported-lifecycle-binding-values"),
                List.of(
                        "explicit-configuration-parameter",
                        "explicit-configuration-filename"),
                List.of(
                        "explicit-configuration-property",
                        "explicit-configuration-property-value"),
                List.of("runtime-ownership-and-clock"),
                List.of("finding-result"),
                List.of("incomplete-and-error-mapping"),
                List.of("tool-failure-mapping")));
        return Map.copyOf(values);
    }

    private static Path classpathResourceRoot() throws URISyntaxException {
        URL resource = DocumentationConsistencyHarness.class.getClassLoader()
                .getResource(RESOURCE_ROOT);
        require(resource != null && "file".equals(resource.getProtocol()));
        return Path.of(resource.toURI()).toAbsolutePath().normalize();
    }

    private static Path findRepositoryRoot(Path start) throws IOException {
        Path candidate = start;
        for (int depth = 0; depth < 10 && candidate != null; depth++) {
            if (Files.isRegularFile(candidate.resolve("fixtureguard-core/pom.xml"), NOFOLLOW_LINKS)
                    && Files.isRegularFile(candidate.resolve("docs/decisions.md"), NOFOLLOW_LINKS)) {
                return candidate;
            }
            candidate = candidate.getParent();
        }
        throw failure();
    }

    private static void verifyResourceTree(Path resources) throws Exception {
        TreeSet<String> actualFiles = new TreeSet<>();
        TreeSet<String> actualDirectories = new TreeSet<>();
        try (Stream<Path> paths = Files.walk(resources)) {
            for (Path path : paths.toList()) {
                BasicFileAttributes attributes =
                        Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
                require(!attributes.isSymbolicLink());
                String relative = portable(resources.relativize(path));
                if (relative.isEmpty()) {
                    require(attributes.isDirectory());
                } else if (attributes.isDirectory()) {
                    actualDirectories.add(relative);
                } else {
                    require(attributes.isRegularFile());
                    actualFiles.add(relative);
                }
            }
        }
        require(actualDirectories.equals(Set.of("configuration", "report", "waiver")));
        require(actualFiles.equals(new TreeSet<>(RESOURCE_PATHS)));
        for (String resource : RESOURCE_PATHS) {
            strictText(resources.resolve(resource));
        }
    }

    private static List<MatrixRow> parseMatrix(Path matrix) throws Exception {
        byte[] bytes = Files.readAllBytes(matrix);
        require(lowerHex(MessageDigest.getInstance("SHA-256").digest(bytes))
                .equals(MATRIX_SHA256));
        String text = strictText(bytes);
        String[] lines = text.substring(0, text.length() - 1).split("\n", -1);
        require(lines.length == 98 && MATRIX_HEADER.equals(lines[0]));
        ArrayList<MatrixRow> parsed = new ArrayList<>();
        HashSet<String> identifiers = new HashSet<>();
        for (int index = 1; index < lines.length; index++) {
            String[] fields = lines[index].split("\\|", -1);
            require(fields.length == 6);
            for (int field = 0; field < 5; field++) {
                require(!fields[field].isEmpty());
            }
            require(identifiers.add(fields[0]));
            require(CLASSIFICATIONS.contains(fields[2]));
            require(KINDS.contains(fields[3]));
            require(EXPECTATIONS.contains(fields[4]));
            parsed.add(new MatrixRow(
                    fields[0], fields[1], fields[2], fields[3], fields[4], fields[5]));
        }
        return List.copyOf(parsed);
    }

    private void verifyMatrixClosure() {
        require(rows.size() == 97);
        LinkedHashMap<String, String> documentRows = new LinkedHashMap<>();
        HashSet<String> matrixResources = new HashSet<>();
        HashSet<String> matrixExpectations = new HashSet<>();
        int documents = 0;
        int components = 0;
        int runnableResources = 0;
        for (MatrixRow row : rows) {
            String sourcePath = sourcePath(row.source());
            require(DOCUMENTS.containsKey(sourcePath));
            matrixExpectations.add(row.expectation());
            switch (row.kind()) {
                case "document" -> {
                    documents++;
                    require(row.resource().isEmpty());
                    require(documentRows.putIfAbsent(sourcePath, row.classification()) == null);
                    String expectedDocumentExpectation =
                            "status".equals(row.classification())
                                    ? "canonical-current-status"
                                    : "docs/milestones/first-ga.md".equals(sourcePath)
                                            ? "gate-definition"
                                            : "monitored";
                    require(row.expectation().equals(expectedDocumentExpectation));
                }
                case "component" -> {
                    components++;
                    require(row.resource().isEmpty());
                    require(row.source().contains("#"));
                }
                case "configuration", "waiver", "json", "text", "sarif" -> {
                    runnableResources++;
                    require("normative-runnable".equals(row.classification()));
                    require(!row.resource().isEmpty());
                    require(matrixResources.add(row.resource()));
                }
                default -> throw failure();
            }
        }
        require(documents == 16 && components == 55 && runnableResources == 26);
        require(rows.stream()
                .filter(row -> "status".equals(row.classification()))
                .map(row -> row.source())
                .toList()
                .equals(List.of("docs/current-status.md")));
        require(documentRows.equals(DOCUMENTS));
        require(matrixExpectations.equals(EXPECTATIONS));
        require(matrixResources.equals(new HashSet<>(RESOURCE_PATHS.subList(1, RESOURCE_PATHS.size()))));
    }

    private void verifyDocumentTree() throws Exception {
        for (String document : DOCUMENTS.keySet()) {
            requireRegular(repositoryRoot.resolve(document));
            strictText(repositoryRoot.resolve(document));
        }
        require(listEntryNames(repositoryRoot.resolve("docs"))
                .equals(Set.of(
                        "architecture.md", "current-status.md", "decisions.md", "guides",
                        "milestones", "reference")));
        require(listEntryNames(repositoryRoot.resolve("docs/milestones"))
                .equals(Set.of("first-ga.md")));
        require(listEntryNames(repositoryRoot.resolve("docs/reference"))
                .equals(Set.of(
                        "cli.md", "configuration-v1.md", "maven-plugin.md",
                        "privacy-and-fingerprints.md", "public-contracts.md",
                        "report-schema-v1.md", "sarif-report-v1.md", "scan-contract.md",
                        "text-report-v1.md", "waiver-file-v1.md")));
    }

    private void verifyDocumentBindings() throws Exception {
        HashSet<String> boundIdentifiers = new HashSet<>();
        int fenceCount = 0;
        int multiplyClassifiedFenceCount = 0;
        for (String documentPath : DOCUMENTS.keySet()) {
            List<MarkdownFence> fences = markdownFences(document(documentPath));
            List<List<String>> expectedSources =
                    FENCE_SOURCES.getOrDefault(documentPath, List.of());
            require(fences.size() == expectedSources.size());
            fenceCount += fences.size();
            for (int index = 0; index < fences.size(); index++) {
                MarkdownFence fence = fences.get(index);
                List<String> sourceFragments = expectedSources.get(index);
                require(sourceFragments.size() == 1 || sourceFragments.size() == 2);
                if (sourceFragments.size() == 2) {
                    multiplyClassifiedFenceCount++;
                }
                for (String sourceFragment : sourceFragments) {
                    MatrixRow row = soleRowForSource(documentPath + "#" + sourceFragment);
                    require(boundIdentifiers.add(row.id()));
                    if (row.resource().isEmpty()) {
                        require("component".equals(row.kind()));
                        verifyComponentExpectation(row, fence.body());
                    } else {
                        verifyRunnableBinding(row, fence);
                    }
                }
            }
        }
        bindProseComponent(
                boundIdentifiers,
                "docs/reference/waiver-file-v1.md#invalid-examples-by-category",
                "non-runnable-fragments",
                "## Invalid examples by category\n");
        bindProseComponent(
                boundIdentifiers,
                "docs/reference/sarif-report-v1.md#repository-relative-uri-mapping",
                "non-output-example",
                "## Repository-relative URI mapping\n");
        require(fenceCount == 73);
        require(multiplyClassifiedFenceCount == 6);
        require(boundIdentifiers.size() == 81);
        require(rows.stream()
                .filter(row -> !"document".equals(row.kind()))
                .allMatch(row -> boundIdentifiers.contains(row.id())));
    }

    private MatrixRow soleRowForSource(String source) {
        List<MatrixRow> matches = rows.stream()
                .filter(row -> source.equals(row.source()))
                .toList();
        require(matches.size() == 1);
        return matches.getFirst();
    }

    private void verifyRunnableBinding(MatrixRow row, MarkdownFence fence) throws Exception {
        require("normative-runnable".equals(row.classification()));
        require(expectedRunnableExpectation(row.resource()).equals(row.expectation()));
        require(language(row.resource()).equals(fence.language()));
        require(strictText(resourceRoot.resolve(row.resource())).equals(fence.body()));
    }

    private void bindProseComponent(
            Set<String> boundIdentifiers,
            String source,
            String expectation,
            String exactHeading)
            throws Exception {
        MatrixRow row = soleRowForSource(source);
        require("component".equals(row.kind()));
        require(row.resource().isEmpty());
        require(expectation.equals(row.expectation()));
        require(occurrences(document(sourcePath(source)), exactHeading) == 1);
        require(boundIdentifiers.add(row.id()));
    }

    private static void verifyComponentExpectation(MatrixRow row, String body) {
        require(!body.isEmpty() && body.endsWith("\n"));
        switch (row.expectation()) {
            case "dependency-direction" -> requireContains(body, "fixtureguard-core");
            case "supported-extension-inventory" -> require(
                    body.equals(".json .yaml .yml .xml .properties .csv .txt .http .sql\n"));
            case "historical-command-grammar", "public-form-grammar" ->
                    requireContains(body, "fixtureguard");
            case "contract-not-installed" -> requireContains(body, "fixtureprivacylint");
            case "historical-commit-subject" -> require(
                    occurrences(body.substring(0, body.length() - 1), "\n") == 0);
            case "historical-probe-command" -> require(
                    body.contains("./mvnw") || body.contains("javac") || body.contains("head -c"));
            case "canonical-structural-copy" -> requireContains(body, "schema:");
            case "non-output-template" -> require(
                    body.contains("fixtureguard.text.v1") || body.contains("finding detectorId"));
            case "substitution-template" -> {
                requireContains(body, "<");
                requireContains(body, ">");
            }
            case "closed-token-inventory" -> {
                requireContains(body, "malformed-usage");
                requireContains(body, "tool-failure");
            }
            case "normative-binding-with-illustrative-values",
                    "illustrative-id-and-filename" -> requireContains(body, "<execution");
            case "normative-parameter-with-illustrative-value" ->
                    requireContains(body, "<config>");
            case "illustrative-filename" -> requireContains(body, "fixtureguard.yml");
            case "normative-property-with-illustrative-value" -> requireContains(body,
                    row.source().startsWith("docs/decisions.md#")
                            ? "-Dfixtureguard.config"
                            : "-Dfixtureprivacylint.config");
            case "exact-exception-template" -> requireContains(body, "MojoFailureException");
            case "argument-array-grammar" -> requireContains(body, "check, --config");
            case "implemented-topology" -> requireContains(body, "fixtureguard-core");
            case "repository-local-commands" -> {
                requireContains(body, "./mvnw");
                requireContains(body, "scripts/");
            }
            case "illustrative-flow" -> requireContains(body, "->");
            case "public-api-signature" -> requireContains(body, "public final class");
            case "non-output-fragment" -> requireContains(body, "fgfp1");
            case "exact-diagnostic-template" ->
                    requireContains(body, "fixtureguard.diagnostic.v1");
            default -> throw failure();
        }
    }

    private void verifyDocumentClaims() throws Exception {
        String currentStatus = document("docs/current-status.md");
        String normalizedCurrentStatus = normalizedWhitespace(currentStatus);
        for (String heading : List.of(
                "# Current project status",
                "## Implemented capabilities",
                "## Deferred capabilities",
                "## Recovery and lifecycle state",
                "## Repository-local validation and process evidence",
                "## Current blockers and sequencing",
                "## Release, publication, and readiness state")) {
            require(occurrences(currentStatus, heading + "\n") == 1);
        }
        for (String required : List.of(
                "sole canonical checked-in summary of FixtureGuard's project-wide mutable status",
                "It is non-authoritative and subordinate to `AGENTS.md`, adopted decisions",
                "Implementation, tests, guards, and CI are evidence; they do not create authority or override those sources",
                "a fail-closed reconciliation defect: stop, preserve the higher authority",
                "never authenticates its containing commit as the authoritative repository head",
                "The Issue #140 candidate tool implements only D024's credential-free, non-live candidate assembly and validation slice from real reactor products",
                "Issue #323 implements D028's deterministic manifest/tree identities, exact approved-source byte and mode preservation, bounded private provenance construction, and an independent read-only verifier",
                "Focused qualification uses only synthetic source repositories and establishes this component only",
                "Issue #324 implements the bounded D030 staging-attempt lifecycle owner for paired fresh roots, permanent abandonment and replacement, lifecycle-local evidence, and accepted-evidence custody",
                "It consumes Issue #323's interfaces, performs no stage-acceptance decision, and authorizes no physical cleanup",
                "Issue #463 implements the D024/D025 candidate-freeze tooling owner",
                "Its build step authenticates its inputs, compares the complete candidate-build closure with committed pins, and compares two offline sandboxed builds of an exact public source commit byte for byte into an unsigned inventory",
                "Its signing step is started by no other step and is for the Human key custodian to run with the Human's own GnuPG. Its verify-and-seal step uses the public key and no private key material",
                "The tooling never generates, imports, exports, reads, or stores a private key or passphrase; its tests use only transient synthetic keys",
                "No candidate-build D033 attempt, real-key signature, or frozen candidate exists, and the tooling establishes no D024 transition",
                "No release-target preflight, public-source commit creation, or push tooling is implemented; each such operation remains a separate Human-controlled action",
                "Issue #458 performed the release-target preflight, the public-source commit `ecddb721a8a8db6bb8135fecea5f3caa63202f02` with tree `30deda8c70b27a4b05be2ea438eb010702445986`",
                "Live release/channel preparation, real signing, publication, migration, and external commercial, client, or large-corpus validation remain unperformed",
                "The D027 Issue #152 recovery lifecycle and the subsequent reconciliation are complete",
                "D028 is adopted authority. Issue #148 completed only the D025 release-repository creation prerequisite",
                "Its bounded creation-time evidence recorded private visibility, a genuinely empty repository, and no imported Git or hosted history within that operation's evidence scope",
                "On 2026-12-10 the Human approved audit `PASS` for the hosted state of `AlloysP/fixtureguard-release` at commit `ecddb721a8a8db6bb8135fecea5f3caa63202f02`; Issue #454 record 7584218831 holds the audit and record 7584295754 holds that decision",
                "On 2026-12-10 at 13:23:29 UTC one visibility change made `AlloysP/fixtureguard-release` public; Issue #460 record 7587434575 holds the pre-action state and record 7587565610 holds the change and its readback",
                "No explicit build-attestation capability was proven: D040 (A6.5) retired it as a prerequisite of this state, although the historical D024 and D025 text still names it",
                "No automatic release attestation exists before publication",
                "CEP-006 is repository-local evidence grounded in the superior ordinary-repair authority in `AGENTS.md`; CEP-016 remains the bounded backup exception",
                "The D024 release state is `PUBLIC_CAPABILITY_VERIFIED` for the exact release-repository state read back on 2026-12-10 and for no other state. The development repository remains private",
                "This state authorizes no later step",
                "The checked-in default reactor, artifacts, and ordinary `fixtureprivacylint version` output remain `0.1.0-SNAPSHOT`",
                "No candidate freeze, real credential or key, tag, hosted release or asset upload, attestation, Central deployment or publication, external validation, release declaration, readiness, or GA transition is established",
                "Repository creation does not establish release, publication, audit, readiness, or GA status",
                "Repository-local or hosted-CI success likewise does not establish those states")) {
            requireContains(normalizedCurrentStatus, required);
        }
        rejectContains(normalizedCurrentStatus, "It is authoritative");
        rejectContains(normalizedCurrentStatus, "may override");
        rejectContains(currentStatus,
                "D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice");

        String readme = document("README.md");
        String codex = document("CODEX.md");
        requireContains(readme, "docs/current-status.md");
        requireContains(codex, "docs/current-status.md");
        for (String documentPath : DOCUMENTS.keySet()) {
            if (!"docs/current-status.md".equals(documentPath)) {
                rejectContains(document(documentPath), "# Current project status\n");
            }
        }
        for (String navigation : List.of(readme, codex)) {
            rejectContains(navigation,
                    "D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice");
        }

        String scan = document("docs/reference/scan-contract.md");
        requireContains(scan, ".json .yaml .yml .xml .properties .csv .txt .http .sql");
        requireContains(scan, "first-GA maximum is **8,388,608 bytes (8 MiB)**");
        requireContains(scan,
                "the implemented configuration-resolved pipeline, CLI mapping and planning, and D021 Maven adapter preserve that complete-scan boundary.");
        rejectContains(scan, "external error mapping and complete-scan integration remain future work");

        String configuration = document("docs/reference/configuration-v1.md");
        requireContains(configuration, "fixtureguard.config.v1");
        requireContains(configuration, "fixtureguard.waivers.v1");
        requireContains(configuration, "**1,048,576 encoded\nbytes (1 MiB)**");
        requireContains(configuration,
                "discovery, default-filename lookup, parent traversal");
        requireContains(configuration,
                "enabled set is exactly `email`,\n`payment_card`, and `iban`.");

        String report = document("docs/reference/report-schema-v1.md");
        requireContains(report,
                "| 1 | `schema` | string | Exactly `fixtureguard.report.v1`.");
        requireContains(report, "detectorId");
        requireContains(report, "waiverState");
        requireContains(report, "Unknown top-level members are forbidden");

        String cli = document("docs/reference/cli.md");
        requireContains(cli,
                "fixtureprivacylint check --config fixtureguard.yml\n"
                        + "fixtureprivacylint check --config fixtureguard.yml --format text\n"
                        + "fixtureprivacylint check --config fixtureguard.yml --format json\n"
                        + "fixtureprivacylint check --config fixtureguard.yml --format sarif\n"
                        + "fixtureprivacylint version\n");
        requireContains(cli,
                "malformed-usage\ninvalid-configuration\ninvalid-waiver\n"
                        + "unavailable-input\ninvalid-input\nunsupported-input\n"
                        + "incomplete-input\nno-supported-input\ntool-failure\n");
        requireContains(cli, "Omission is\nallowed and selects `text`");
        requireContains(cli, "Output-destination grammar, file writes");

        String maven = document("docs/reference/maven-plugin.md");
        requireContains(maven, "The sole first-GA Maven goal is `check`");
        requireContains(maven, "sole Maven user property is `fixtureprivacylint.config`");
        requireContains(maven, "calls Maven `Log.info` exactly once");
        requireContains(maven, "The plugin must not depend on `fixtureguard-cli`");
        requireContains(maven, "Maven remains D019 text-only");

        String architecture = document("docs/architecture.md");
        requireContains(architecture, "the package-stage shaded JAR");
        rejectContains(architecture, "- shaded-JAR packaging.");

        String decisions = document("docs/decisions.md");
        requireContains(normalizedWhitespace(decisions),
                "Project-wide mutable implementation, recovery, validation, release, and readiness state is recorded only in the non-authoritative [current-status summary](current-status.md). This register retains the adopted authority and its historical evidence; implementation, a guard, or CI cannot by itself satisfy a gate or reinterpret that authority.");
        requireContains(decisions, "Package-stage `java -jar` integration covers the packaged CLI");
        rejectContains(decisions, "Packaged-CLI behavior remains a future vector");
        rejectContains(decisions, "Neither adapter implements a command, parser, actual console");
        rejectContains(decisions,
                "Repository implementation status, separate from the historical decision records below:");
        verifyD024DecisionClaims(decisions);

        String publicContracts = document("docs/reference/public-contracts.md");
        requireContains(publicContracts,
                "Internal detector UTF-16 start/end offsets remain implementation-local transient inputs to the bounded coordinate conversion");
        requireContains(publicContracts, "The bounded implementation uses standard Java 21 SHA-256");
        rejectContains(publicContracts, "Future implementation uses standard Java 21 SHA-256");

        String privacy = document("docs/reference/privacy-and-fingerprints.md");
        requireContains(privacy, "the SARIF renderer uses `report is invalid`");
        requireContains(privacy, "implemented class-name and packaged-JAR default-console paths");
        rejectContains(privacy, "while the future default console remains byte-identical");

        String text = document("docs/reference/text-report-v1.md");
        requireContains(text, "The class-name and packaged-JAR\n"
                + "default-console paths use the separate caller-channel transport");
        requireContains(text, "No nominated canonical-text composition facade or\n"
                + "installed-command launcher is implemented.");
        rejectContains(text, "installed-command launcher are implemented");
        rejectContains(text, "runnable default-console command is implemented");

        String milestone = document("docs/milestones/first-ga.md");
        rejectContains(milestone, "## Mutable completion status\n");
        rejectContains(milestone, "## Implementation status\n");
        rejectContains(milestone, "## Remaining deferred contracts\n");
        rejectContains(milestone, "### Repository-local candidate status\n");
        rejectContains(milestone, "### Completed recovery lifecycle\n");
        rejectContains(milestone, "### Completed recovery lifecycle and reconciliation\n");
        rejectContains(milestone, "Core implements");
        rejectContains(milestone, "The CLI implements");
        rejectContains(milestone, "- [x] ");
        rejectContains(milestone, "- [ ] ");
        rejectContains(milestone,
                "D024 selects the release contract and the repository implements only its credential-free, non-live local candidate-assembly and validation slice");
        requireContains(milestone, "## Contract ownership and unselected scope\n");
        requireContains(milestone, "### Structural verification boundary\n");
        requireContains(normalizedWhitespace(milestone),
                "Project-wide mutable implementation, recovery, validation, blocker, release, and readiness facts are recorded only in the non-authoritative [current-status summary](../current-status.md). The gates and cut line below remain normative and do not derive authority from that summary.");
        requireContains(milestone,
                "- Documentation/config/report-schema consistency checks.");
        requireContains(milestone,
                "<!-- fixtureguard.first-ga-local-readiness.static-evidence.v1=complete -->");
        rejectContains(milestone,
                "fixtureguard.first-ga-local-readiness.static-evidence.v1=incomplete");
        for (String gateDefinition : List.of(
                "- Installed-launcher integration tests are not applicable to first GA under\n"
                        + "  D024 and are non-blocking unless a later decision selects installed-command\n"
                        + "  delivery.",
                "- Full Maven verification.",
                "- `scripts/privacy-check.sh` passes.",
                "- `scripts/docs-check.sh` passes.",
                "- `scripts/first-ga-local-readiness.sh` passes.")) {
            requireContains(milestone, gateDefinition);
        }
        requireContains(milestone,
                "fixtureguard.local-readiness.v1 outcome=local-prerequisites-complete");
        requireContains(milestone, "Repository-local verification is not GA readiness");
        requireContains(normalizedWhitespace(milestone),
                "The static marker above is a localized machine-readable gate input, not a project-wide status ledger.");
        requireContains(normalizedWhitespace(milestone),
                "D024 makes installed-command delivery unnecessary for first GA. Current pass results belong only in the [current-status summary](../current-status.md) and remain execution evidence rather than authority or durable completion claims.");

    }

    private static void verifyD024DecisionClaims(String decisions) {
        String d024 = soleMarkdownSection(decisions, D024_HEADING);
        String normalized = normalizedWhitespace(d024);

        for (String evidenceHeading : List.of(
                "#### Previous decision",
                "#### Proposed change",
                "#### Necessity",
                "#### Schedule impact",
                "#### Support and maintenance impact",
                "#### Compatibility or migration impact",
                "#### Required test changes",
                "#### Required documentation changes")) {
            require(occurrences(d024, evidenceHeading + "\n") == 1);
        }
        for (String sectionHeading : List.of(
                "### Decision change evidence",
                "### Checked-in facts, assumptions, and decision limits",
                "### Official platform evidence",
                "### End-to-end candidate comparison",
                "### Trust-profile comparison",
                "### Selected version, source, and artifact identity",
                "### Semantic Versioning and supported compatibility boundary",
                "### Repository visibility and privacy gate",
                "### Selected distribution and installed-command status",
                "### Checksums, signing, provenance, and credentials",
                "### Preparation and publication state machine",
                "### Fail-closed Central partial-publication recovery",
                "### Evidence stages, privacy, and final GA boundary")) {
            require(occurrences(d024, sectionHeading + "\n") == 1);
        }

        for (String required : List.of(
                "The change adopted by merging D024",
                "official primary sources below were accessed on 2026-08-03",
                "Family A uses `0.1.0`, channel-minimum trust, repository public only for release, and no installed command",
                "A — `0.1.0` channel minimum",
                "B — selected `1.0.0` attested/no-SBOM",
                "C — `1.0.0` maximum trust and launcher",
                "D — supported core and package-manager expansion",
                "T1 — channel minimum",
                "T2 — selected attested/no-SBOM",
                "T3 — signed-tag/SBOM maximum",
                "first public version is exactly `1.0.0` and uses one shared reactor version",
                "Git tag: unsigned annotated `v1.0.0`",
                "GitHub Release title are exactly `FixtureGuard 1.0.0`",
                "GitHub CLI asset: `fixtureguard-cli-1.0.0.jar`",
                "GitHub checksum asset: `fixtureguard-cli-1.0.0.jar.sha256`, containing exactly 64 lowercase hexadecimal SHA-256 characters, two ASCII spaces, the exact JAR basename, and one final LF, with no BOM or other line",
                "Central namespace: `dev.fixtureguard`, whose later ownership proof is control of `fixtureguard.dev`",
                "`dev.fixtureguard:fixtureguard-parent:1.0.0` as the reactor POM",
                "`dev.fixtureguard:fixtureguard-core:1.0.0` with real sources and Javadocs",
                "`dev.fixtureguard:fixtureguard-maven-plugin:1.0.0` with real sources and Javadocs",
                "Direct use of any `fixtureguard-core` package, class, constructor, method, field, or module is unsupported",
                "Using `fixtureguard-parent` as another project's parent is unsupported",
                "every branch, tag, ref, reachable commit, tree and blob, commit message, author identity, and other Git metadata",
                "open and closed issues and pull requests, comments, reviews, attachments, events, labels, milestones, and associated metadata",
                "Actions workflows and the complete run history, logs, summaries, artifacts, caches or other retained downloadable material and exposed metadata",
                "repository must be public before the first public GitHub Release",
                "unless execution independently proves private-repository attestation eligibility, exact-candidate provenance, and later public retrievability and verification",
                "irreversible Central publish transition is forbidden unless all of the following are affirmatively established",
                "Installed-command delivery is unnecessary for first GA and is deferred to a possible post-GA decision",
                "Central-mandated MD5 and SHA-1 checksums",
                "SHA-256 and SHA-512 for every Central artifact are additional FixtureGuard-selected requirements",
                "public key must be distributed to at least one then-current Central-supported keyserver before publication",
                "independently retrieve it from the recorded server into a clean keyring",
                "normalized full public fingerprint",
                "protected encrypted offline backup and a separately protected revocation certificate",
                "Rotation or suspected compromise requires this sequence",
                "halt signing and every publication mutation",
                "revoke or replace affected GitHub or Central credentials",
                "publish the PGP revocation through supported keyservers and independently verify its retrieval",
                "audit pending deployments, public GAVs, tags, releases, assets, attestations, and frozen digests",
                "publish a privacy-safe advisory when public trust can be affected",
                "provision, back up, distribute, and independently verify a replacement key only through a separate explicitly authorized objective",
                "use a new release version rather than replacing or re-signing existing public bytes",
                "No SBOM is required for first GA",
                "Credential-free local tooling can explicitly build and validate exact `1.0.0` candidate artifacts from actual reactor products",
                "separated Central Maven-layout archive and GitHub CLI pair with synthetic signature evidence",
                "makes no visibility, public-capability, candidate-freeze, credential, real-key, hosted-channel, external-validation, release, or GA transition",
                "After a deployment reaches `PUBLISHED`, poll canonical Central resolution conservatively for up to the documented four-hour support threshold",
                "freeze all further publication mutations",
                "do not upload another deployment for the same version merely because a coordinate or file appears missing",
                "written Central Support confirmation that those exact GAVs were not published and that a new deployment containing them will not conflict with Central immutability",
                "Without that written confirmation, the version is a visible non-GA partial/indeterminate publication",
                "Freeze it permanently and recover through the next patch version",
                "Portal `PUBLISHED`, a webhook, search result, mirror, or one local resolution is not complete-publication evidence",
                "Support contact alone does not complete publication, authorize mutation, or make the version GA",
                "Version, release, signing, provenance, visibility, and publication evidence must never be projected into a FixtureGuard report or diagnostic")) {
            requireContains(normalized, required);
        }

        for (String state : List.of(
                "`UNPREPARED`",
                "`VISIBILITY_AUDIT_PASSED`",
                "`PUBLIC_CAPABILITY_VERIFIED`",
                "`CANDIDATE_FROZEN`",
                "`BOTH_CHANNELS_PREPARED`",
                "`CENTRAL_VALIDATED`",
                "`CENTRAL_PUBLISHING`",
                "`CENTRAL_PUBLISHED_RESOLUTION_PENDING`",
                "`CENTRAL_PUBLIC_VERIFIED`",
                "`GITHUB_PUBLISHING`",
                "`BOTH_CHANNELS_PUBLIC_VERIFIED`",
                "`GA_ELIGIBLE`")) {
            require(occurrences(d024, state) == 1);
        }

        for (String officialSource : List.of(
                "https://docs.github.com/en/repositories/releasing-projects-on-github/about-releases",
                "https://docs.github.com/en/code-security/concepts/supply-chain-security/immutable-releases",
                "https://docs.github.com/en/actions/how-tos/secure-your-work/use-artifact-attestations/use-artifact-attestations",
                "https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/managing-repository-settings/setting-repository-visibility",
                "https://central.sonatype.org/publish/requirements/",
                "https://central.sonatype.org/publish/requirements/gpg/",
                "https://central.sonatype.org/register/namespace/",
                "https://central.sonatype.org/publish/publish-portal-api/",
                "https://central.sonatype.org/publish/requirements/immutability/",
                "https://central.sonatype.org/publish/generate-portal-token/",
                "https://central.sonatype.org/pages/support/")) {
            requireContains(d024, officialSource);
        }

        rejectContains(normalized, "D024 remains a proposal");
        rejectContains(normalized, "D024 is non-authoritative");
        rejectContains(normalized, "direct core Java consumption is supported");
        rejectContains(normalized, "repository is already public");
        rejectContains(normalized, "Portal `PUBLISHED` proves complete publication");
    }

    private String document(String relative) throws Exception {
        return strictText(repositoryRoot.resolve(relative));
    }

    private void verifyConfigurationParserExamples() throws Exception {
        ConfigurationV1 minimal = parseConfiguration("configuration/valid-minimal.yml");
        require(minimal.paths().equals(List.of("fixtures")));
        require(new ArrayList<>(minimal.detectorIds()).equals(DEFAULT_DETECTORS));
        require(minimal.waiverFile().isEmpty());

        ConfigurationV1 explicit = parseConfiguration("configuration/valid-explicit.yml");
        require(explicit.paths().equals(List.of("examples", "src/test/resources")));
        require(new ArrayList<>(explicit.detectorIds())
                .equals(List.of("email", "payment_card", "iban", "public_ipv4")));
        require(explicit.waiverFile().orElseThrow().equals("fixtureguard-waivers.yml"));

        ConfigurationV1 root = parseConfiguration("configuration/valid-root.yml");
        require(root.paths().equals(List.of(".")));
        require(new ArrayList<>(root.detectorIds()).equals(DEFAULT_DETECTORS));
        require(root.waiverFile().orElseThrow().equals("fixtureguard-waivers.yml"));

        Map<String, ControlDocumentError> invalid = Map.ofEntries(
                Map.entry("configuration/invalid-unknown-key.yml",
                        ControlDocumentError.INVALID_CONFIGURATION),
                Map.entry("configuration/invalid-duplicate-key.yml",
                        ControlDocumentError.INVALID_CONTROL_YAML),
                Map.entry("configuration/invalid-null-paths.yml",
                        ControlDocumentError.INVALID_CONFIGURATION),
                Map.entry("configuration/invalid-empty-sequences.yml",
                        ControlDocumentError.INVALID_CONFIGURATION),
                Map.entry("configuration/invalid-detectors.yml",
                        ControlDocumentError.INVALID_CONFIGURATION),
                Map.entry("configuration/invalid-paths.yml",
                        ControlDocumentError.INVALID_CONFIGURATION),
                Map.entry("configuration/invalid-no-substitution.yml",
                        ControlDocumentError.INVALID_CONFIGURATION),
                Map.entry("configuration/invalid-empty-waiver.yml",
                        ControlDocumentError.INVALID_CONFIGURATION),
                Map.entry("configuration/invalid-waiver-suffix.yml",
                        ControlDocumentError.INVALID_CONFIGURATION),
                Map.entry("configuration/invalid-anchor-alias.yml",
                        ControlDocumentError.INVALID_CONTROL_YAML));
        for (Map.Entry<String, ControlDocumentError> entry : invalid.entrySet()) {
            expectControlError(
                    () -> ControlDocumentParser.parseConfigurationV1(
                            Files.readAllBytes(resourceRoot.resolve(entry.getKey()))),
                    entry.getValue());
        }
        ConfigurationV1 direct = parseConfiguration("configuration/invalid-direct-control.yml");
        require(direct.paths().equals(List.of("fixtureguard.yml")));
    }

    private void verifyWaiverParserExamples() throws Exception {
        List<ExactFingerprintWaiver> nonempty = ControlDocumentParser.parseWaiverFileV1(
                Files.readAllBytes(resourceRoot.resolve("waiver/valid-nonempty.yml")));
        List<ExactFingerprintWaiver> empty = ControlDocumentParser.parseWaiverFileV1(
                Files.readAllBytes(resourceRoot.resolve("waiver/valid-empty.yml")));
        require(nonempty.size() == 1 && empty.isEmpty());
        expectFixedFailure(() -> nonempty.add(null));
        expectFixedFailure(() -> empty.add(null));
    }

    private ConfigurationV1 parseConfiguration(String resource) throws Exception {
        return ControlDocumentParser.parseConfigurationV1(
                Files.readAllBytes(resourceRoot.resolve(resource)));
    }

    private void verifyResolvedConfigurationExamples(Path root) throws Exception {
        Files.createDirectories(root);

        Path minimalRoot = Files.createDirectory(root.resolve("minimal"));
        Path minimalConfig = copyResource(
                "configuration/valid-minimal.yml", minimalRoot.resolve("fixtureguard.yml"));
        writePlaceholder(minimalRoot.resolve("fixtures/placeholder.txt"));
        ResolvedFixtureSelection minimal = ResolvedFixtureSelector.resolveAndLoad(minimalConfig);
        require(new ArrayList<>(minimal.detectorIds()).equals(DEFAULT_DETECTORS));
        require(minimal.waivers().isEmpty());
        require(fixturePaths(minimal).equals(List.of("fixtures/placeholder.txt")));

        Path explicitRoot = Files.createDirectory(root.resolve("explicit"));
        Path explicitConfig = copyResource(
                "configuration/valid-explicit.yml", explicitRoot.resolve("fixtureguard.yml"));
        copyResource("waiver/valid-empty.yml",
                explicitRoot.resolve("fixtureguard-waivers.yml"));
        writePlaceholder(explicitRoot.resolve("src/test/resources/placeholder.json"));
        writePlaceholder(explicitRoot.resolve("examples/placeholder.xml"));
        ResolvedFixtureSelection explicit = ResolvedFixtureSelector.resolveAndLoad(explicitConfig);
        require(new ArrayList<>(explicit.detectorIds())
                .equals(List.of("email", "payment_card", "iban", "public_ipv4")));
        require(explicit.waivers().isEmpty());
        require(fixturePaths(explicit).equals(List.of(
                "examples/placeholder.xml", "src/test/resources/placeholder.json")));

        Path rootRoot = Files.createDirectory(root.resolve("root"));
        Path rootConfig = copyResource(
                "configuration/valid-root.yml", rootRoot.resolve("fixtureguard.yml"));
        copyResource("waiver/valid-empty.yml", rootRoot.resolve("fixtureguard-waivers.yml"));
        writePlaceholder(rootRoot.resolve("placeholder.csv"));
        ResolvedFixtureSelection selectedRoot = ResolvedFixtureSelector.resolveAndLoad(rootConfig);
        require(fixturePaths(selectedRoot).equals(List.of("placeholder.csv")));
        require(selectedRoot.fixtures().stream().noneMatch(fixture ->
                fixture.relativePath().equals("fixtureguard.yml")
                        || fixture.relativePath().equals("fixtureguard-waivers.yml")));

        Path directRoot = Files.createDirectory(root.resolve("direct"));
        Path directConfig = copyResource(
                "configuration/invalid-direct-control.yml",
                directRoot.resolve("fixtureguard.yml"));
        expectSelectionError(
                () -> ConfigurationResolvedReportOrchestrator.createReport(
                        directConfig, REFERENCE_DATE),
                FixtureSelectionError.DIRECT_CONTROL_NOMINATION);
    }

    private void verifyDetectorOrderAndExplicitLocation(Path root) throws Exception {
        Files.createDirectories(root);
        byte[] allDetectors = ("schema: \"fixtureguard.config.v1\"\n"
                + "paths: [\"fixtures\"]\n"
                + "detectors: [\"fr_phone\", \"email\", \"public_ipv4\", "
                + "\"iban\", \"payment_card\"]\n").getBytes(UTF_8);
        ConfigurationV1 parsed = ControlDocumentParser.parseConfigurationV1(allDetectors);
        require(new ArrayList<>(parsed.detectorIds()).equals(DETECTORS));

        Path selected = Files.createDirectory(root.resolve("selected"));
        Path selectedConfig = copyResource(
                "configuration/valid-minimal.yml", selected.resolve("chosen.yml"));
        writePlaceholder(selected.resolve("fixtures/placeholder.txt"));
        Path ignored = Files.createDirectory(root.resolve("ignored"));
        copyResource("configuration/valid-minimal.yml", ignored.resolve("fixtureguard.yml"));
        writePlaceholder(ignored.resolve("fixtures/placeholder.txt"));
        require(ResolvedFixtureSelector.resolveAndLoad(selectedConfig).fixtures().size() == 1);
        expectSelectionError(
                () -> ResolvedFixtureSelector.resolveAndLoad(selected.resolve("missing.yml")),
                FixtureSelectionError.MISSING_CONTROL_INPUT);

        Path all = Files.createDirectory(root.resolve("all-detectors"));
        write(
                all,
                "fixtures/all.txt",
                String.join(
                                "\n",
                                emailCandidate(),
                                paymentCardCandidate(),
                                ibanCandidate(),
                                ipv4Candidate(),
                                frenchPhoneCandidate())
                        + "\n");
        Path allConfiguration = writeConfiguration(
                all, List.of("fixtures/all.txt"), DETECTORS, null);
        CanonicalReportV1 allDetectorReport =
                ConfigurationResolvedReportOrchestrator.createReport(
                        allConfiguration, REFERENCE_DATE);
        require(allDetectorReport.findings().stream()
                .map(EvaluatedFinding::detectorId)
                .toList()
                .equals(DETECTORS));
    }

    private void verifyLimits(Path root) throws Exception {
        Files.createDirectories(root);
        byte[] atControlLimit = paddedValidConfiguration(CONTROL_LIMIT);
        require(ControlDocumentParser.parseConfigurationV1(atControlLimit)
                .paths().equals(List.of("fixtures")));
        byte[] aboveControlLimit = Arrays.copyOf(atControlLimit, CONTROL_LIMIT + 1);
        aboveControlLimit[aboveControlLimit.length - 1] = '\n';
        expectControlError(
                () -> ControlDocumentParser.parseConfigurationV1(aboveControlLimit),
                ControlDocumentError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT);

        Path repository = Files.createDirectory(root.resolve("fixture"));
        Path configuration = repository.resolve("fixtureguard.yml");
        Files.writeString(configuration,
                "schema: \"fixtureguard.config.v1\"\npaths: [\"fixture.txt\"]\n", UTF_8);
        Path fixture = repository.resolve("fixture.txt");
        byte[] exact = new byte[FIXTURE_LIMIT];
        Arrays.fill(exact, (byte) 'x');
        exact[exact.length - 1] = '\n';
        Files.write(fixture, exact);
        require(ResolvedFixtureSelector.resolveAndLoad(configuration).fixtures().size() == 1);
        Files.write(fixture, new byte[] {'x'}, java.nio.file.StandardOpenOption.APPEND);
        expectSelectionError(
                () -> ResolvedFixtureSelector.resolveAndLoad(configuration),
                FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT);
    }

    private void verifySupportedExtensions() throws Exception {
        Path configuration = repositoryRoot.resolve(
                "fixtureguard-core/src/test/resources/golden-corpus/cases/"
                        + "default-clean/repository/fixtureguard.yml");
        ResolvedFixtureSelection selection = ResolvedFixtureSelector.resolveAndLoad(configuration);
        HashSet<String> suffixes = new HashSet<>();
        selection.fixtures().forEach(fixture -> suffixes.add(suffix(fixture.relativePath())));
        require(suffixes.equals(EXTENSIONS));
        require(selection.fixtures().size() == 9);
    }

    private static byte[] paddedValidConfiguration(int size) {
        byte[] prefix = ("schema: \"fixtureguard.config.v1\"\n"
                + "paths: [\"fixtures\"]\n#").getBytes(UTF_8);
        require(prefix.length + 1 < size);
        byte[] value = new byte[size];
        System.arraycopy(prefix, 0, value, 0, prefix.length);
        Arrays.fill(value, prefix.length, value.length - 1, (byte) 'p');
        value[value.length - 1] = '\n';
        return value;
    }

    private ReportVectors createReportVectors(Path root) throws Exception {
        Files.createDirectories(root);

        CanonicalReportV1 empty = CanonicalReportV1.create(List.of());

        Path repository = Files.createDirectory(root.resolve("repository"));
        write(repository, "a/b.txt", "\n  " + ipv4Candidate());
        write(repository, "fixtures/example.json", emailCandidate());
        write(
                repository,
                "fixtures/échantillon.txt",
                "\n".repeat(16) + " ".repeat(8) + frenchPhoneCandidate());

        List<String> nominations = List.of(
                "fixtures/échantillon.txt", "fixtures/example.json", "a/b.txt");
        List<String> detectorIds = List.of("email", "fr_phone", "public_ipv4");
        Path configuration = writeConfiguration(
                repository, nominations, detectorIds, null);
        CanonicalReportV1 unwaivedSource =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        require(unwaivedSource.findings().size() == 3);

        EvaluatedFinding ipv4 = finding(unwaivedSource, "public_ipv4");
        EvaluatedFinding phone = finding(unwaivedSource, "fr_phone");
        writeWaiverFile(
                repository,
                List.of(
                        new WaiverVector(ipv4.fingerprint(), "2030-04-30"),
                        new WaiverVector(phone.fingerprint(), "2029-12-31")));
        configuration = writeConfiguration(
                repository, nominations, detectorIds, "policy/waivers.yml");

        CanonicalReportV1 mixed = ConfigurationResolvedReportOrchestrator.createReport(
                configuration, REFERENCE_DATE);
        require(mixed.findings().size() == 3);
        EvaluatedFinding active = finding(mixed, "public_ipv4");
        EvaluatedFinding unwaived = finding(mixed, "email");
        EvaluatedFinding expired = finding(mixed, "fr_phone");

        return new ReportVectors(
                configuration,
                empty,
                CanonicalReportV1.create(List.of(active)),
                CanonicalReportV1.create(List.of(unwaived)),
                CanonicalReportV1.create(List.of(expired)),
                mixed,
                CanonicalReportV1.create(List.of(unwaived, unwaived)));
    }

    private static void verifyReportModel(ReportVectors vectors) {
        require("fixtureguard.report.v1".equals(vectors.empty().schema()));
        require(vectors.empty().findings().isEmpty());
        require(vectors.empty().isClean());
        require(vectors.active().isClean());
        require(!vectors.unwaived().isClean());
        require(!vectors.expired().isClean());
        require(!vectors.mixed().isClean());
        require(!vectors.repeatedEqual().isClean());

        List<EvaluatedFinding> findings = vectors.mixed().findings();
        require(findings.size() == 3);
        require(findings.stream().map(EvaluatedFinding::detectorId).toList()
                .equals(List.of("public_ipv4", "email", "fr_phone")));
        require(findings.stream().map(EvaluatedFinding::waiverState).toList()
                .equals(List.of(
                        EvaluatedFinding.WaiverState.ACTIVE,
                        EvaluatedFinding.WaiverState.UNWAIVED,
                        EvaluatedFinding.WaiverState.EXPIRED)));
        require(findings.stream().map(EvaluatedFinding::repositoryRelativePath).toList()
                .equals(List.of(
                        "a/b.txt", "fixtures/example.json", "fixtures/échantillon.txt")));
        require(findings.stream().map(EvaluatedFinding::line).toList()
                .equals(List.of(2, 1, 17)));
        require(findings.stream().map(EvaluatedFinding::column).toList()
                .equals(List.of(3, 1, 9)));
        require(findings.stream().allMatch(finding -> "error".equals(finding.severity())));
        require(findings.stream().allMatch(finding ->
                finding.fingerprint().matches("fgfp1:[0-9a-f]{64}")));
        require(findings.stream().map(EvaluatedFinding::message).toList()
                .equals(List.of(
                        "Potential public-IPv4 candidate",
                        "Potential email candidate",
                        "Potential French-phone candidate")));
        require(vectors.repeatedEqual().findings().size() == 2);
        require(vectors.repeatedEqual().findings().get(0)
                .equals(vectors.repeatedEqual().findings().get(1)));
        expectFixedFailure(() -> vectors.mixed().findings().add(null));
    }

    private void verifyRendererOracles(ReportVectors vectors) throws Exception {
        verifyRendererOracle(
                "report/empty.json",
                () -> CanonicalReportV1JsonRenderer.render(vectors.empty()),
                1);
        verifyRendererOracle(
                "report/mixed.json",
                () -> CanonicalReportV1JsonRenderer.render(vectors.mixed()),
                1);
        verifyRendererOracle(
                "report/empty.sarif",
                () -> CanonicalReportV1SarifRenderer.render(vectors.empty()),
                1);
        verifyRendererOracle(
                "report/mixed.sarif",
                () -> CanonicalReportV1SarifRenderer.render(vectors.mixed()),
                1);
        verifyRendererOracle(
                "report/empty.txt",
                () -> CanonicalReportV1TextRenderer.render(vectors.empty()),
                1);
        verifyRendererOracle(
                "report/active.txt",
                () -> CanonicalReportV1TextRenderer.render(vectors.active()),
                2);
        verifyRendererOracle(
                "report/unwaived.txt",
                () -> CanonicalReportV1TextRenderer.render(vectors.unwaived()),
                2);
        verifyRendererOracle(
                "report/expired.txt",
                () -> CanonicalReportV1TextRenderer.render(vectors.expired()),
                2);
        verifyRendererOracle(
                "report/mixed.txt",
                () -> CanonicalReportV1TextRenderer.render(vectors.mixed()),
                4);
        verifyRendererOracle(
                "report/repeated-equal.txt",
                () -> CanonicalReportV1TextRenderer.render(vectors.repeatedEqual()),
                3);

        String json = strictText(CanonicalReportV1JsonRenderer.render(vectors.mixed()));
        require(json.startsWith("{\"schema\":\"fixtureguard.report.v1\",\"findings\":["));
        rejectContains(json, "\"snippet\"");
        rejectContains(json, "\"content\"");
        rejectContains(json, "\"hash\"");
        rejectContains(json, "\"reason\"");
        rejectContains(json, "\"expiry\"");

        String sarif = strictText(CanonicalReportV1SarifRenderer.render(vectors.mixed()));
        requireContains(sarif, "\"fixtureguardSarifMapping\":\"fixtureguard.sarif.v1\"");
        requireContains(sarif, "\"fixtureguardWaiverState\":\"active\"");
        requireContains(sarif, "\"fixtureguardWaiverState\":\"unwaived\"");
        requireContains(sarif, "\"fixtureguardWaiverState\":\"expired\"");
        rejectContains(sarif, "\"snippet\"");
        rejectContains(sarif, "\"contents\"");
        rejectContains(sarif, "\"invocations\"");
    }

    private void verifyRendererOracle(
            String resource, ByteArrayAction renderer, int expectedLineFeeds)
            throws Exception {
        byte[] expected = Files.readAllBytes(resourceRoot.resolve(resource));
        byte[] first = renderer.run();
        byte[] second = renderer.run();
        require(first != second);
        require(Arrays.equals(expected, first));
        require(Arrays.equals(first, second));
        strictText(first);
        require(countByte(first, (byte) '\n') == expectedLineFeeds);
        require(countByte(first, (byte) '\r') == 0);
    }

    private static void verifyConfigurationResolvedFacades(ReportVectors vectors)
            throws Exception {
        byte[] directJson = CanonicalReportV1JsonRenderer.render(vectors.mixed());
        byte[] resolvedJson = ConfigurationResolvedJsonReportOrchestrator.render(
                vectors.configuration(), REFERENCE_DATE);
        require(Arrays.equals(directJson, resolvedJson));
        require(directJson != resolvedJson);

        byte[] directText = CanonicalReportV1TextRenderer.render(vectors.mixed());
        byte[] resolvedText = ConfigurationResolvedTextReportOrchestrator.render(
                vectors.configuration(), REFERENCE_DATE);
        require(Arrays.equals(directText, resolvedText));
        require(directText != resolvedText);
    }

    private static void verifyEscaping(Path root) throws Exception {
        Files.createDirectories(root);
        String quotedPath = "fixtures/quoted-\"name.txt";
        write(root, quotedPath, emailCandidate());
        Path configuration = writeConfiguration(
                root, List.of(quotedPath), List.of("email"), null);
        CanonicalReportV1 report = ConfigurationResolvedReportOrchestrator.createReport(
                configuration, REFERENCE_DATE);
        require(report.findings().size() == 1);

        String json = strictText(CanonicalReportV1JsonRenderer.render(report));
        String text = strictText(CanonicalReportV1TextRenderer.render(report));
        String sarif = strictText(CanonicalReportV1SarifRenderer.render(report));
        requireContains(json, "fixtures/quoted-\\\"name.txt");
        requireContains(text, "fixtures/quoted-\\\"name.txt");
        requireContains(sarif, "fixtures/quoted-%22name.txt");
    }

    private static void verifyFingerprintValueIndependence(
            Path root, ReportVectors vectors) throws Exception {
        Files.createDirectories(root);
        write(root, "fixtures/example.json", String.join("", "longer", "@", "fixture.dev"));
        Path configuration = writeConfiguration(
                root, List.of("fixtures/example.json"), List.of("email"), null);
        CanonicalReportV1 changedValue =
                ConfigurationResolvedReportOrchestrator.createReport(
                        configuration, REFERENCE_DATE);
        require(changedValue.findings().size() == 1);
        require(changedValue.findings().getFirst().fingerprint()
                .equals(finding(vectors.mixed(), "email").fingerprint()));
    }

    private static Path writeConfiguration(
            Path root,
            List<String> nominations,
            List<String> detectorIds,
            String waiverFile)
            throws IOException {
        StringBuilder yaml = new StringBuilder("schema: fixtureguard.config.v1\npaths:\n");
        for (String nomination : nominations) {
            yaml.append("  - ").append(yamlString(nomination)).append('\n');
        }
        yaml.append("detectors:\n");
        for (String detectorId : detectorIds) {
            yaml.append("  - ").append(yamlString(detectorId)).append('\n');
        }
        if (waiverFile != null) {
            yaml.append("waiverFile: ").append(yamlString(waiverFile)).append('\n');
        }
        return write(root, "fixtureguard.yml", yaml.toString());
    }

    private static void writeWaiverFile(Path root, List<WaiverVector> waivers)
            throws IOException {
        StringBuilder yaml =
                new StringBuilder("schema: fixtureguard.waivers.v1\nwaivers:\n");
        for (WaiverVector waiver : waivers) {
            yaml.append("  - fingerprint: ")
                    .append(yamlString(waiver.fingerprint()))
                    .append("\n    reason: \"reviewed synthetic placeholder\"\n")
                    .append("    expiry: ")
                    .append(yamlString(waiver.expiry()))
                    .append('\n');
        }
        write(root, "policy/waivers.yml", yaml.toString());
    }

    private static EvaluatedFinding finding(CanonicalReportV1 report, String detectorId) {
        List<EvaluatedFinding> matches = report.findings().stream()
                .filter(finding -> detectorId.equals(finding.detectorId()))
                .toList();
        require(matches.size() == 1);
        return matches.getFirst();
    }

    private static String yamlString(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static Path write(Path root, String relativePath, String content)
            throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content, UTF_8);
    }

    private static String emailCandidate() {
        return String.join("", "alpha", "@", "fixture.dev");
    }

    private static String paymentCardCandidate() {
        return String.join("", "8852", "9630", "7418", "5290");
    }

    private static String ibanCandidate() {
        return String.join("", "ZZ89", "A1B2", "C3D4", "E5F6", "G7H8");
    }

    private static String ipv4Candidate() {
        return String.join("", "11.", "22.", "33.", "44");
    }

    private static String frenchPhoneCandidate() {
        return String.join("", "0124", "567", "891");
    }

    private void expectMutationFailure(
            Path root,
            String label,
            ThrowingConsumer<EvidenceCopy> mutation,
            ThrowingConsumer<DocumentationConsistencyHarness> verification)
            throws Exception {
        EvidenceCopy copy = copyEvidence(root.resolve(label));
        mutation.accept(copy);
        try {
            guarded(() -> verification.accept(load(copy.repository(), copy.resources())));
        } catch (AssertionError expected) {
            require(FAILURE_CATEGORY.equals(expected.getMessage()));
            require(expected.getCause() == null);
            require(expected.getSuppressed().length == 0);
            return;
        }
        throw failure();
    }

    private void expectMatrixRowMutationFailure(
            Path root,
            String label,
            String rowId,
            java.util.function.UnaryOperator<MatrixRow> mutation,
            ThrowingConsumer<DocumentationConsistencyHarness> verification)
            throws Exception {
        EvidenceCopy copy = copyEvidence(root.resolve(label));
        DocumentationConsistencyHarness pristine = load(copy.repository(), copy.resources());
        ArrayList<MatrixRow> mutatedRows = new ArrayList<>(pristine.rows);
        int rowIndex = -1;
        for (int index = 0; index < mutatedRows.size(); index++) {
            if (rowId.equals(mutatedRows.get(index).id())) {
                require(rowIndex == -1);
                rowIndex = index;
            }
        }
        require(rowIndex >= 0);
        MatrixRow existing = mutatedRows.get(rowIndex);
        MatrixRow replacement = mutation.apply(existing);
        require(replacement != null && !replacement.equals(existing));
        mutatedRows.set(rowIndex, replacement);
        DocumentationConsistencyHarness mutated = new DocumentationConsistencyHarness(
                pristine.repositoryRoot, pristine.resourceRoot, List.copyOf(mutatedRows));
        try {
            guarded(() -> verification.accept(mutated));
        } catch (AssertionError expected) {
            require(FAILURE_CATEGORY.equals(expected.getMessage()));
            require(expected.getCause() == null);
            require(expected.getSuppressed().length == 0);
            return;
        }
        throw failure();
    }

    private EvidenceCopy copyEvidence(Path root) throws Exception {
        Path repository = Files.createDirectories(root.resolve("repository"));
        for (String document : DOCUMENTS.keySet()) {
            copyFile(repositoryRoot.resolve(document), repository.resolve(document));
        }
        Files.createDirectories(repository.resolve("docs/guides"));
        copyTree(
                repositoryRoot.resolve(
                        "fixtureguard-core/src/test/resources/golden-corpus"),
                repository.resolve(
                        "fixtureguard-core/src/test/resources/golden-corpus"));
        Path resources = root.resolve("resources");
        copyTree(resourceRoot, resources);
        return new EvidenceCopy(repository, resources);
    }

    private static void copyTree(Path source, Path target) throws Exception {
        requireDirectory(source);
        Files.createDirectories(target);
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.toList()) {
                String relative = portable(source.relativize(path));
                if (relative.isEmpty()) {
                    continue;
                }
                BasicFileAttributes attributes =
                        Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
                require(!attributes.isSymbolicLink());
                Path destination = target.resolve(relative);
                if (attributes.isDirectory()) {
                    Files.createDirectories(destination);
                } else {
                    require(attributes.isRegularFile());
                    copyFile(path, destination);
                }
            }
        }
    }

    private Path copyResource(String resource, Path destination) throws IOException {
        return copyFile(resourceRoot.resolve(resource), destination);
    }

    private static Path copyFile(Path source, Path destination) throws IOException {
        requireRegular(source);
        Files.createDirectories(destination.getParent());
        return Files.copy(source, destination, StandardCopyOption.COPY_ATTRIBUTES);
    }

    private static void overwriteFile(Path source, Path destination) throws IOException {
        requireRegular(source);
        requireRegular(destination);
        Files.copy(
                source,
                destination,
                StandardCopyOption.COPY_ATTRIBUTES,
                StandardCopyOption.REPLACE_EXISTING);
    }

    private static void writePlaceholder(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, "synthetic placeholder\n", UTF_8);
    }

    private static void appendMatrixDuplicate(Path matrix) throws Exception {
        String text = strictText(matrix);
        String firstRow = text.substring(text.indexOf('\n') + 1, text.indexOf('\n', text.indexOf('\n') + 1));
        Files.writeString(matrix, text + firstRow + "\n", UTF_8);
    }

    private static void replace(Path path, String existing, String replacement)
            throws Exception {
        String text = strictText(path);
        require(occurrences(text, existing) == 1);
        Files.writeString(path, text.replace(existing, replacement), UTF_8);
    }

    private static void append(Path path, String addition) throws Exception {
        strictText(path);
        require(!addition.isEmpty() && addition.endsWith("\n"));
        Files.writeString(
                path, addition, UTF_8, java.nio.file.StandardOpenOption.APPEND);
    }

    private static void replaceInD024Decision(
            Path path, String existing, String replacement) throws Exception {
        String text = strictText(path);
        String marker = D024_HEADING + "\n";
        require(occurrences(text, marker) == 1);
        int start = text.indexOf(marker) + marker.length();
        int end = text.indexOf("\n## ", start);
        if (end < 0) {
            end = text.length();
        }
        String section = text.substring(start, end);
        require(occurrences(section, existing) == 1);
        Files.writeString(
                path,
                text.substring(0, start)
                        + section.replace(existing, replacement)
                        + text.substring(end),
                UTF_8);
    }

    private static void mutateFirstByte(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        require(bytes.length > 0);
        bytes[0] = bytes[0] == 'x' ? (byte) 'y' : (byte) 'x';
        Files.write(path, bytes);
    }

    private static void prependUtf8Bom(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        byte[] changed = new byte[bytes.length + 3];
        changed[0] = (byte) 0xef;
        changed[1] = (byte) 0xbb;
        changed[2] = (byte) 0xbf;
        System.arraycopy(bytes, 0, changed, 3, bytes.length);
        Files.write(path, changed);
    }

    private static void writeInvalidUtf8(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        require(bytes.length >= 2);
        bytes[0] = (byte) 0xc3;
        bytes[1] = (byte) 0x28;
        Files.write(path, bytes);
    }

    private static void insertCarriageReturn(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        require(bytes.length > 0 && bytes[bytes.length - 1] == '\n');
        byte[] changed = Arrays.copyOf(bytes, bytes.length + 1);
        changed[changed.length - 2] = '\r';
        changed[changed.length - 1] = '\n';
        Files.write(path, changed);
    }

    private static void removeFinalLf(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        require(bytes.length > 1 && bytes[bytes.length - 1] == '\n');
        Files.write(path, Arrays.copyOf(bytes, bytes.length - 1));
    }

    private static void delete(Path path) throws IOException {
        Files.delete(path);
    }

    static void guarded(ThrowingAction action) {
        try {
            action.run();
        } catch (Exception | AssertionError failure) {
            throw failure();
        }
    }

    private static void expectControlError(
            ThrowingAction action, ControlDocumentError expected) {
        try {
            action.run();
        } catch (ControlDocumentException failure) {
            require(failure.error() == expected);
            require(failure.getCause() == null);
            require(failure.getSuppressed().length == 0);
            return;
        } catch (Exception failure) {
            throw failure();
        }
        throw failure();
    }

    private static void expectSelectionError(
            ThrowingAction action, FixtureSelectionError expected) {
        try {
            action.run();
        } catch (FixtureSelectionException failure) {
            require(failure.error() == expected);
            require(failure.getCause() == null);
            require(failure.getSuppressed().length == 0);
            return;
        } catch (Exception failure) {
            throw failure();
        }
        throw failure();
    }

    private static void expectFixedFailure(ThrowingAction action) {
        try {
            action.run();
        } catch (UnsupportedOperationException failure) {
            require(failure.getCause() == null);
            require(failure.getSuppressed().length == 0);
            return;
        } catch (Exception failure) {
            throw failure();
        }
        throw failure();
    }

    private static String strictText(Path path) throws Exception {
        requireRegular(path);
        return strictText(Files.readAllBytes(path));
    }

    private static String strictText(byte[] bytes) throws CharacterCodingException {
        require(bytes.length > 0);
        require(!(bytes.length >= 3
                && (bytes[0] & 0xff) == 0xef
                && (bytes[1] & 0xff) == 0xbb
                && (bytes[2] & 0xff) == 0xbf));
        String text = UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString();
        require(!text.contains("\r"));
        require(text.endsWith("\n"));
        require(text.length() == 1 || text.charAt(text.length() - 2) != '\n');
        return text;
    }

    private static void requireRegular(Path path) throws IOException {
        BasicFileAttributes attributes =
                Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
        require(attributes.isRegularFile() && !attributes.isSymbolicLink());
    }

    private static void requireDirectory(Path path) throws IOException {
        BasicFileAttributes attributes =
                Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
        require(attributes.isDirectory() && !attributes.isSymbolicLink());
    }

    private static Set<String> listEntryNames(Path directory) throws IOException {
        requireDirectory(directory);
        HashSet<String> names = new HashSet<>();
        try (Stream<Path> paths = Files.list(directory)) {
            for (Path path : paths.toList()) {
                BasicFileAttributes attributes =
                        Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
                require(!attributes.isSymbolicLink());
                require(attributes.isRegularFile() || attributes.isDirectory());
                require(names.add(path.getFileName().toString()));
            }
        }
        return Set.copyOf(names);
    }

    private static List<String> fixturePaths(ResolvedFixtureSelection selection) {
        return selection.fixtures().stream()
                .map(fixture -> fixture.relativePath())
                .toList();
    }

    private static String suffix(String path) {
        int dot = path.lastIndexOf('.');
        require(dot >= 0);
        return path.substring(dot);
    }

    private static String sourcePath(String source) {
        int fragment = source.indexOf('#');
        return fragment < 0 ? source : source.substring(0, fragment);
    }

    private static List<MarkdownFence> markdownFences(String document) {
        String[] lines = document.split("\n", -1);
        ArrayList<MarkdownFence> fences = new ArrayList<>();
        String language = null;
        StringBuilder body = null;
        for (int index = 0; index < lines.length - 1; index++) {
            String line = lines[index];
            if (body == null) {
                if (line.startsWith("```")) {
                    language = line.substring(3);
                    require(!language.isEmpty());
                    require(!language.contains("`") && !language.contains(" "));
                    body = new StringBuilder();
                }
            } else if (line.equals("```")) {
                fences.add(new MarkdownFence(language, body.toString()));
                language = null;
                body = null;
            } else {
                body.append(line).append('\n');
            }
        }
        require(body == null);
        return List.copyOf(fences);
    }

    private static String expectedRunnableExpectation(String resource) {
        return switch (resource) {
            case "configuration/valid-minimal.yml" -> "parse-resolve-default";
            case "configuration/valid-explicit.yml" -> "parse-resolve-explicit";
            case "configuration/valid-root.yml" -> "parse-resolve-root";
            case "configuration/invalid-unknown-key.yml",
                    "configuration/invalid-null-paths.yml",
                    "configuration/invalid-empty-sequences.yml",
                    "configuration/invalid-detectors.yml",
                    "configuration/invalid-paths.yml",
                    "configuration/invalid-no-substitution.yml",
                    "configuration/invalid-empty-waiver.yml",
                    "configuration/invalid-waiver-suffix.yml" -> "reject-invalid-configuration";
            case "configuration/invalid-duplicate-key.yml",
                    "configuration/invalid-anchor-alias.yml" -> "reject-invalid-control-yaml";
            case "configuration/invalid-direct-control.yml" ->
                    "parse-resolver-direct-control";
            case "waiver/valid-nonempty.yml" -> "parse-nonempty";
            case "waiver/valid-empty.yml" -> "parse-empty";
            case "report/empty.json", "report/empty.sarif", "report/empty.txt" ->
                    "render-empty";
            case "report/mixed.json", "report/mixed.sarif", "report/mixed.txt" ->
                    "render-mixed";
            case "report/active.txt" -> "render-active";
            case "report/unwaived.txt" -> "render-unwaived";
            case "report/expired.txt" -> "render-expired";
            case "report/repeated-equal.txt" -> "render-repeated-equal";
            default -> throw failure();
        };
    }

    private static String language(String resource) {
        if (resource.endsWith(".yml") || resource.endsWith(".yaml")) {
            return "yaml";
        }
        if (resource.endsWith(".json") || resource.endsWith(".sarif")) {
            return "json";
        }
        if (resource.endsWith(".txt")) {
            return "text";
        }
        throw failure();
    }

    private static String portable(Path path) {
        return path.toString().replace(path.getFileSystem().getSeparator(), "/");
    }

    private static int occurrences(String value, String needle) {
        require(!needle.isEmpty());
        int count = 0;
        int offset = 0;
        while ((offset = value.indexOf(needle, offset)) >= 0) {
            count++;
            offset += needle.length();
        }
        return count;
    }

    private static String normalizedWhitespace(String value) {
        return value.replaceAll("\\s+", " ").trim();
    }

    private static String soleMarkdownSection(String value, String heading) {
        String marker = heading + "\n";
        require(occurrences(value, marker) == 1);
        int start = value.indexOf(marker) + marker.length();
        int end = value.indexOf("\n## ", start);
        if (end < 0) {
            end = value.length();
        }
        return value.substring(start, end);
    }

    private static int countByte(byte[] bytes, byte expected) {
        int count = 0;
        for (byte value : bytes) {
            if (value == expected) {
                count++;
            }
        }
        return count;
    }

    private static String lowerHex(byte[] bytes) {
        char[] alphabet = "0123456789abcdef".toCharArray();
        char[] result = new char[bytes.length * 2];
        for (int index = 0; index < bytes.length; index++) {
            int value = bytes[index] & 0xff;
            result[index * 2] = alphabet[value >>> 4];
            result[index * 2 + 1] = alphabet[value & 0x0f];
        }
        return new String(result);
    }

    private static void requireContains(String value, String expected) {
        require(value.contains(expected));
    }

    private static void rejectContains(String value, String forbidden) {
        require(!value.contains(forbidden));
    }

    private static void require(boolean condition) {
        if (!condition) {
            throw failure();
        }
    }

    private static AssertionError failure() {
        return new AssertionError(FAILURE_CATEGORY);
    }

    private record MatrixRow(
            String id,
            String source,
            String classification,
            String kind,
            String expectation,
            String resource) {}

    private record MarkdownFence(String language, String body) {}

    private record EvidenceCopy(Path repository, Path resources) {}

    private record WaiverVector(String fingerprint, String expiry) {}

    private record ReportVectors(
            Path configuration,
            CanonicalReportV1 empty,
            CanonicalReportV1 active,
            CanonicalReportV1 unwaived,
            CanonicalReportV1 expired,
            CanonicalReportV1 mixed,
            CanonicalReportV1 repeatedEqual) {}

    @FunctionalInterface
    interface ThrowingAction {
        void run() throws Exception;
    }

    @FunctionalInterface
    private interface ThrowingConsumer<T> {
        void accept(T value) throws Exception;
    }

    @FunctionalInterface
    private interface ByteArrayAction {
        byte[] run() throws Exception;
    }
}
