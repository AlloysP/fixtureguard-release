package dev.fixtureguard.core.config;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ConfigurationV1ParserTest {
    private static final String MINIMAL = """
            schema: "fixtureguard.config.v1"
            paths:
              - "fixtures"
            """;

    @Test
    void parsesMinimalConfigurationWithLockedDefaults() throws Exception {
        ConfigurationV1 configuration =
                ControlDocumentParser.parseConfigurationV1(MINIMAL.getBytes(UTF_8));

        assertEquals(List.of("fixtures"), configuration.paths());
        assertEquals(
                Set.of("email", "payment_card", "iban"),
                configuration.detectorIds());
        assertEquals(
                List.of("email", "payment_card", "iban"),
                List.copyOf(configuration.detectorIds()));
        assertTrue(configuration.waiverFile().isEmpty());
        assertThrows(
                UnsupportedOperationException.class,
                () -> configuration.paths().add("other"));
        assertThrows(
                UnsupportedOperationException.class,
                () -> configuration.detectorIds().add("public_ipv4"));
    }

    @Test
    void canonicalizesPathsAndFullDetectorReplacement() throws Exception {
        String yaml = """
                waiverFile: "policy/waivers.yml"
                detectors: ["fr_phone", "iban", "email", "public_ipv4", "payment_card"]
                paths: ["zeta", "fixtures", "zeta", "fixtures/nested"]
                schema: "fixtureguard.config.v1"
                """;

        ConfigurationV1 configuration =
                ControlDocumentParser.parseConfigurationV1(yaml.getBytes(UTF_8));

        assertEquals(
                List.of("fixtures", "fixtures/nested", "zeta"),
                configuration.paths());
        assertEquals(
                List.of("email", "payment_card", "iban", "public_ipv4", "fr_phone"),
                List.copyOf(configuration.detectorIds()));
        assertEquals("policy/waivers.yml", configuration.waiverFile().orElseThrow());
    }

    @Test
    void acceptedPresentationsProduceEqualValues() throws Exception {
        String block = """
                schema: "fixtureguard.config.v1"
                paths:
                  - "examples"
                  - "fixtures"
                detectors:
                  - "email"
                  - "public_ipv4"
                waiverFile: "policy/waivers.yml"
                """;
        String alternate = """
                ---
                # presentation is semantically inert
                waiverFile: >-
                  policy/waivers.yml
                detectors: [public_ipv4, 'email']
                paths: ["fixtures", 'examples']
                schema: |-
                  fixtureguard.config.v1
                ...
                """;

        ConfigurationV1 first =
                ControlDocumentParser.parseConfigurationV1(block.getBytes(UTF_8));
        ConfigurationV1 second =
                ControlDocumentParser.parseConfigurationV1(alternate.getBytes(UTF_8));

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @Test
    void acceptsFlowMappingsAndIndependentDocumentMarkers() throws Exception {
        String flowWithStart = """
                ---
                {schema: fixtureguard.config.v1, paths: [fixtures], detectors: [email]}
                """;
        String flowWithEnd = """
                {paths: [fixtures], schema: fixtureguard.config.v1, detectors: [email]}
                ...
                """;

        assertEquals(
                ControlDocumentParser.parseConfigurationV1(flowWithStart.getBytes(UTF_8)),
                ControlDocumentParser.parseConfigurationV1(flowWithEnd.getBytes(UTF_8)));
    }

    @Test
    void repeatedParsingAndCallerMutationDoNotChangeResult() throws Exception {
        byte[] encoded = MINIMAL.getBytes(UTF_8);
        ConfigurationV1 first = ControlDocumentParser.parseConfigurationV1(encoded);
        ConfigurationV1 second = ControlDocumentParser.parseConfigurationV1(encoded);

        Arrays.fill(encoded, (byte) 'x');

        assertEquals(first, second);
        assertEquals(List.of("fixtures"), first.paths());
        assertTrue(first.waiverFile().isEmpty());
    }

    @Test
    void acceptsExactOneMiBBeforeDecoding() throws Exception {
        byte[] exactBoundary = paddedConfiguration(D017Yaml.MAX_ENCODED_BYTES);
        assertEquals(D017Yaml.MAX_ENCODED_BYTES, exactBoundary.length);

        ConfigurationV1 configuration =
                ControlDocumentParser.parseConfigurationV1(exactBoundary);

        assertEquals(List.of("fixtures"), configuration.paths());
    }

    @Test
    void oversizePrecedesEncodingAndYamlProcessing() {
        byte[] oversized = new byte[D017Yaml.MAX_ENCODED_BYTES + 1];
        oversized[0] = (byte) 0xef;
        oversized[1] = (byte) 0xbb;
        oversized[2] = (byte) 0xbf;
        Arrays.fill(oversized, 3, oversized.length, (byte) 0xff);

        assertError(
                ControlDocumentError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                oversized);
    }

    @Test
    void rejectsNullEmptyBomAndMalformedUtf8Safely() {
        assertError(ControlDocumentError.INVALID_CONFIGURATION, null);
        assertError(ControlDocumentError.INVALID_CONTROL_YAML, new byte[0]);
        assertError(
                ControlDocumentError.INVALID_CONTROL_ENCODING,
                new byte[] {
                    (byte) 0xef,
                    (byte) 0xbb,
                    (byte) 0xbf,
                    's',
                    'c',
                    'h',
                    'e',
                    'm',
                    'a'
                });
        assertError(
                ControlDocumentError.INVALID_CONTROL_ENCODING,
                new byte[] {(byte) 0xc3, (byte) 0x28});
    }

    @Test
    void preservesSupplementaryUnicodeAndDoesNotNormalize() throws Exception {
        String composed = "fixtures/caf\u00e9";
        String decomposed = "fixtures/cafe\u0301";
        String supplementary = "fixtures/\ud83e\uddf0";
        String yaml = """
                schema: "fixtureguard.config.v1"
                paths:
                  - "%s"
                  - "%s"
                  - "%s"
                """.formatted(composed, decomposed, supplementary);

        ConfigurationV1 configuration =
                ControlDocumentParser.parseConfigurationV1(yaml.getBytes(UTF_8));

        assertEquals(3, configuration.paths().size());
        assertTrue(configuration.paths().contains(composed));
        assertTrue(configuration.paths().contains(decomposed));
        assertTrue(configuration.paths().contains(supplementary));
        assertNotEquals(composed, decomposed);
    }

    @Test
    void acceptsTheCompletePortablePathFamilyWithoutFilesystemLookup() throws Exception {
        String yaml = """
                schema: "fixtureguard.config.v1"
                paths: [".", "missing-placeholder", "nested/item.json", "unicode/\ud83e\uddf0"]
                waiverFile: "policy/waivers.yml"
                """;

        ConfigurationV1 configuration =
                ControlDocumentParser.parseConfigurationV1(yaml.getBytes(UTF_8));

        assertEquals(
                List.of(".", "missing-placeholder", "nested/item.json", "unicode/\ud83e\uddf0"),
                configuration.paths());
        assertEquals("policy/waivers.yml", configuration.waiverFile().orElseThrow());
    }

    @Test
    void rejectsEveryInvalidPortablePathCategory() {
        List<String> invalidPaths = List.of(
                "",
                "/fixtures",
                "fixtures/",
                "fixtures//nested",
                "./fixtures",
                "fixtures/.",
                "..",
                "../fixtures",
                "fixtures/../other",
                "C:/fixtures",
                "scheme:value",
                "fixtures\\item",
                "!fixtures",
                "fixtures/*.json",
                "fixtures/item?.json",
                "fixtures/[item].json",
                "fixtures/{item}.json");
        for (String path : invalidPaths) {
            assertError(
                    ControlDocumentError.INVALID_CONFIGURATION,
                    configurationWithPath(path).getBytes(UTF_8));
        }

        String nulPath = """
                schema: "fixtureguard.config.v1"
                paths: ["fixtures\\0item"]
                """;
        assertError(
                ControlDocumentError.INVALID_CONFIGURATION,
                nulPath.getBytes(UTF_8));
        String unicodeControlPath = """
                schema: "fixtureguard.config.v1"
                paths: ["fixtures\\u0085item"]
                """;
        assertError(
                ControlDocumentError.INVALID_CONFIGURATION,
                unicodeControlPath.getBytes(UTF_8));
    }

    @Test
    void requiresExactLowercaseWaiverLinkAndRejectsRootLink() {
        for (String waiverFile : List.of(
                ".",
                "",
                "waivers.yaml",
                "waivers.YML",
                "/waivers.yml",
                "../waivers.yml",
                "nested\\waivers.yml",
                "nested/*.yml")) {
            String yaml = """
                    schema: "fixtureguard.config.v1"
                    paths: ["fixtures"]
                    waiverFile: "%s"
                    """.formatted(escapeDoubleQuoted(waiverFile));
            assertError(
                    ControlDocumentError.INVALID_CONFIGURATION,
                    yaml.getBytes(UTF_8));
        }
    }

    @Test
    void enforcesDetectorDefaultsAndFullReplacement() throws Exception {
        String oneOptIn = """
                schema: "fixtureguard.config.v1"
                paths: ["fixtures"]
                detectors: ["fr_phone"]
                """;
        ConfigurationV1 configuration =
                ControlDocumentParser.parseConfigurationV1(oneOptIn.getBytes(UTF_8));
        assertEquals(List.of("fr_phone"), List.copyOf(configuration.detectorIds()));

        for (String detectors : List.of(
                "[]",
                "[email, email]",
                "[placeholder_detector]",
                "[Email]",
                "[null]",
                "[true]",
                "{}")) {
            String yaml = """
                    schema: "fixtureguard.config.v1"
                    paths: ["fixtures"]
                    detectors: %s
                    """.formatted(detectors);
            assertError(
                    ControlDocumentError.INVALID_CONFIGURATION,
                    yaml.getBytes(UTF_8));
        }
    }

    @Test
    void rejectsClosedConfigurationShapeViolations() {
        List<String> invalid = List.of(
                "[]",
                "schema: fixtureguard.config.v1",
                "paths: [fixtures]",
                "schema: fixtureguard.config.v2\npaths: [fixtures]",
                "schema: fixtureguard.config.v1\npaths: []",
                "schema: fixtureguard.config.v1\npaths: null",
                "schema: fixtureguard.config.v1\npaths: [true]",
                "schema: fixtureguard.config.v1\npaths: {}",
                "schema: fixtureguard.config.v1\npaths: [fixtures]\nextra: value",
                "schema: null\npaths: [fixtures]",
                "schema: fixtureguard.config.v1\npaths: [fixtures]\nwaiverFile: null");
        for (String yaml : invalid) {
            assertError(
                    ControlDocumentError.INVALID_CONFIGURATION,
                    yaml.getBytes(UTF_8));
        }
    }

    @Test
    void rejectsEveryForbiddenYamlFeature() {
        List<String> invalidYaml = List.of(
                "%YAML 1.2\n---\nschema: fixtureguard.config.v1\npaths: [fixtures]",
                "%TAG !x! tag:example.invalid,2026:\n---\nschema: fixtureguard.config.v1\npaths: [fixtures]",
                "%PLACEHOLDER value\n---\nschema: fixtureguard.config.v1\npaths: [fixtures]",
                "schema: !!str fixtureguard.config.v1\npaths: [fixtures]",
                "schema: fixtureguard.config.v1\npaths: &items [fixtures]\ndetectors: *items",
                "schema: fixtureguard.config.v1\npaths: [fixtures]\n<<: {}",
                "schema: fixtureguard.config.v1\npaths: &items [*items]",
                "schema: fixtureguard.config.v1\npaths: [fixtures]\npaths: [examples]",
                "schema: fixtureguard.config.v1\n'paths': [fixtures]\n\"paths\": [examples]",
                "? [schema]\n: fixtureguard.config.v1\npaths: [fixtures]",
                "true: value\nschema: fixtureguard.config.v1\npaths: [fixtures]",
                "schema: fixtureguard.config.v1\npaths: [fixtures]\n---\nschema: fixtureguard.config.v1\npaths: [examples]",
                "schema: [",
                "schema: fixtureguard.config.v1\npaths: [[[[fixtures]]]]");
        for (String yaml : invalidYaml) {
            assertError(
                    ControlDocumentError.INVALID_CONTROL_YAML,
                    yaml.getBytes(UTF_8));
        }
    }

    @Test
    void environmentSyntaxRemainsLiteralAndIsNeverExpanded() {
        String yaml = """
                schema: "fixtureguard.config.v1"
                paths:
                  - ${FIXTURE_PATH}
                """;

        assertError(
                ControlDocumentError.INVALID_CONFIGURATION,
                yaml.getBytes(UTF_8));
    }

    private static byte[] paddedConfiguration(int size) {
        byte[] prefix = (MINIMAL + "#").getBytes(UTF_8);
        byte[] encoded = Arrays.copyOf(prefix, size);
        Arrays.fill(encoded, prefix.length, encoded.length, (byte) 'x');
        return encoded;
    }

    private static String configurationWithPath(String path) {
        return """
                schema: "fixtureguard.config.v1"
                paths: ["%s"]
                """.formatted(escapeDoubleQuoted(path));
    }

    private static String escapeDoubleQuoted(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static void assertError(ControlDocumentError expected, byte[] encoded) {
        ControlDocumentException exception = assertThrows(
                ControlDocumentException.class,
                () -> ControlDocumentParser.parseConfigurationV1(encoded));
        assertEquals(expected, exception.error());
        assertEquals(expected.name(), exception.getMessage());
        assertEquals(null, exception.getCause());
        assertEquals(0, exception.getSuppressed().length);
    }
}
