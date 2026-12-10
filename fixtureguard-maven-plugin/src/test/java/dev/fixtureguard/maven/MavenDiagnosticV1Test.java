package dev.fixtureguard.maven;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.config.ControlDocumentError;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.lang.reflect.Constructor;
import java.util.Map;
import java.util.Optional;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.junit.jupiter.api.Test;

final class MavenDiagnosticV1Test {
    private static final String PREFIX = "fixtureguard.diagnostic.v1 category=";

    @Test
    void mapsEveryFixtureSelectionErrorWithoutFallback() throws Exception {
        Map<FixtureSelectionError, Expected> expected = Map.ofEntries(
                entry(FixtureSelectionError.INVALID_CONTROL_LOCATION,
                        category("invalid-configuration", "omit")),
                entry(FixtureSelectionError.MISSING_CONTROL_INPUT,
                        category("unavailable-input", "eligible")),
                entry(FixtureSelectionError.UNREADABLE_CONTROL_INPUT,
                        category("unavailable-input", "path-scoped-only")),
                entry(FixtureSelectionError.NONREGULAR_CONTROL_INPUT,
                        category("unavailable-input", "eligible")),
                entry(FixtureSelectionError.UNSUPPORTED_CONTROL_SYMLINK,
                        category("unsupported-input", "eligible")),
                entry(FixtureSelectionError.ESCAPING_CONTROL_SYMLINK,
                        category("unsupported-input", "eligible")),
                entry(FixtureSelectionError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                        category("unsupported-input", "eligible")),
                entry(FixtureSelectionError.INVALID_CONTROL_ENCODING,
                        category("invalid-input", "omit")),
                entry(FixtureSelectionError.INVALID_CONTROL_YAML,
                        category("invalid-input", "omit")),
                entry(FixtureSelectionError.INVALID_CONFIGURATION,
                        category("invalid-configuration", "path-scoped-only")),
                entry(FixtureSelectionError.INVALID_WAIVER,
                        category("invalid-waiver", "omit")),
                entry(FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                        category("incomplete-input", "path-scoped-only")),
                entry(FixtureSelectionError.DIRECT_CONTROL_NOMINATION,
                        category("invalid-configuration", "eligible")),
                entry(FixtureSelectionError.INVALID_REPOSITORY_ROOT,
                        category("invalid-configuration", "omit")),
                entry(FixtureSelectionError.INVALID_NOMINATION,
                        category("invalid-configuration", "path-scoped-only")),
                entry(FixtureSelectionError.MISSING_NOMINATION,
                        category("unavailable-input", "eligible")),
                entry(FixtureSelectionError.UNREADABLE_INPUT,
                        category("unavailable-input", "path-scoped-only")),
                entry(FixtureSelectionError.UNSUPPORTED_SYMLINK,
                        category("unsupported-input", "eligible")),
                entry(FixtureSelectionError.ESCAPING_SYMLINK,
                        category("unsupported-input", "eligible")),
                entry(FixtureSelectionError.INVALID_UTF8,
                        category("invalid-input", "eligible")),
                entry(FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT,
                        category("unsupported-input", "eligible")),
                entry(FixtureSelectionError.ZERO_SELECTED_FILES,
                        category("no-supported-input", "omit")),
                entry(FixtureSelectionError.INCOMPLETE_IO,
                        category("incomplete-input", "path-scoped-only")));

        assertEquals(23, FixtureSelectionError.values().length);
        assertEquals(expected.keySet(), SetSupport.copyOf(FixtureSelectionError.values()));
        for (FixtureSelectionError error : FixtureSelectionError.values()) {
            Expected contract = expected.get(error);
            assertEquals(contract.token(), MavenDiagnosticV1.categoryToken(error));
            assertEquals(
                    contract.disposition(), MavenDiagnosticV1.pathDisposition(error));
            String rendered = MavenDiagnosticV1.render(
                    error, Optional.of("fixtures/example.json"));
            assertTrue(rendered.startsWith(PREFIX + contract.token()));
            if ("omit".equals(contract.disposition())) {
                assertFalse(rendered.contains(" path="));
            } else {
                assertEquals(
                        PREFIX + contract.token()
                                + " path=\"fixtures/example.json\"",
                        rendered);
            }
            assertFalse(rendered.contains(error.name()));

            MojoFailureException failure = MavenDiagnosticV1.failure(
                    fixtureSelectionFailure(error, "fixtures/example.json"));
            assertEquals(rendered, failure.getMessage());
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
        }
    }

