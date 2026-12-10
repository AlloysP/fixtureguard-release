package dev.fixtureguard.core.consistency;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Closed repository-local evidence for documentation, controls, and report projections. */
class DocumentationConfigReportSchemaConsistencyEvidenceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void closedInventoryClassificationAndDocumentExamplesRemainExact() {
        DocumentationConsistencyHarness.guarded(() ->
                DocumentationConsistencyHarness.load()
                        .verifyClosedInventoryClassificationAndDocumentExamples());
    }

    @Test
    void productionControlParsersResolverAndBoundariesMatchDocumentation() {
        DocumentationConsistencyHarness.guarded(() ->
                DocumentationConsistencyHarness.load()
                        .verifyProductionControlParsersResolverAndBoundaries(
                                temporaryDirectory.resolve("controls")));
    }

    @Test
    void productionJsonTextAndSarifRenderersMatchCanonicalExamples() {
        DocumentationConsistencyHarness.guarded(() ->
                DocumentationConsistencyHarness.load()
                        .verifyProductionJsonTextAndSarifRenderers(
                                temporaryDirectory.resolve("reports")));
    }

    @Test
    void controlledExpectedRedFamiliesFailWithOnlyTheFixedCategory() {
        DocumentationConsistencyHarness.guarded(() ->
                DocumentationConsistencyHarness.load()
                        .verifyControlledExpectedRedFamilies(
                                temporaryDirectory.resolve("expected-red")));
    }
}
