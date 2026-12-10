package dev.fixtureguard.core.detector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.fixtureguard.core.finding.SafeFinding;
import dev.fixtureguard.core.selection.FixtureSelector;
import dev.fixtureguard.core.selection.LoadedFixture;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ReservedValueFixtureEvidenceTest {
    private static final String RESOURCE_DIRECTORY = "reserved-values";
    private static final int PAYMENT_REFERENCE_COUNT = 12;
    private static final Pattern FINGERPRINT_PATTERN =
            Pattern.compile("fgfp1:[0-9a-f]{64}");
    private static final Set<String> LOCKED_DETECTOR_IDS =
            Set.of("email", "payment_card", "iban", "public_ipv4", "fr_phone");

    private static final List<String> LOCKED_DETECTOR_ORDER = List.of(
            EmailDetector.ID,
            PaymentCardDetector.ID,
            IbanDetector.ID,
            PublicIpv4Detector.ID,
            FrenchPhoneDetector.ID);

    private static final Map<String, EvidenceRow> ROWS = Map.ofEntries(
            Map.entry(
                    EmailDetector.ID,
                    new EvidenceRow(
                            EmailDetector.ID,
                            Path.of(RESOURCE_DIRECTORY, "email.txt"),
                            29,
                            21,
                            "Potential email candidate",
                            Set.of(
                                    PolicyAnchor.EMAIL_RESERVED_EXACT_FAMILIES,
                                    PolicyAnchor.EMAIL_RESERVED_SUBDOMAINS,
                                    PolicyAnchor.EMAIL_ASCII_CASE_INSENSITIVITY,
                                    PolicyAnchor.EMAIL_RESERVED_TOP_LEVEL_LABELS,
                                    PolicyAnchor.EMAIL_LOOKALIKE_CONTROLS))),
            Map.entry(
                    PaymentCardDetector.ID,
                    new EvidenceRow(
                            PaymentCardDetector.ID,
                            Path.of(RESOURCE_DIRECTORY, "payment_card.txt"),
                            25,
                            24,
                            "Potential payment-card candidate",
                            Set.of(
                                    PolicyAnchor.PAYMENT_APPROVED_REFERENCE_INVENTORY,
                                    PolicyAnchor.PAYMENT_ACCEPTED_FORMAT_NORMALIZATION,
                                    PolicyAnchor.PAYMENT_LUHN_VALID_NON_REFERENCE_CONTROL))),
            Map.entry(
                    IbanDetector.ID,
                    new EvidenceRow(
                            IbanDetector.ID,
                            Path.of(RESOURCE_DIRECTORY, "iban.txt"),
                            2,
                            1,
                            "Potential IBAN candidate",
                            Set.of(
                                    PolicyAnchor.IBAN_MOD97_VALID_COUNTRY_SHAPED_CONTROL,
                                    PolicyAnchor.IBAN_CHECKSUM_INVALID_CONTROL,
                                    PolicyAnchor.IBAN_COUNTRY_REGISTRY_NEUTRALITY))),
            Map.entry(
                    PublicIpv4Detector.ID,
                    new EvidenceRow(
                            PublicIpv4Detector.ID,
                            Path.of(RESOURCE_DIRECTORY, "public_ipv4.txt"),
                            20,
                            16,
                            "Potential public-IPv4 candidate",
                            Set.of(
                                    PolicyAnchor.PUBLIC_IPV4_THIS_NETWORK,
                                    PolicyAnchor.PUBLIC_IPV4_PRIVATE_AND_SHARED,
                                    PolicyAnchor.PUBLIC_IPV4_LOOPBACK_AND_LINK_LOCAL,
                                    PolicyAnchor.PUBLIC_IPV4_PROTOCOL_ASSIGNMENT,
                                    PolicyAnchor.PUBLIC_IPV4_DOCUMENTATION,
                                    PolicyAnchor.PUBLIC_IPV4_DEPRECATED_AND_BENCHMARKING,
                                    PolicyAnchor.PUBLIC_IPV4_MULTICAST,
                                    PolicyAnchor.PUBLIC_IPV4_RESERVED_AND_FUTURE_USE,
                                    PolicyAnchor.PUBLIC_IPV4_BROADCAST,
                                    PolicyAnchor.PUBLIC_IPV4_GLOBAL_EXCEPTION_CONTROLS,
                                    PolicyAnchor.PUBLIC_IPV4_ORDINARY_ELIGIBLE_CONTROLS,
                                    PolicyAnchor.PUBLIC_IPV4_OPT_IN_BOUNDARY))),
            Map.entry(
                    FrenchPhoneDetector.ID,
                    new EvidenceRow(
                            FrenchPhoneDetector.ID,
                            Path.of(RESOURCE_DIRECTORY, "fr_phone.txt"),
                            20,
                            17,
                            "Potential French-phone candidate",
                            Set.of(
                                    PolicyAnchor.FRENCH_PHONE_SERVICE_VALUE_ADDED,
                                    PolicyAnchor.FRENCH_PHONE_SHORT_SERVICE_EMERGENCY,
                                    PolicyAnchor.FRENCH_PHONE_EXTENDED_M2M,
                                    PolicyAnchor.FRENCH_PHONE_UNACCEPTED_CATEGORY,
                                    PolicyAnchor.FRENCH_PHONE_UNSUPPORTED_COUNTRY_CODE,
                                    PolicyAnchor.FRENCH_PHONE_MALFORMED_TRUNK_CATEGORY,
                                    PolicyAnchor.FRENCH_PHONE_ACCEPTED_NATIONAL_CONTROLS,
                                    PolicyAnchor.FRENCH_PHONE_ACCEPTED_INTERNATIONAL_CONTROLS,
                                    PolicyAnchor.FRENCH_PHONE_OPT_IN_BOUNDARY))));

    @Test
    void rowAndResourceInventoryIsExactOneToOneAndPolicyComplete() {
        assertEquals(LOCKED_DETECTOR_IDS, Set.copyOf(LOCKED_DETECTOR_ORDER));
        assertEquals(LOCKED_DETECTOR_IDS, ROWS.keySet());
        assertEquals(LOCKED_DETECTOR_ORDER.size(), ROWS.size());

        Set<Path> resourcePaths = new HashSet<>();
        Set<PolicyAnchor> policyAnchors = EnumSet.noneOf(PolicyAnchor.class);
        int observationCount = 0;
        int excludedObservationCount = 0;
        int eligibleControlCount = 0;
        for (String detectorId : LOCKED_DETECTOR_ORDER) {
            EvidenceRow row = ROWS.get(detectorId);
            assertEquals(detectorId, row.detectorId());
            assertTrue(resourcePaths.add(row.resourcePath()));
            assertTrue(row.resourcePath().startsWith(RESOURCE_DIRECTORY));
            assertTrue(row.resourcePath().toString().endsWith(".txt"));
            assertFalse(row.eligibleControlLines().isEmpty());
            assertEquals(
                    row.observationCount() - row.eligibleControlLines().size(),
                    row.excludedObservationCount());
            Set<Integer> excludedLines = new HashSet<>();
            Set<Integer> eligibleLines = new HashSet<>();
            Set<Integer> coveredLines = new HashSet<>();
            for (PolicyAnchor anchor : row.policyAnchors()) {
                assertEquals(row.detectorId(), anchor.detectorId());
                assertTrue(policyAnchors.add(anchor));
                if (anchor.role() == EvidenceRole.SELECTION_BOUNDARY) {
                    assertTrue(anchor.observationLines().isEmpty());
                    continue;
                }
                assertFalse(anchor.observationLines().isEmpty());
                for (int line : anchor.observationLines()) {
                    assertTrue(line > 0);
                    assertTrue(line <= row.observationCount());
                    assertTrue(coveredLines.add(line)
                            || excludedLines.contains(line)
                            || eligibleLines.contains(line));
                    assertTrue((anchor.role() == EvidenceRole.EXCLUDED
                                    ? excludedLines
                                    : eligibleLines)
                            .add(line)
                            || coveredLines.contains(line));
                }
            }
            assertEquals(row.excludedObservationCount(), excludedLines.size());
            assertEquals(row.eligibleControlLines(), eligibleLines.stream().sorted().toList());
            assertTrue(excludedLines.stream().noneMatch(eligibleLines::contains));
            assertEquals(row.observationCount(), coveredLines.size());
            for (int line = 1; line <= row.observationCount(); line++) {
                assertTrue(coveredLines.contains(line));
            }
            observationCount += row.observationCount();
            excludedObservationCount += row.excludedObservationCount();
            eligibleControlCount += row.eligibleControlLines().size();
        }

        assertEquals(5, resourcePaths.size());
        assertEquals(EnumSet.allOf(PolicyAnchor.class), policyAnchors);
        assertEquals(96, observationCount);
        assertEquals(79, excludedObservationCount);
        assertEquals(17, eligibleControlCount);
    }

    @Test
    void everyRowUsesProductionLoadingAndSingleDetectorOrchestration() throws Exception {
        Path resourceRoot = testResourceRoot();
        for (String detectorId : LOCKED_DETECTOR_ORDER) {
            EvidenceRow row = ROWS.get(detectorId);

            List<SafeFinding> first = execute(row, resourceRoot);
            List<SafeFinding> second = execute(row, resourceRoot);

            assertNotSame(first, second);
            assertEquals(first, second);
            assertEquals(row.eligibleControlLines(), lines(first));
            assertEquals(first.stream().sorted().toList(), first);
            assertThrows(UnsupportedOperationException.class, () -> first.add(first.getFirst()));

            for (SafeFinding finding : first) {
                assertEquals(row.detectorId(), finding.detectorId());
                assertEquals("error", finding.severity());
                assertEquals(portablePath(row.resourcePath()), finding.repositoryRelativePath());
                assertTrue(finding.line() > 0);
                assertEquals(1, finding.column());
                assertEquals(row.message(), finding.message());
                assertTrue(FINGERPRINT_PATTERN.matcher(finding.fingerprint()).matches());
                assertEquals(
                        expectedFingerprint(
                                finding.detectorId(),
                                finding.repositoryRelativePath(),
                                finding.line(),
                                finding.column()),
                        finding.fingerprint());
            }
        }
    }

    @Test
    void paymentReferenceFixtureMatchesCompleteApprovedInventory() throws Exception {
        EvidenceRow row = ROWS.get(PaymentCardDetector.ID);
        LoadedFixture fixture = load(row, testResourceRoot());
        List<String> observations = fixture.content().lines().toList();
        assertEquals(row.observationCount(), observations.size());

        Set<String> fixtureReferences = new LinkedHashSet<>();
        for (int referenceIndex = 0; referenceIndex < PAYMENT_REFERENCE_COUNT; referenceIndex++) {
            String contiguous = observations.get(referenceIndex * 2);
            String formatted = observations.get(referenceIndex * 2 + 1);
            String first = paymentDigits(contiguous);
            String second = paymentDigits(formatted);

            assertTrue(first.equals(second));
            assertFalse(contiguous.contains(" ") || contiguous.contains("-"));
            assertTrue(formatted.contains(" ") ^ formatted.contains("-"));
            assertTrue(hasAcceptedPaymentGrouping(formatted));
            assertTrue(passesLuhn(first));
            assertTrue(fixtureReferences.add(first));
        }

        Set<String> helperReferences = approvedPaymentReferences();
        assertEquals(PAYMENT_REFERENCE_COUNT, fixtureReferences.size());
        assertEquals(PAYMENT_REFERENCE_COUNT, helperReferences.size());
        assertTrue(fixtureReferences.equals(helperReferences));

        String eligibleControl = paymentDigits(observations.get(PAYMENT_REFERENCE_COUNT * 2));
        assertTrue(passesLuhn(eligibleControl));
        assertFalse(helperReferences.contains(eligibleControl));
    }

    @Test
    void ibanFixtureSeparatesValidAndInvalidChecksumRoles() throws Exception {
        EvidenceRow row = ROWS.get(IbanDetector.ID);
        LoadedFixture fixture = load(row, testResourceRoot());
        List<String> observations = fixture.content().lines().toList();
        assertEquals(row.observationCount(), observations.size());

        assertTrue(hasCountryShapedIbanGrammar(observations.get(0)));
        assertTrue(hasCountryShapedIbanGrammar(observations.get(1)));
        assertTrue(passesIbanMod97(observations.get(0)));
        assertFalse(passesIbanMod97(observations.get(1)));
    }

    private static List<SafeFinding> execute(EvidenceRow row, Path resourceRoot) throws Exception {
        LoadedFixture fixture = load(row, resourceRoot);
        assertResourceFraming(fixture.content(), row.observationCount());
        List<SafeFinding> findings =
                ExplicitDetectorOrchestrator.createFindings(fixture, Set.of(row.detectorId()));
        assertEquals(row.eligibleControlLines().size(), findings.size());
        return findings;
    }

    private static LoadedFixture load(EvidenceRow row, Path resourceRoot) throws Exception {
        List<LoadedFixture> fixtures =
                FixtureSelector.selectAndLoad(resourceRoot, List.of(row.resourcePath()));
        assertEquals(1, fixtures.size());
        assertThrows(UnsupportedOperationException.class, fixtures::clear);
        return fixtures.getFirst();
    }

    private static Path testResourceRoot() throws Exception {
        URL directory = Objects.requireNonNull(
                ReservedValueFixtureEvidenceTest.class
                        .getClassLoader()
                        .getResource(RESOURCE_DIRECTORY),
                "reserved-value resource directory is required");
        assertEquals("file", directory.getProtocol());
        Path resourceDirectory = Path.of(directory.toURI());
        assertTrue(Files.isDirectory(resourceDirectory));
        return resourceDirectory.getParent();
    }

    private static void assertResourceFraming(String content, int expectedLineCount) {
        int lineCount = 0;
        boolean lineHasContent = false;
        for (int index = 0; index < content.length(); index++) {
            char character = content.charAt(index);
            if (character == '\r' || character == '\uFEFF') {
                throw new AssertionError("reserved-value fixture framing invalid");
            }
            if (character == '\n') {
                if (!lineHasContent) {
                    throw new AssertionError("reserved-value fixture framing invalid");
                }
                lineCount++;
                lineHasContent = false;
            } else {
                lineHasContent = true;
            }
        }
        if (lineHasContent) {
            throw new AssertionError("reserved-value fixture framing invalid");
        }
        assertEquals(expectedLineCount, lineCount);
        assertEquals(expectedLineCount, new HashSet<>(content.lines().toList()).size());
    }

    private static List<Integer> lines(List<SafeFinding> findings) {
        List<Integer> lines = new ArrayList<>(findings.size());
        for (SafeFinding finding : findings) {
            lines.add(finding.line());
        }
        return List.copyOf(lines);
    }

    private static Set<String> approvedPaymentReferences() throws Exception {
        Set<String> references = new HashSet<>();
        for (Field field : SyntheticPaymentCards.class.getDeclaredFields()) {
            if (!field.getName().matches("REFERENCE_[0-9]{2}")) {
                continue;
            }
            assertTrue(Modifier.isPrivate(field.getModifiers()));
            assertTrue(Modifier.isStatic(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
            assertEquals(String.class, field.getType());
            field.setAccessible(true);
            Object value = field.get(null);
            assertTrue(value instanceof String);
            assertTrue(references.add((String) value));
        }
        return Set.copyOf(references);
    }

    private static String paymentDigits(String observation) {
        StringBuilder digits = new StringBuilder(observation.length());
        for (int index = 0; index < observation.length(); index++) {
            char character = observation.charAt(index);
            if (character >= '0' && character <= '9') {
                digits.append(character);
            } else {
                assertTrue(character == ' ' || character == '-');
            }
        }
        return digits.toString();
    }

    private static boolean hasAcceptedPaymentGrouping(String observation) {
        char separator = 0;
        int totalDigits = 0;
        int groupDigits = 0;
        int groupCount = 1;
        for (int index = 0; index < observation.length(); index++) {
            char character = observation.charAt(index);
            if (character >= '0' && character <= '9') {
                totalDigits++;
                groupDigits++;
                if (totalDigits > 19 || groupDigits > 6) {
                    return false;
                }
            } else if (character == ' ' || character == '-') {
                if (groupDigits < 3 || groupDigits > 6) {
                    return false;
                }
                if (separator == 0) {
                    separator = character;
                } else if (separator != character) {
                    return false;
                }
                groupCount++;
                if (groupCount > 6) {
                    return false;
                }
                groupDigits = 0;
            } else {
                return false;
            }
        }
        return separator != 0
                && totalDigits >= 13
                && totalDigits <= 19
                && groupDigits >= 3
                && groupDigits <= 6
                && groupCount >= 2;
    }

    private static boolean passesLuhn(String digits) {
        int sum = 0;
        boolean doubleDigit = false;
        for (int index = digits.length() - 1; index >= 0; index--) {
            int digit = digits.charAt(index) - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }

    private static boolean hasCountryShapedIbanGrammar(String observation) {
        int normalizedLength = 0;
        for (int index = 0; index < observation.length(); index++) {
            char character = observation.charAt(index);
            if (character == ' ') {
                continue;
            }
            if (normalizedLength < 2) {
                if (!isAsciiLetter(character)) {
                    return false;
                }
            } else if (normalizedLength < 4) {
                if (!isAsciiDigit(character)) {
                    return false;
                }
            } else if (!isAsciiLetter(character) && !isAsciiDigit(character)) {
                return false;
            }
            normalizedLength++;
        }
        return normalizedLength >= 15 && normalizedLength <= 34;
    }

    private static boolean passesIbanMod97(String observation) {
        int afterFirstFour = 0;
        int normalizedCharacters = 0;
        while (normalizedCharacters < 4) {
            if (observation.charAt(afterFirstFour) != ' ') {
                normalizedCharacters++;
            }
            afterFirstFour++;
        }

        int remainder = appendIbanRange(observation, afterFirstFour, observation.length(), 0);
        remainder = appendIbanRange(observation, 0, afterFirstFour, remainder);
        return remainder == 1;
    }

    private static int appendIbanRange(
            String observation, int start, int end, int remainder) {
        for (int index = start; index < end; index++) {
            char character = observation.charAt(index);
            if (character == ' ') {
                continue;
            }
            if (isAsciiDigit(character)) {
                remainder = appendIbanDigit(remainder, character - '0');
            } else {
                int letterValue = character >= 'a'
                        ? character - 'a' + 10
                        : character - 'A' + 10;
                remainder = appendIbanDigit(remainder, letterValue / 10);
                remainder = appendIbanDigit(remainder, letterValue % 10);
            }
        }
        return remainder;
    }

    private static int appendIbanDigit(int remainder, int digit) {
        return (remainder * 10 + digit) % 97;
    }

    private static boolean isAsciiLetter(char character) {
        return character >= 'A' && character <= 'Z'
                || character >= 'a' && character <= 'z';
    }

    private static boolean isAsciiDigit(char character) {
        return character >= '0' && character <= '9';
    }

    private static String expectedFingerprint(
            String detectorId, String relativePath, int line, int column) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        digest.update((byte) 0x01);
        updateLengthPrefixed(digest, detectorId);
        updateLengthPrefixed(digest, relativePath);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(line).array());
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(column).array());
        return "fgfp1:" + HexFormat.of().formatHex(digest.digest());
    }

    private static void updateLengthPrefixed(MessageDigest digest, String value) {
        byte[] encoded = value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(encoded.length).array());
        digest.update(encoded);
    }

    private static String portablePath(Path path) {
        return path.toString().replace('\\', '/');
    }

    private record EvidenceRow(
            String detectorId,
            Path resourcePath,
            int observationCount,
            int excludedObservationCount,
            String message,
            Set<PolicyAnchor> policyAnchors) {
        private EvidenceRow {
            Objects.requireNonNull(detectorId);
            Objects.requireNonNull(resourcePath);
            Objects.requireNonNull(message);
            policyAnchors = Set.copyOf(policyAnchors);
        }

        private List<Integer> eligibleControlLines() {
            Set<Integer> eligibleLines = new HashSet<>();
            for (PolicyAnchor anchor : policyAnchors) {
                if (anchor.role() == EvidenceRole.ELIGIBLE) {
                    eligibleLines.addAll(anchor.observationLines());
                }
            }
            return eligibleLines.stream().sorted().toList();
        }
    }

    private enum EvidenceRole {
        EXCLUDED,
        ELIGIBLE,
        SELECTION_BOUNDARY
    }

    private enum PolicyAnchor {
        EMAIL_RESERVED_EXACT_FAMILIES(
                EmailDetector.ID, EvidenceRole.EXCLUDED, 1, 4, 7),
        EMAIL_RESERVED_SUBDOMAINS(
                EmailDetector.ID, EvidenceRole.EXCLUDED, 2, 3, 5, 6, 8, 9),
        EMAIL_ASCII_CASE_INSENSITIVITY(
                EmailDetector.ID, EvidenceRole.EXCLUDED, 3, 6, 9, 12, 15, 18, 21),
        EMAIL_RESERVED_TOP_LEVEL_LABELS(
                EmailDetector.ID,
                EvidenceRole.EXCLUDED,
                10,
                11,
                12,
                13,
                14,
                15,
                16,
                17,
                18,
                19,
                20,
                21),
        EMAIL_LOOKALIKE_CONTROLS(
                EmailDetector.ID, EvidenceRole.ELIGIBLE, 22, 23, 24, 25, 26, 27, 28, 29),
        PAYMENT_APPROVED_REFERENCE_INVENTORY(
                PaymentCardDetector.ID,
                EvidenceRole.EXCLUDED,
                1,
                2,
                3,
                4,
                5,
                6,
                7,
                8,
                9,
                10,
                11,
                12,
                13,
                14,
                15,
                16,
                17,
                18,
                19,
                20,
                21,
                22,
                23,
                24),
        PAYMENT_ACCEPTED_FORMAT_NORMALIZATION(
                PaymentCardDetector.ID,
                EvidenceRole.EXCLUDED,
                2,
                4,
                6,
                8,
                10,
                12,
                14,
                16,
                18,
                20,
                22,
                24),
        PAYMENT_LUHN_VALID_NON_REFERENCE_CONTROL(
                PaymentCardDetector.ID, EvidenceRole.ELIGIBLE, 25),
        IBAN_MOD97_VALID_COUNTRY_SHAPED_CONTROL(
                IbanDetector.ID, EvidenceRole.ELIGIBLE, 1),
        IBAN_CHECKSUM_INVALID_CONTROL(IbanDetector.ID, EvidenceRole.EXCLUDED, 2),
        IBAN_COUNTRY_REGISTRY_NEUTRALITY(IbanDetector.ID, EvidenceRole.ELIGIBLE, 1),
        PUBLIC_IPV4_THIS_NETWORK(PublicIpv4Detector.ID, EvidenceRole.EXCLUDED, 1),
        PUBLIC_IPV4_PRIVATE_AND_SHARED(
                PublicIpv4Detector.ID, EvidenceRole.EXCLUDED, 2, 3, 6, 10),
        PUBLIC_IPV4_LOOPBACK_AND_LINK_LOCAL(
                PublicIpv4Detector.ID, EvidenceRole.EXCLUDED, 4, 5),
        PUBLIC_IPV4_PROTOCOL_ASSIGNMENT(
                PublicIpv4Detector.ID, EvidenceRole.EXCLUDED, 7),
        PUBLIC_IPV4_DOCUMENTATION(
                PublicIpv4Detector.ID, EvidenceRole.EXCLUDED, 8, 12, 13),
        PUBLIC_IPV4_DEPRECATED_AND_BENCHMARKING(
                PublicIpv4Detector.ID, EvidenceRole.EXCLUDED, 9, 11),
        PUBLIC_IPV4_MULTICAST(PublicIpv4Detector.ID, EvidenceRole.EXCLUDED, 14),
        PUBLIC_IPV4_RESERVED_AND_FUTURE_USE(
                PublicIpv4Detector.ID, EvidenceRole.EXCLUDED, 15),
        PUBLIC_IPV4_BROADCAST(PublicIpv4Detector.ID, EvidenceRole.EXCLUDED, 16),
        PUBLIC_IPV4_GLOBAL_EXCEPTION_CONTROLS(
                PublicIpv4Detector.ID, EvidenceRole.ELIGIBLE, 17, 18),
        PUBLIC_IPV4_ORDINARY_ELIGIBLE_CONTROLS(
                PublicIpv4Detector.ID, EvidenceRole.ELIGIBLE, 19, 20),
        PUBLIC_IPV4_OPT_IN_BOUNDARY(
                PublicIpv4Detector.ID, EvidenceRole.SELECTION_BOUNDARY),
        FRENCH_PHONE_SERVICE_VALUE_ADDED(
                FrenchPhoneDetector.ID, EvidenceRole.EXCLUDED, 4, 12),
        FRENCH_PHONE_SHORT_SERVICE_EMERGENCY(
                FrenchPhoneDetector.ID, EvidenceRole.EXCLUDED, 7, 8, 9, 10),
        FRENCH_PHONE_EXTENDED_M2M(FrenchPhoneDetector.ID, EvidenceRole.EXCLUDED, 6),
        FRENCH_PHONE_UNACCEPTED_CATEGORY(
                FrenchPhoneDetector.ID, EvidenceRole.EXCLUDED, 1, 2, 3, 5, 11),
        FRENCH_PHONE_UNSUPPORTED_COUNTRY_CODE(
                FrenchPhoneDetector.ID, EvidenceRole.EXCLUDED, 13),
        FRENCH_PHONE_MALFORMED_TRUNK_CATEGORY(
                FrenchPhoneDetector.ID, EvidenceRole.EXCLUDED, 14, 15, 16, 17),
        FRENCH_PHONE_ACCEPTED_NATIONAL_CONTROLS(
                FrenchPhoneDetector.ID, EvidenceRole.ELIGIBLE, 18),
        FRENCH_PHONE_ACCEPTED_INTERNATIONAL_CONTROLS(
                FrenchPhoneDetector.ID, EvidenceRole.ELIGIBLE, 19, 20),
        FRENCH_PHONE_OPT_IN_BOUNDARY(
                FrenchPhoneDetector.ID, EvidenceRole.SELECTION_BOUNDARY);

        private final String detectorId;
        private final EvidenceRole role;
        private final List<Integer> observationLines;

        PolicyAnchor(String detectorId, EvidenceRole role, int... observationLines) {
            this.detectorId = Objects.requireNonNull(detectorId);
            this.role = Objects.requireNonNull(role);
            this.observationLines = Arrays.stream(observationLines).boxed().toList();
        }

        private String detectorId() {
            return detectorId;
        }

        private EvidenceRole role() {
            return role;
        }

        private List<Integer> observationLines() {
            return observationLines;
        }
    }
}
