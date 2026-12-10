package dev.fixtureguard.core.config;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class WaiverFileV1ParserTest {
    private static final String FINGERPRINT_A = "fgfp1:" + "1".repeat(64);
    private static final String FINGERPRINT_B = "fgfp1:" + "2".repeat(64);
    private static final String EMPTY = """
            schema: "fixtureguard.waivers.v1"
            waivers: []
            """;

    @Test
    void parsesEmptyImmutableWaiverList() throws Exception {
        List<ExactFingerprintWaiver> waivers =
                ControlDocumentParser.parseWaiverFileV1(EMPTY.getBytes(UTF_8));

        assertTrue(waivers.isEmpty());
        assertThrows(
                UnsupportedOperationException.class,
                () -> waivers.add(validWaiver()));
    }

    @Test
    void canonicalizesEntryOrderAndDelegatesD015Mapping() throws Exception {
        String reverse = document(
                entry(FINGERPRINT_B, "reviewed placeholder B", "2031-05-31"),
                entry(FINGERPRINT_A, "reviewed placeholder A", "2030-04-30"));
        String forward = document(
                entry(FINGERPRINT_A, "another nonblank placeholder", "2030-04-30"),
                entry(FINGERPRINT_B, "another reviewed placeholder", "2031-05-31"));

        List<ExactFingerprintWaiver> first =
                ControlDocumentParser.parseWaiverFileV1(reverse.getBytes(UTF_8));
        List<ExactFingerprintWaiver> second =
                ControlDocumentParser.parseWaiverFileV1(forward.getBytes(UTF_8));

        assertEquals(List.of(FINGERPRINT_A, FINGERPRINT_B), fingerprints(first));
        assertEquals(List.of(FINGERPRINT_A, FINGERPRINT_B), fingerprints(second));
        assertEquals(
                List.of(LocalDate.parse("2030-04-30"), LocalDate.parse("2031-05-31")),
                expiries(first));
        assertEquals(expiries(first), expiries(second));
    }

    @Test
    void acceptsEquivalentYamlPresentationsAndScalarStyles() throws Exception {
        String block = document(entry(
                FINGERPRINT_A, "reviewed public placeholder", "2030-04-30"));
        String flow = """
                ---
                waivers:
                  - expiry: >-
                      2030-04-30
                    reason: |-
                      reviewed public placeholder
                    fingerprint: '%s'
                schema: fixtureguard.waivers.v1
                ...
                """.formatted(FINGERPRINT_A);

        List<ExactFingerprintWaiver> first =
                ControlDocumentParser.parseWaiverFileV1(block.getBytes(UTF_8));
        List<ExactFingerprintWaiver> second =
                ControlDocumentParser.parseWaiverFileV1(flow.getBytes(UTF_8));

        assertEquals(fingerprints(first), fingerprints(second));
        assertEquals(expiries(first), expiries(second));
    }

    @Test
    void acceptsFlowMappingsSequencesAndIndependentMarkers() throws Exception {
        String startOnly = """
                ---
                {schema: fixtureguard.waivers.v1, waivers: [{fingerprint: "%s", reason: "reviewed", expiry: "2000-01-01"}]}
                """.formatted(FINGERPRINT_A);
        String endOnly = """
                {waivers: [{expiry: "2000-01-01", reason: "reviewed", fingerprint: "%s"}], schema: fixtureguard.waivers.v1}
                ...
                """.formatted(FINGERPRINT_A);

        List<ExactFingerprintWaiver> first =
                ControlDocumentParser.parseWaiverFileV1(startOnly.getBytes(UTF_8));
        List<ExactFingerprintWaiver> second =
                ControlDocumentParser.parseWaiverFileV1(endOnly.getBytes(UTF_8));

        assertEquals(fingerprints(first), fingerprints(second));
        assertEquals(expiries(first), expiries(second));
        assertEquals(List.of(LocalDate.parse("2000-01-01")), expiries(first));
    }

    @Test
    void acceptsExactOneMiBAndRejectsOneByteMoreFirst() throws Exception {
        byte[] exactBoundary = paddedWaiver(D017Yaml.MAX_ENCODED_BYTES);
        assertEquals(D017Yaml.MAX_ENCODED_BYTES, exactBoundary.length);
        assertTrue(ControlDocumentParser.parseWaiverFileV1(exactBoundary).isEmpty());

        byte[] oversized = Arrays.copyOf(
                exactBoundary, D017Yaml.MAX_ENCODED_BYTES + 1);
        oversized[0] = (byte) 0xef;
        assertError(
                ControlDocumentError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT,
                oversized);
    }

    @Test
    void rejectsNullEmptyBomAndMalformedUtf8() {
        assertError(ControlDocumentError.INVALID_WAIVER, null);
        assertError(ControlDocumentError.INVALID_CONTROL_YAML, new byte[0]);
        assertError(
                ControlDocumentError.INVALID_CONTROL_ENCODING,
                new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0xbf});
        assertError(
                ControlDocumentError.INVALID_CONTROL_ENCODING,
                new byte[] {(byte) 0xf0, (byte) 0x28, (byte) 0x8c, (byte) 0xbc});
    }

    @Test
    void rejectsRootAndEntryShapeViolationsCompletely() {
        List<String> invalid = List.of(
                "[]",
                "schema: fixtureguard.waivers.v1",
                "waivers: []",
                "schema: fixtureguard.waivers.v2\nwaivers: []",
                "schema: fixtureguard.waivers.v1\nwaivers: {}\n",
                "schema: fixtureguard.waivers.v1\nwaivers: null\n",
                "schema: fixtureguard.waivers.v1\nwaivers: []\nextra: value\n",
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "reviewed"
                """.formatted(FINGERPRINT_A),
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: "reviewed"
                    expiry: "2030-04-30"
                    extra: "value"
                """.formatted(FINGERPRINT_A),
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: null
                    reason: "reviewed"
                    expiry: "2030-04-30"
                """,
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: true
                    expiry: "2030-04-30"
                """.formatted(FINGERPRINT_A),
                """
                schema: fixtureguard.waivers.v1
                waivers:
                  - []
                """);
        for (String yaml : invalid) {
            assertError(
                    ControlDocumentError.INVALID_WAIVER,
                    yaml.getBytes(UTF_8));
        }
    }

    @Test
    void delegatesEveryD015FieldValidation() throws Exception {
        List<String> invalidFingerprints = List.of(
                "invalid",
                "fgfp1:" + "a".repeat(63),
                "fgfp1:" + "A".repeat(64),
                "fgfp2:" + "a".repeat(64),
                FINGERPRINT_A + "0");
        for (String fingerprint : invalidFingerprints) {
            assertError(
                    ControlDocumentError.INVALID_WAIVER,
                    document(entry(fingerprint, "reviewed", "2030-04-30"))
                            .getBytes(UTF_8));
        }

        for (String reason : List.of("", " ", "\t", "\u2003")) {
            assertError(
                    ControlDocumentError.INVALID_WAIVER,
                    document(entry(FINGERPRINT_A, reason, "2030-04-30"))
                            .getBytes(UTF_8));
        }

        for (String expiry : List.of(
                "",
                "2030-4-30",
                "2030-02-30",
                "2030-04-31",
                "2030-04-30Z",
                "2030-04-30 ")) {
            assertError(
                    ControlDocumentError.INVALID_WAIVER,
                    document(entry(FINGERPRINT_A, "reviewed", expiry))
                            .getBytes(UTF_8));
        }

        String nonbreakingSpaceReason =
                document(entry(FINGERPRINT_A, "\u00a0", "2030-04-30"));
        assertEquals(
                List.of(FINGERPRINT_A),
                fingerprints(ControlDocumentParser.parseWaiverFileV1(
                        nonbreakingSpaceReason.getBytes(UTF_8))));
    }

    @Test
    void environmentSyntaxIsAValidLiteralReasonWithoutSubstitution() throws Exception {
        String yaml = """
                schema: fixtureguard.waivers.v1
                waivers:
                  - fingerprint: "%s"
                    reason: ${CONTROL_REASON}
                    expiry: "2030-04-30"
                """.formatted(FINGERPRINT_A);

        assertEquals(
                List.of(FINGERPRINT_A),
                fingerprints(ControlDocumentParser.parseWaiverFileV1(
                        yaml.getBytes(UTF_8))));
    }

    @Test
    void rejectsDuplicateFingerprintsOrderIndependently() {
        String first = document(
                entry(FINGERPRINT_A, "reviewed A", "2030-04-30"),
                entry(FINGERPRINT_A, "reviewed B", "2031-05-31"));
        String second = document(
                entry(FINGERPRINT_A, "reviewed B", "2031-05-31"),
                entry(FINGERPRINT_A, "reviewed A", "2030-04-30"));
        String identical = document(
                entry(FINGERPRINT_A, "reviewed", "2030-04-30"),
                entry(FINGERPRINT_A, "reviewed", "2030-04-30"));

        assertError(ControlDocumentError.INVALID_WAIVER, first.getBytes(UTF_8));
        assertError(ControlDocumentError.INVALID_WAIVER, second.getBytes(UTF_8));
        assertError(ControlDocumentError.INVALID_WAIVER, identical.getBytes(UTF_8));
    }

    @Test
    void rejectsForbiddenYamlFeaturesForWaiverDocuments() {
        List<String> invalidYaml = List.of(
                "%YAML 1.2\n---\nschema: fixtureguard.waivers.v1\nwaivers: []",
                "schema: !!str fixtureguard.waivers.v1\nwaivers: []",
                "schema: fixtureguard.waivers.v1\nwaivers: &items []\ncopy: *items",
                "schema: fixtureguard.waivers.v1\nwaivers: []\n<<: {}",
                "schema: fixtureguard.waivers.v1\nwaivers: []\nwaivers: []",
                "schema: fixtureguard.waivers.v1\nwaivers: []\n---\nschema: fixtureguard.waivers.v1\nwaivers: []",
                "schema: [",
                "schema: fixtureguard.waivers.v1\nwaivers: [[[[entry]]]]");
        for (String yaml : invalidYaml) {
            assertError(
                    ControlDocumentError.INVALID_CONTROL_YAML,
                    yaml.getBytes(UTF_8));
        }
    }

    @Test
    void reasonAndExpirySourceAreNeverRetained() throws Exception {
        String reason = new String("controlled-policy-marker-juniper");
        String expirySource = new String("2030-04-30");
        List<ExactFingerprintWaiver> waivers = ControlDocumentParser.parseWaiverFileV1(
                document(entry(FINGERPRINT_A, reason, expirySource)).getBytes(UTF_8));

        ExactFingerprintWaiver waiver = waivers.getFirst();
        for (Field field : ExactFingerprintWaiver.class.getDeclaredFields()) {
            field.setAccessible(true);
            Object retained = field.get(waiver);
            assertFalse(retained == reason);
            assertFalse(retained == expirySource);
            assertFalse(field.getName().toLowerCase().contains("reason"));
            assertFalse(field.getName().toLowerCase().contains("source"));
        }
        assertFalse(waiver.toString().contains(reason));
        assertFalse(waiver.toString().contains(expirySource));
    }

    private static String document(String... entries) {
        StringBuilder yaml = new StringBuilder(
                "schema: \"fixtureguard.waivers.v1\"\nwaivers:");
        if (entries.length == 0) {
            return yaml.append(" []\n").toString();
        }
        yaml.append('\n');
        for (String entry : entries) {
            yaml.append(entry);
        }
        return yaml.toString();
    }

    private static String entry(String fingerprint, String reason, String expiry) {
        return """
                  - fingerprint: "%s"
                    reason: "%s"
                    expiry: "%s"
                """.formatted(
                escapeDoubleQuoted(fingerprint),
                escapeDoubleQuoted(reason),
                escapeDoubleQuoted(expiry));
    }

    private static String escapeDoubleQuoted(String value) {
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\t", "\\t")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private static ExactFingerprintWaiver validWaiver() {
        return ExactFingerprintWaiver.create(
                FINGERPRINT_A, "reviewed", "2030-04-30");
    }

    private static byte[] paddedWaiver(int size) {
        byte[] prefix = (EMPTY + "#").getBytes(UTF_8);
        byte[] encoded = Arrays.copyOf(prefix, size);
        Arrays.fill(encoded, prefix.length, encoded.length, (byte) 'x');
        return encoded;
    }

    private static List<String> fingerprints(List<ExactFingerprintWaiver> waivers)
            throws Exception {
        Field field = ExactFingerprintWaiver.class.getDeclaredField("fingerprint");
        field.setAccessible(true);
        return waivers.stream().map(waiver -> {
            try {
                return (String) field.get(waiver);
            } catch (IllegalAccessException exception) {
                throw new AssertionError(exception);
            }
        }).toList();
    }

    private static List<LocalDate> expiries(List<ExactFingerprintWaiver> waivers)
            throws Exception {
        Field field = ExactFingerprintWaiver.class.getDeclaredField("expiry");
        field.setAccessible(true);
        return waivers.stream().map(waiver -> {
            try {
                return (LocalDate) field.get(waiver);
            } catch (IllegalAccessException exception) {
                throw new AssertionError(exception);
            }
        }).toList();
    }

    private static void assertError(ControlDocumentError expected, byte[] encoded) {
        ControlDocumentException exception = assertThrows(
                ControlDocumentException.class,
                () -> ControlDocumentParser.parseWaiverFileV1(encoded));
        assertEquals(expected, exception.error());
        assertEquals(expected.name(), exception.getMessage());
        assertEquals(null, exception.getCause());
        assertEquals(0, exception.getSuppressed().length);
    }
}
