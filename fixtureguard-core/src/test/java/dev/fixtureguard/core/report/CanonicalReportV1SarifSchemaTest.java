package dev.fixtureguard.core.report;

import static java.nio.charset.CodingErrorAction.REPORT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.networknt.schema.resource.SchemaLoader;
import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.waiver.EvaluatedFinding;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;

class CanonicalReportV1SarifSchemaTest {
    private static final String SCHEMA_RESOURCE = "/sarif/sarif-schema-2.1.0.json.gz";
    private static final String PROVENANCE_RESOURCE = "/sarif/PROVENANCE.md";
    private static final String SCHEMA_URI =
            "https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/"
                    + "schemas/sarif-schema-2.1.0.json";
    private static final String SCHEMA_DIALECT =
            "http://json-schema.org/draft-04/schema#";
    private static final String COMPRESSED_SCHEMA_SHA_256 =
            "59350101c3de475885ba75170de3e36468d03192ddfd776a232352e572658317";
    private static final String OFFICIAL_SCHEMA_MD5 =
            "cdfac88acd33dec95625eb0cca4bc571";
    private static final String OFFICIAL_SCHEMA_SHA_1 =
            "203c111347b0942bbef81df992054ac5e4587fe6";
    private static final String OFFICIAL_SCHEMA_SHA_256 =
            "c3b4bb2d6093897483348925aaa73af03b3e3f4bd4ca38cef26dcb4212a2682e";
    private static final byte[] DETERMINISTIC_GZIP_HEADER = {
        0x1f, (byte) 0x8b, 0x08, 0x00, 0x00, 0x00, 0x00, 0x00, 0x02, 0x03
    };

    @Test
    void vendoredSchemaMatchesOfficialProvenance() throws Exception {
        byte[] compressedBytes = resourceBytes(SCHEMA_RESOURCE);
        assertEquals(14400, compressedBytes.length);
        assertEquals(COMPRESSED_SCHEMA_SHA_256, digest(compressedBytes, "SHA-256"));
        assertArrayEquals(
                DETERMINISTIC_GZIP_HEADER,
                Arrays.copyOf(compressedBytes, DETERMINISTIC_GZIP_HEADER.length));

        byte[] schemaBytes = decompressSchema(compressedBytes);
        assertEquals(112768, schemaBytes.length);
        assertEquals(OFFICIAL_SCHEMA_MD5, digest(schemaBytes, "MD5"));
        assertEquals(OFFICIAL_SCHEMA_SHA_1, digest(schemaBytes, "SHA-1"));
        assertEquals(OFFICIAL_SCHEMA_SHA_256, digest(schemaBytes, "SHA-256"));

        String schemaText = decodeStrictUtf8(schemaBytes);
        assertTrue(schemaText.contains("\"$schema\": \"" + SCHEMA_DIALECT + "\""));
        assertTrue(schemaText.contains("\"id\": \"" + SCHEMA_URI + "\""));
        assertFalse(schemaText.contains("\"$id\""));

        String provenance = decodeStrictUtf8(resourceBytes(PROVENANCE_RESOURCE));
        assertTrue(provenance.contains(
                "https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/"
                        + "schemas/sarif-schema-2.1.0.json"));
        assertTrue(provenance.contains(
                "https://docs.oasis-open.org/sarif/sarif/v2.1.0/errata01/os/"
                        + "sarif-v2.1.0-errata01-os-manifest.txt"));
        assertTrue(provenance.contains("Accessed: 2026-08-01"));
        assertTrue(provenance.contains("Compressed byte length: `14400`"));
        assertTrue(provenance.contains(COMPRESSED_SCHEMA_SHA_256));
        assertTrue(provenance.contains("Decompressed byte length: `112768`"));
        assertTrue(provenance.contains("CRC-32 recorded by the official ZIP manifest: `9d0fc187`"));
        assertTrue(provenance.contains(
                "MD5 recorded by the official manifest: `" + OFFICIAL_SCHEMA_MD5 + "`"));
        assertTrue(provenance.contains(OFFICIAL_SCHEMA_SHA_1));
        assertTrue(provenance.contains(OFFICIAL_SCHEMA_SHA_256));
        assertTrue(provenance.contains(SCHEMA_DIALECT));
        assertTrue(provenance.contains(SCHEMA_URI));
        assertTrue(provenance.contains("Copyright © OASIS Open 2023"));
        assertTrue(provenance.contains("https://www.oasis-open.org/policies-guidelines/ipr/"));
    }

    @Test
    void validatesRepresentativeRendererOutputsOffline() throws Exception {
        Schema schema = officialSchema();

        assertValid(schema, "empty", CanonicalReportV1.create(List.of()));
        assertValid(schema, "mixed", mixedReport());
        assertValid(schema, "all-five", allFiveReport());
    }

    @Test
    void rejectsKnownInvalidSarif() throws Exception {
        Schema schema = officialSchema();
        List<com.networknt.schema.Error> errors = schema.validate(
                "{\"version\":\"2.0.0\",\"runs\":[]}", InputFormat.JSON);

        assertFalse(errors.isEmpty(), "official SARIF schema accepted known-invalid SARIF");
    }

