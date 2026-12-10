package dev.fixtureguard.core.config;

import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.SequenceNode;

/** Parses complete caller-supplied D017 control-document bytes into safe core values. */
public final class ControlDocumentParser {
    private static final String CONFIGURATION_SCHEMA = "fixtureguard.config.v1";
    private static final String WAIVER_SCHEMA = "fixtureguard.waivers.v1";
    private static final List<String> DETECTOR_ORDER =
            List.of("email", "payment_card", "iban", "public_ipv4", "fr_phone");
    private static final Set<String> DEFAULT_DETECTORS =
            orderedDetectorSet(List.of("email", "payment_card", "iban"));
    private static final Set<String> CONFIGURATION_KEYS =
            Set.of("schema", "paths", "detectors", "waiverFile");
    private static final Set<String> WAIVER_ROOT_KEYS = Set.of("schema", "waivers");
    private static final Set<String> WAIVER_ENTRY_KEYS =
            Set.of("fingerprint", "reason", "expiry");

    private ControlDocumentParser() {}

    public static ConfigurationV1 parseConfigurationV1(byte[] encoded)
            throws ControlDocumentException {
        try {
            Node root = D017Yaml.parse(encoded, ControlDocumentError.INVALID_CONFIGURATION);
            return mapConfiguration(root);
        } catch (ControlDocumentException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw D017Yaml.failure(ControlDocumentError.INVALID_CONFIGURATION);
        }
    }

    public static List<ExactFingerprintWaiver> parseWaiverFileV1(byte[] encoded)
            throws ControlDocumentException {
        try {
            Node root = D017Yaml.parse(encoded, ControlDocumentError.INVALID_WAIVER);
            return mapWaivers(root);
        } catch (ControlDocumentException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw D017Yaml.failure(ControlDocumentError.INVALID_WAIVER);
        }
    }

    private static ConfigurationV1 mapConfiguration(Node root)
            throws ControlDocumentException {
        ControlDocumentError error = ControlDocumentError.INVALID_CONFIGURATION;
        Map<String, Node> values = D017Yaml.mapping(root, error);
        requireExactKeys(values, CONFIGURATION_KEYS, Set.of("schema", "paths"), error);
        requireExactValue(values.get("schema"), CONFIGURATION_SCHEMA, error);

        SequenceNode pathNodes = D017Yaml.sequence(values.get("paths"), error);
        if (pathNodes.getValue().isEmpty()) {
            throw D017Yaml.failure(error);
        }
        TreeSet<String> paths = new TreeSet<>();
        for (Node node : pathNodes.getValue()) {
            String path = D017Yaml.string(node, error);
            if (!isPortableConfiguredPath(path, true)) {
                throw D017Yaml.failure(error);
            }
            paths.add(path);
        }

        Set<String> detectors = values.containsKey("detectors")
                ? parseDetectors(values.get("detectors"))
                : DEFAULT_DETECTORS;

        String waiverFile = null;
        if (values.containsKey("waiverFile")) {
            waiverFile = D017Yaml.string(values.get("waiverFile"), error);
            if (!isPortableConfiguredPath(waiverFile, false)
                    || !waiverFile.endsWith(".yml")) {
                throw D017Yaml.failure(error);
            }
        }

        return new ConfigurationV1(
                List.copyOf(paths), detectors, waiverFile);
    }

    private static Set<String> parseDetectors(Node node)
            throws ControlDocumentException {
        ControlDocumentError error = ControlDocumentError.INVALID_CONFIGURATION;
        SequenceNode detectorNodes = D017Yaml.sequence(node, error);
        if (detectorNodes.getValue().isEmpty()) {
            throw D017Yaml.failure(error);
        }
        Set<String> supplied = new LinkedHashSet<>();
        for (Node detectorNode : detectorNodes.getValue()) {
            String detector = D017Yaml.string(detectorNode, error);
            if (!DETECTOR_ORDER.contains(detector) || !supplied.add(detector)) {
                throw D017Yaml.failure(error);
            }
        }
        return orderedDetectorSet(supplied);
    }

    private static List<ExactFingerprintWaiver> mapWaivers(Node root)
            throws ControlDocumentException {
        ControlDocumentError error = ControlDocumentError.INVALID_WAIVER;
        Map<String, Node> values = D017Yaml.mapping(root, error);
        requireExactKeys(values, WAIVER_ROOT_KEYS, WAIVER_ROOT_KEYS, error);
        requireExactValue(values.get("schema"), WAIVER_SCHEMA, error);

        SequenceNode waiverNodes = D017Yaml.sequence(values.get("waivers"), error);
        TreeMap<String, ExactFingerprintWaiver> waivers = new TreeMap<>();
        for (Node waiverNode : waiverNodes.getValue()) {
            Map<String, Node> entry = D017Yaml.mapping(waiverNode, error);
            requireExactKeys(entry, WAIVER_ENTRY_KEYS, WAIVER_ENTRY_KEYS, error);
            String fingerprint = D017Yaml.string(entry.get("fingerprint"), error);
            String reason = D017Yaml.string(entry.get("reason"), error);
            String expiry = D017Yaml.string(entry.get("expiry"), error);
            ExactFingerprintWaiver waiver;
            try {
                waiver = ExactFingerprintWaiver.create(fingerprint, reason, expiry);
            } catch (RuntimeException exception) {
                throw D017Yaml.failure(error);
            }
            if (waivers.putIfAbsent(fingerprint, waiver) != null) {
                throw D017Yaml.failure(error);
            }
        }
        return List.copyOf(waivers.values());
    }

    private static void requireExactKeys(
            Map<String, Node> values,
            Set<String> allowed,
            Set<String> required,
            ControlDocumentError error)
            throws ControlDocumentException {
        if (!allowed.containsAll(values.keySet())
                || !values.keySet().containsAll(required)) {
            throw D017Yaml.failure(error);
        }
    }

    private static void requireExactValue(
            Node node, String expected, ControlDocumentError error)
            throws ControlDocumentException {
        if (!expected.equals(D017Yaml.string(node, error))) {
            throw D017Yaml.failure(error);
        }
    }

    private static Set<String> orderedDetectorSet(Iterable<String> detectorIds) {
        Set<String> supplied = new LinkedHashSet<>();
        for (String detectorId : detectorIds) {
            supplied.add(detectorId);
        }
        Set<String> ordered = new LinkedHashSet<>();
        for (String detectorId : DETECTOR_ORDER) {
            if (supplied.contains(detectorId)) {
                ordered.add(detectorId);
            }
        }
        return Collections.unmodifiableSet(ordered);
    }

    private static boolean isPortableConfiguredPath(String path, boolean allowRoot) {
        if (path.isEmpty()) {
            return false;
        }
        if (".".equals(path)) {
            return allowRoot;
        }
        if (path.startsWith("/")
                || path.endsWith("/")
                || path.contains("//")
                || path.startsWith("!")) {
            return false;
        }
        for (String segment : path.split("/", -1)) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                return false;
            }
        }
        for (int offset = 0; offset < path.length(); ) {
            int codePoint = path.codePointAt(offset);
            if (codePoint == '\\'
                    || codePoint == ':'
                    || codePoint == 0
                    || codePoint == '*'
                    || codePoint == '?'
                    || codePoint == '['
                    || codePoint == ']'
                    || codePoint == '{'
                    || codePoint == '}'
                    || Character.isISOControl(codePoint)) {
                return false;
            }
            offset += Character.charCount(codePoint);
        }
        return true;
    }
}
