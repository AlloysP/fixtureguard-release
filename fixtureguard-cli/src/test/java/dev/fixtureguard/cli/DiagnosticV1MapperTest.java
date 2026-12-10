package dev.fixtureguard.cli;

import dev.fixtureguard.core.config.ControlDocumentError;
import dev.fixtureguard.core.config.ControlDocumentException;
import dev.fixtureguard.core.selection.FixtureSelectionError;
import dev.fixtureguard.core.selection.FixtureSelectionException;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public final class DiagnosticV1MapperTest {
    private static final String VALID_PATH = "fixtures/example.json";

    private static final FixtureExpectation[] FIXTURE_EXPECTATIONS = {
        fixture(
                FixtureSelectionError.INVALID_CONTROL_LOCATION,
                DiagnosticCategoryV1.INVALID_CONFIGURATION,
                DiagnosticPathDisposition.OMIT),
        fixture(
                FixtureSelectionError.MISSING_CONTROL_INPUT,
                DiagnosticCategoryV1.UNAVAILABLE_INPUT,
                DiagnosticPathDisposition.ELIGIBLE),
        fixture(
                FixtureSelectionError.UNREADABLE_CONTROL_INPUT,
                DiagnosticCategoryV1.UNAVAILABLE_INPUT,
                DiagnosticPathDisposition.PATH_SCOPED_ONLY),
        fixture(
                FixtureSelectionError.NONREGULAR_CONTROL_INPUT,
                DiagnosticCategoryV1.UNAVAILABLE_INPUT,
                DiagnosticPathDisposition.ELIGIBLE),
        fixture(
                FixtureSelectionError.UNSUPPORTED_CONTROL_SYMLINK,
                DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                DiagnosticPathDisposition.ELIGIBLE),
        fixture(
                FixtureSelectionError.ESCAPING_CONTROL_SYMLINK,
                DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                DiagnosticPathDisposition.ELIGIBLE),
        fixture(
                FixtureSelectionError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                DiagnosticPathDisposition.ELIGIBLE),
        fixture(
                FixtureSelectionError.INVALID_CONTROL_ENCODING,
                DiagnosticCategoryV1.INVALID_INPUT,
                DiagnosticPathDisposition.OMIT),
        fixture(
                FixtureSelectionError.INVALID_CONTROL_YAML,
                DiagnosticCategoryV1.INVALID_INPUT,
                DiagnosticPathDisposition.OMIT),
        fixture(
                FixtureSelectionError.INVALID_CONFIGURATION,
                DiagnosticCategoryV1.INVALID_CONFIGURATION,
                DiagnosticPathDisposition.PATH_SCOPED_ONLY),
        fixture(
                FixtureSelectionError.INVALID_WAIVER,
                DiagnosticCategoryV1.INVALID_WAIVER,
                DiagnosticPathDisposition.OMIT),
        fixture(
                FixtureSelectionError.INCOMPLETE_CONTROL_INPUT,
                DiagnosticCategoryV1.INCOMPLETE_INPUT,
                DiagnosticPathDisposition.PATH_SCOPED_ONLY),
        fixture(
                FixtureSelectionError.DIRECT_CONTROL_NOMINATION,
                DiagnosticCategoryV1.INVALID_CONFIGURATION,
                DiagnosticPathDisposition.ELIGIBLE),
        fixture(
                FixtureSelectionError.INVALID_REPOSITORY_ROOT,
                DiagnosticCategoryV1.INVALID_CONFIGURATION,
                DiagnosticPathDisposition.OMIT),
        fixture(
                FixtureSelectionError.INVALID_NOMINATION,
                DiagnosticCategoryV1.INVALID_CONFIGURATION,
                DiagnosticPathDisposition.PATH_SCOPED_ONLY),
        fixture(
                FixtureSelectionError.MISSING_NOMINATION,
                DiagnosticCategoryV1.UNAVAILABLE_INPUT,
                DiagnosticPathDisposition.ELIGIBLE),
        fixture(
                FixtureSelectionError.UNREADABLE_INPUT,
                DiagnosticCategoryV1.UNAVAILABLE_INPUT,
                DiagnosticPathDisposition.PATH_SCOPED_ONLY),
        fixture(
                FixtureSelectionError.UNSUPPORTED_SYMLINK,
                DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                DiagnosticPathDisposition.ELIGIBLE),
        fixture(
                FixtureSelectionError.ESCAPING_SYMLINK,
                DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                DiagnosticPathDisposition.ELIGIBLE),
        fixture(
                FixtureSelectionError.INVALID_UTF8,
                DiagnosticCategoryV1.INVALID_INPUT,
                DiagnosticPathDisposition.ELIGIBLE),
        fixture(
                FixtureSelectionError.UNSUPPORTED_OVERSIZED_INPUT,
                DiagnosticCategoryV1.UNSUPPORTED_INPUT,
                DiagnosticPathDisposition.ELIGIBLE),
        fixture(
                FixtureSelectionError.ZERO_SELECTED_FILES,
                DiagnosticCategoryV1.NO_SUPPORTED_INPUT,
                DiagnosticPathDisposition.OMIT),
        fixture(
                FixtureSelectionError.INCOMPLETE_IO,
                DiagnosticCategoryV1.INCOMPLETE_INPUT,
                DiagnosticPathDisposition.PATH_SCOPED_ONLY)
    };

    private static final ControlExpectation[] CONTROL_EXPECTATIONS = {
        control(
                ControlDocumentError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                DiagnosticCategoryV1.UNSUPPORTED_INPUT),
        control(
                ControlDocumentError.INVALID_CONTROL_ENCODING,
                DiagnosticCategoryV1.INVALID_INPUT),
        control(
                ControlDocumentError.INVALID_CONTROL_YAML,
                DiagnosticCategoryV1.INVALID_INPUT),
        control(
                ControlDocumentError.INVALID_CONFIGURATION,
                DiagnosticCategoryV1.INVALID_CONFIGURATION),
        control(
                ControlDocumentError.INVALID_WAIVER,
                DiagnosticCategoryV1.INVALID_WAIVER)
    };

    public void testFixtureSelectionMappingIsExhaustiveAndExact() {
        CliTestSupport.assertEquals(
                23, FixtureSelectionError.values().length, "fixture error cardinality changed");
        CliTestSupport.assertEquals(
                FixtureSelectionError.values().length,
                FIXTURE_EXPECTATIONS.length,
                "fixture mapping table is incomplete");

        Set<FixtureSelectionError> covered = new HashSet<>();
        for (FixtureExpectation expected : FIXTURE_EXPECTATIONS) {
            CliTestSupport.assertTrue(
                    covered.add(expected.error()), "fixture mapping row is duplicated");
            DiagnosticMappingV1 actual = DiagnosticV1Mapper.mapping(expected.error());
            CliTestSupport.assertSame(
                    expected.category(), actual.category(), "fixture category mapping changed");
            CliTestSupport.assertSame(
                    expected.disposition(),
                    actual.pathDisposition(),
                    "fixture path disposition changed");
        }
        CliTestSupport.assertEquals(
                Set.of(FixtureSelectionError.values()), covered, "fixture enum coverage differs");
    }

    public void testEveryEligibleAndPathScopedMappingIncludesValidSafeRecord() {
        for (FixtureExpectation expected : FIXTURE_EXPECTATIONS) {
            DiagnosticV1 diagnostic =
                    DiagnosticV1Mapper.map(expected.error(), Optional.of(VALID_PATH));
            CliTestSupport.assertSame(
                    expected.category(), diagnostic.category(), "mapped category changed");
            if (expected.disposition() == DiagnosticPathDisposition.OMIT) {
                CliTestSupport.assertTrue(
                        diagnostic.path().isEmpty(), "omit mapping must ignore a valid path");
            } else {
                CliTestSupport.assertEquals(
                        Optional.of(VALID_PATH),
                        diagnostic.path(),
                        "eligible post-root single-entry path must be included");
            }
        }
    }

    public void testEveryMappingOmitsAbsentRootWideOrPreCoordinatePath() {
        for (FixtureExpectation expected : FIXTURE_EXPECTATIONS) {
            DiagnosticV1 diagnostic =
                    DiagnosticV1Mapper.map(expected.error(), Optional.empty());
            CliTestSupport.assertSame(
                    expected.category(), diagnostic.category(), "mapped category changed");
            CliTestSupport.assertTrue(
                    diagnostic.path().isEmpty(),
                    "absent, root-wide, or pre-coordinate path must be omitted");
        }
    }

    public void testEveryMappingOmitsMalformedPathRatherThanRepairingIt() {
        for (FixtureExpectation expected : FIXTURE_EXPECTATIONS) {
            DiagnosticV1 diagnostic =
                    DiagnosticV1Mapper.map(expected.error(), Optional.of("dir/../entry"));
            CliTestSupport.assertSame(
                    expected.category(), diagnostic.category(), "mapped category changed");
            CliTestSupport.assertTrue(
                    diagnostic.path().isEmpty(), "malformed coordinate must be omitted");
        }
    }

    public void testEveryOmitMappingIgnoresSafePath() {
        for (FixtureExpectation expected : FIXTURE_EXPECTATIONS) {
            if (expected.disposition() == DiagnosticPathDisposition.OMIT) {
                DiagnosticV1 diagnostic =
                        DiagnosticV1Mapper.map(expected.error(), Optional.of(VALID_PATH));
                CliTestSupport.assertTrue(
                        diagnostic.path().isEmpty(), "omit mapping rendered a path");
                assertCategoryOnlyBytes(expected.category(), diagnostic);
            }
        }
    }

    public void testDirectControlDocumentMappingIsExhaustiveAndAlwaysOmitsPath() {
        CliTestSupport.assertEquals(
                5, ControlDocumentError.values().length, "control error cardinality changed");
        CliTestSupport.assertEquals(
                ControlDocumentError.values().length,
                CONTROL_EXPECTATIONS.length,
                "control mapping table is incomplete");

        Set<ControlDocumentError> covered = new HashSet<>();
        for (ControlExpectation expected : CONTROL_EXPECTATIONS) {
            CliTestSupport.assertTrue(
                    covered.add(expected.error()), "control mapping row is duplicated");
            DiagnosticMappingV1 mapping = DiagnosticV1Mapper.mapping(expected.error());
            CliTestSupport.assertSame(
                    expected.category(), mapping.category(), "control category mapping changed");
            CliTestSupport.assertSame(
                    DiagnosticPathDisposition.OMIT,
                    mapping.pathDisposition(),
                    "direct control path disposition must be omit");

            DiagnosticV1 diagnostic = DiagnosticV1Mapper.map(expected.error());
            CliTestSupport.assertSame(
                    expected.category(), diagnostic.category(), "control category changed");
            CliTestSupport.assertTrue(
                    diagnostic.path().isEmpty(), "direct control diagnostic must omit path");
            assertCategoryOnlyBytes(expected.category(), diagnostic);
        }
        CliTestSupport.assertEquals(
                Set.of(ControlDocumentError.values()), covered, "control enum coverage differs");
    }

    public void testMappedOutputNeverSerializesImplementationEnumNames() {
        for (FixtureExpectation expected : FIXTURE_EXPECTATIONS) {
            DiagnosticV1 diagnostic =
                    DiagnosticV1Mapper.map(expected.error(), Optional.of(VALID_PATH));
            String output = new String(
                    DiagnosticV1Renderer.render(diagnostic), StandardCharsets.UTF_8);
            CliTestSupport.assertFalse(
                    output.contains(expected.error().name()),
                    "fixture implementation enum name must not be serialized");
        }
        for (ControlExpectation expected : CONTROL_EXPECTATIONS) {
            DiagnosticV1 diagnostic = DiagnosticV1Mapper.map(expected.error());
            String output = new String(
                    DiagnosticV1Renderer.render(diagnostic), StandardCharsets.UTF_8);
            CliTestSupport.assertFalse(
                    output.contains(expected.error().name()),
                    "control implementation enum name must not be serialized");
        }
    }

    public void testConfigurationResolvedExceptionEntryPointUsesOnlyItsSafeRecord()
            throws Exception {
        Constructor<FixtureSelectionException> constructor =
                FixtureSelectionException.class.getDeclaredConstructor(
                        FixtureSelectionError.class, String.class);
        constructor.setAccessible(true);
        FixtureSelectionException failure =
                constructor.newInstance(FixtureSelectionError.INVALID_UTF8, VALID_PATH);

        DiagnosticV1 diagnostic = DiagnosticV1Mapper.mapConfigurationResolved(failure);

        CliTestSupport.assertSame(
                DiagnosticCategoryV1.INVALID_INPUT,
                diagnostic.category(),
                "configuration-resolved entry-point category changed");
        CliTestSupport.assertEquals(
                Optional.of(VALID_PATH),
                diagnostic.path(),
                "configuration-resolved safe coordinate must be preserved");
    }

    public void testDirectControlExceptionEntryPointAlwaysOmitsPath() throws Exception {
        Constructor<ControlDocumentException> constructor =
                ControlDocumentException.class.getDeclaredConstructor(ControlDocumentError.class);
        constructor.setAccessible(true);
        ControlDocumentException failure =
                constructor.newInstance(ControlDocumentError.INVALID_WAIVER);

        DiagnosticV1 diagnostic = DiagnosticV1Mapper.mapDirectControlDocument(failure);

        CliTestSupport.assertSame(
                DiagnosticCategoryV1.INVALID_WAIVER,
                diagnostic.category(),
                "direct-control entry-point category changed");
        CliTestSupport.assertTrue(
                diagnostic.path().isEmpty(),
                "direct-control entry point must remain category-only");
    }

    public void testNullMapperInputsFailWithoutInventingMappings() {
        CliTestSupport.assertThrows(
                NullPointerException.class,
                () -> DiagnosticV1Mapper.mapConfigurationResolved(null),
                "null configuration-resolved failure must fail");
        CliTestSupport.assertThrows(
                NullPointerException.class,
                () -> DiagnosticV1Mapper.mapDirectControlDocument(null),
                "null direct-control failure must fail");
        CliTestSupport.assertThrows(
                NullPointerException.class,
                () -> DiagnosticV1Mapper.mapping((FixtureSelectionError) null),
                "null fixture error must fail");
        CliTestSupport.assertThrows(
                NullPointerException.class,
                () -> DiagnosticV1Mapper.mapping((ControlDocumentError) null),
                "null control error must fail");
        CliTestSupport.assertThrows(
                NullPointerException.class,
                () -> DiagnosticV1Mapper.map(
                        FixtureSelectionError.INVALID_UTF8, null),
                "null optional path must fail");
    }

    private static void assertCategoryOnlyBytes(
            DiagnosticCategoryV1 category, DiagnosticV1 diagnostic) {
        CliTestSupport.assertBytes(
                "fixtureguard.diagnostic.v1 category=" + category.token() + "\n",
                DiagnosticV1Renderer.render(diagnostic),
                "category-only mapping bytes differ");
    }

    private static FixtureExpectation fixture(
            FixtureSelectionError error,
            DiagnosticCategoryV1 category,
            DiagnosticPathDisposition disposition) {
        return new FixtureExpectation(error, category, disposition);
    }

    private static ControlExpectation control(
            ControlDocumentError error, DiagnosticCategoryV1 category) {
        return new ControlExpectation(error, category);
    }

    private record FixtureExpectation(
            FixtureSelectionError error,
            DiagnosticCategoryV1 category,
            DiagnosticPathDisposition disposition) {}

    private record ControlExpectation(
            ControlDocumentError error,
            DiagnosticCategoryV1 category) {}
}