    private static Schema officialSchema() throws Exception {
        byte[] compressedBytes = resourceBytes(SCHEMA_RESOURCE);
        assertEquals(14400, compressedBytes.length);
        assertEquals(COMPRESSED_SCHEMA_SHA_256, digest(compressedBytes, "SHA-256"));

        byte[] schemaBytes = decompressSchema(compressedBytes);
        assertEquals(112768, schemaBytes.length);
        assertEquals(OFFICIAL_SCHEMA_SHA_256, digest(schemaBytes, "SHA-256"));

        SchemaLoader offlineLoader =
                SchemaLoader.builder().block(ignored -> true).build();
        SchemaRegistry registry = SchemaRegistry.withDefaultDialect(
                SpecificationVersion.DRAFT_4,
                builder -> builder.schemaLoader(offlineLoader));
        return registry.getSchema(
                SchemaLocation.of(SCHEMA_URI),
                decodeStrictUtf8(schemaBytes),
                InputFormat.JSON);
    }

    private static void assertValid(Schema schema, String vector, CanonicalReportV1 report)
            throws CharacterCodingException {
        byte[] rendered = CanonicalReportV1SarifRenderer.render(report);
        List<com.networknt.schema.Error> errors =
                schema.validate(decodeStrictUtf8(rendered), InputFormat.JSON);
        assertTrue(
                errors.isEmpty(),
                "official SARIF schema rejected the " + vector + " synthetic output");
    }

    private static CanonicalReportV1 mixedReport() throws Exception {
        return CanonicalReportV1.create(List.of(
                finding(
                        "public_ipv4",
                        "a/b.txt",
                        2,
                        3,
                        "fgfp1:607a67f63bf7dbb428b4cd54c00f78c127bdae09afc6a6ab084806dd677b4403",
                        EvaluatedFinding.WaiverState.ACTIVE),
                finding(
                        "email",
                        "fixtures/example.json",
                        1,
                        1,
                        "fgfp1:b1a1308ecaab1aa16d372e3d47b6222843cf06b74b8ce98c3c7f095e179baaea",
                        EvaluatedFinding.WaiverState.UNWAIVED),
                finding(
                        "fr_phone",
                        "fixtures/échantillon.txt",
                        17,
                        9,
                        "fgfp1:6379bfa958de63f70315f3c5f1dc0c64d1c839e0e0a70d390b5b42654be83aed",
                        EvaluatedFinding.WaiverState.EXPIRED)));
    }

    private static CanonicalReportV1 allFiveReport() throws Exception {
        return CanonicalReportV1.create(List.of(
                finding(
                        "fr_phone",
                        "a.txt",
                        1,
                        1,
                        fingerprint('9'),
                        EvaluatedFinding.WaiverState.ACTIVE),
                finding(
                        "payment_card",
                        "b.txt",
                        2,
                        2,
                        fingerprint('a'),
                        EvaluatedFinding.WaiverState.UNWAIVED),
                finding(
                        "public_ipv4",
                        "c.txt",
                        3,
                        3,
                        fingerprint('b'),
                        EvaluatedFinding.WaiverState.EXPIRED),
                finding(
                        "email",
                        "d.txt",
                        4,
                        4,
                        fingerprint('c'),
                        EvaluatedFinding.WaiverState.ACTIVE),
                finding(
                        "iban",
                        "e.txt",
                        5,
                        5,
                        fingerprint('d'),
                        EvaluatedFinding.WaiverState.UNWAIVED)));
    }

    private static EvaluatedFinding finding(
            String detectorId,
            String path,
            int line,
            int column,
            String fingerprint,
            EvaluatedFinding.WaiverState waiverState)
            throws Exception {
        Constructor<SafeFinding> safeConstructor = SafeFinding.class.getDeclaredConstructor(
                String.class,
                String.class,
                String.class,
                int.class,
                int.class,
                String.class,
                String.class);
        safeConstructor.setAccessible(true);
        SafeFinding safeFinding = safeConstructor.newInstance(
                detectorId,
                "error",
                path,
                line,
                column,
                fingerprint,
                message(detectorId));

        Constructor<EvaluatedFinding> evaluatedConstructor =
                EvaluatedFinding.class.getDeclaredConstructor(
                        SafeFinding.class, EvaluatedFinding.WaiverState.class);
        evaluatedConstructor.setAccessible(true);
        return evaluatedConstructor.newInstance(safeFinding, waiverState);
    }

    private static String message(String detectorId) {
        return switch (detectorId) {
            case "email" -> "Potential email candidate";
            case "payment_card" -> "Potential payment-card candidate";
            case "iban" -> "Potential IBAN candidate";
            case "public_ipv4" -> "Potential public-IPv4 candidate";
            case "fr_phone" -> "Potential French-phone candidate";
            default -> throw new IllegalArgumentException("unknown synthetic detector");
        };
    }

    private static String fingerprint(char hexDigit) {
        return "fgfp1:" + Character.toString(hexDigit).repeat(64);
    }

    private static byte[] resourceBytes(String name) throws IOException {
        try (InputStream input = CanonicalReportV1SarifSchemaTest.class.getResourceAsStream(name)) {
            assertNotNull(input, "required SARIF schema test resource is missing");
            return input.readAllBytes();
        }
    }

    private static String decodeStrictUtf8(byte[] bytes) throws CharacterCodingException {
        return UTF_8.newDecoder()
                .onMalformedInput(REPORT)
                .onUnmappableCharacter(REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString();
    }

    private static byte[] decompressSchema(byte[] compressedBytes) throws IOException {
        try (GZIPInputStream input =
                new GZIPInputStream(new ByteArrayInputStream(compressedBytes))) {
            return input.readAllBytes();
        }
    }

    private static String digest(byte[] bytes, String algorithm)
            throws NoSuchAlgorithmException {
        return HexFormat.of()
                .formatHex(MessageDigest.getInstance(algorithm).digest(bytes));
    }
}