    @Test
    void mapsEveryDirectControlDocumentErrorCategoryOnly() {
        Map<ControlDocumentError, String> expected = Map.of(
                ControlDocumentError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                        "unsupported-input",
                ControlDocumentError.INVALID_CONTROL_ENCODING, "invalid-input",
                ControlDocumentError.INVALID_CONTROL_YAML, "invalid-input",
                ControlDocumentError.INVALID_CONFIGURATION, "invalid-configuration",
                ControlDocumentError.INVALID_WAIVER, "invalid-waiver");

        assertEquals(5, ControlDocumentError.values().length);
        assertEquals(expected.keySet(), SetSupport.copyOf(ControlDocumentError.values()));
        for (ControlDocumentError error : ControlDocumentError.values()) {
            assertEquals(expected.get(error), MavenDiagnosticV1.categoryToken(error));
            assertEquals("omit", MavenDiagnosticV1.pathDisposition(error));
            assertEquals(PREFIX + expected.get(error), MavenDiagnosticV1.render(error));
            MojoFailureException failure = MavenDiagnosticV1.failure(error);
            assertEquals(MavenDiagnosticV1.render(error), failure.getMessage());
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
        }
    }

    @Test
    void includesOnlyLexicallySafeRootRelativePaths() {
        FixtureSelectionError error = FixtureSelectionError.MISSING_NOMINATION;
        assertEquals(
                PREFIX + "unavailable-input path=\"café/東京/😀.json\"",
                MavenDiagnosticV1.render(
                        error, Optional.of("café/東京/😀.json")));

        for (String invalid : new String[] {
                "", "/rooted", "trailing/", "double//segment", ".",
                "../escape", "segment/../escape", "bad\ud800value"
        }) {
            assertEquals(
                    PREFIX + "unavailable-input",
                    MavenDiagnosticV1.render(error, Optional.of(invalid)));
        }
        assertEquals(
                PREFIX + "unavailable-input",
                MavenDiagnosticV1.render(error, Optional.empty()));
    }

    @Test
    void exceptionFactoriesAreExactAndCauseFree() {
        MojoFailureException failure = MavenDiagnosticV1.invalidConfigurationFailure();
        MojoExecutionException execution = MavenDiagnosticV1.toolFailure();

        assertEquals(PREFIX + "invalid-configuration", failure.getMessage());
        assertEquals(PREFIX + "tool-failure", execution.getMessage());
        assertNull(failure.getCause());
        assertNull(execution.getCause());
        assertEquals(0, failure.getSuppressed().length);
        assertEquals(0, execution.getSuppressed().length);
    }

    private static FixtureSelectionException fixtureSelectionFailure(
            FixtureSelectionError error, String path) throws Exception {
        Constructor<FixtureSelectionException> constructor =
                FixtureSelectionException.class.getDeclaredConstructor(
                        FixtureSelectionError.class, String.class);
        constructor.setAccessible(true);
        return constructor.newInstance(error, path);
    }

    private static Map.Entry<FixtureSelectionError, Expected> entry(
            FixtureSelectionError error, Expected expected) {
        return Map.entry(error, expected);
    }

    private static Expected category(String token, String disposition) {
        return new Expected(token, disposition);
    }

    private record Expected(String token, String disposition) {}

    private static final class SetSupport {
        private SetSupport() {}

        static <T> java.util.Set<T> copyOf(T[] values) {
            return java.util.Set.copyOf(java.util.List.of(values));
        }
    }
}
