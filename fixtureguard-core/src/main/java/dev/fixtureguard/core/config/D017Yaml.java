package dev.fixtureguard.core.config;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.api.lowlevel.Compose;
import org.snakeyaml.engine.v2.exceptions.YamlVersionException;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.NodeType;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;
import org.snakeyaml.engine.v2.nodes.Tag;
import org.snakeyaml.engine.v2.resolver.CoreScalarResolver;
import org.snakeyaml.engine.v2.resolver.ScalarResolver;
import org.snakeyaml.engine.v2.scanner.Scanner;
import org.snakeyaml.engine.v2.scanner.ScannerImpl;
import org.snakeyaml.engine.v2.scanner.StreamReader;
import org.snakeyaml.engine.v2.schema.Schema;
import org.snakeyaml.engine.v2.tokens.Token;

/** Package-private adaptation of SnakeYAML Engine to the exact D017 semantic profile. */
final class D017Yaml {
    static final int MAX_ENCODED_BYTES = 1_048_576;
    private static final int MAX_COLLECTION_DEPTH = 3;
    private static final LoadSettings SETTINGS = LoadSettings.builder()
            .setLabel("control document")
            .setTagConstructors(Map.of())
            .setAllowDuplicateKeys(false)
            .setAllowRecursiveKeys(false)
            .setAllowNonScalarKeys(false)
            .setMaxAliasesForCollections(0)
            .setEnvConfig(Optional.empty())
            .setParseComments(false)
            .setUseMarks(false)
            .setCodePointLimit(MAX_ENCODED_BYTES)
            .setBufferSize(1_024)
            .setSchema(new D017CoreSchema())
            .setVersionFunction(version -> {
                throw new YamlVersionException(version);
            })
            .build();

    private D017Yaml() {}

    static Node parse(byte[] encoded, ControlDocumentError domainError)
            throws ControlDocumentException {
        if (encoded == null) {
            throw failure(domainError);
        }
        if (encoded.length > MAX_ENCODED_BYTES) {
            throw failure(ControlDocumentError.UNSUPPORTED_OVERSIZED_CONTROL_INPUT);
        }

        byte[] snapshot = encoded.clone();
        if (hasUtf8ByteOrderMark(snapshot)) {
            throw failure(ControlDocumentError.INVALID_CONTROL_ENCODING);
        }

        String source = decode(snapshot);
        try {
            validateTokens(source);
            Node root = new Compose(SETTINGS)
                    .composeString(source)
                    .orElseThrow(() -> failure(ControlDocumentError.INVALID_CONTROL_YAML));
            validateGraph(root, Collections.newSetFromMap(new IdentityHashMap<>()));
            return root;
        } catch (ControlDocumentException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw failure(ControlDocumentError.INVALID_CONTROL_YAML);
        }
    }

    static Map<String, Node> mapping(Node node, ControlDocumentError error)
            throws ControlDocumentException {
        if (!(node instanceof MappingNode mapping) || !Tag.MAP.equals(node.getTag())) {
            throw failure(error);
        }
        Map<String, Node> values = new LinkedHashMap<>();
        for (NodeTuple tuple : mapping.getValue()) {
            ScalarNode key = stringScalar(tuple.getKeyNode(), error);
            if (values.putIfAbsent(key.getValue(), tuple.getValueNode()) != null) {
                throw failure(error);
            }
        }
        return values;
    }

    static SequenceNode sequence(Node node, ControlDocumentError error)
            throws ControlDocumentException {
        if (!(node instanceof SequenceNode sequence) || !Tag.SEQ.equals(node.getTag())) {
            throw failure(error);
        }
        return sequence;
    }

    static String string(Node node, ControlDocumentError error)
            throws ControlDocumentException {
        return stringScalar(node, error).getValue();
    }

    static ControlDocumentException failure(ControlDocumentError error) {
        return new ControlDocumentException(error);
    }

    private static ScalarNode stringScalar(Node node, ControlDocumentError error)
            throws ControlDocumentException {
        if (!(node instanceof ScalarNode scalar) || !Tag.STR.equals(node.getTag())) {
            throw failure(error);
        }
        return scalar;
    }

    private static boolean hasUtf8ByteOrderMark(byte[] encoded) {
        return encoded.length >= 3
                && (encoded[0] & 0xff) == 0xef
                && (encoded[1] & 0xff) == 0xbb
                && (encoded[2] & 0xff) == 0xbf;
    }

    private static String decode(byte[] encoded) throws ControlDocumentException {
        try {
            CharBuffer decoded = StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(encoded));
            return decoded.toString();
        } catch (CharacterCodingException exception) {
            throw failure(ControlDocumentError.INVALID_CONTROL_ENCODING);
        }
    }

    private static void validateTokens(String source) throws ControlDocumentException {
        Scanner scanner = new ScannerImpl(SETTINGS, new StreamReader(SETTINGS, source));
        int depth = 0;
        while (scanner.hasNext()) {
            Token.ID id = scanner.next().getTokenId();
            switch (id) {
                case Directive, Tag, Anchor, Alias ->
                    throw failure(ControlDocumentError.INVALID_CONTROL_YAML);
                case BlockMappingStart, BlockSequenceStart, FlowMappingStart, FlowSequenceStart -> {
                    depth++;
                    if (depth > MAX_COLLECTION_DEPTH) {
                        throw failure(ControlDocumentError.INVALID_CONTROL_YAML);
                    }
                }
                case BlockEnd, FlowMappingEnd, FlowSequenceEnd -> depth--;
                default -> {
                    // All remaining tokens are ordinary YAML presentation tokens.
                }
            }
        }
        if (depth != 0) {
            throw failure(ControlDocumentError.INVALID_CONTROL_YAML);
        }
    }

    private static void validateGraph(Node node, Set<Node> encountered)
            throws ControlDocumentException {
        if (!encountered.add(node)
                || node.isRecursive()
                || node.getAnchor().isPresent()) {
            throw failure(ControlDocumentError.INVALID_CONTROL_YAML);
        }
        NodeType type = node.getNodeType();
        switch (type) {
            case SCALAR -> validateScalarTag(node.getTag());
            case SEQUENCE -> {
                if (!Tag.SEQ.equals(node.getTag())) {
                    throw failure(ControlDocumentError.INVALID_CONTROL_YAML);
                }
                for (Node child : ((SequenceNode) node).getValue()) {
                    validateGraph(child, encountered);
                }
            }
            case MAPPING -> {
                if (!Tag.MAP.equals(node.getTag())) {
                    throw failure(ControlDocumentError.INVALID_CONTROL_YAML);
                }
                Set<String> keys = new LinkedHashSet<>();
                for (NodeTuple tuple : ((MappingNode) node).getValue()) {
                    Node keyNode = tuple.getKeyNode();
                    if (!(keyNode instanceof ScalarNode key)
                            || !Tag.STR.equals(keyNode.getTag())
                            || "<<".equals(key.getValue())
                            || !keys.add(key.getValue())) {
                        throw failure(ControlDocumentError.INVALID_CONTROL_YAML);
                    }
                    validateGraph(keyNode, encountered);
                    validateGraph(tuple.getValueNode(), encountered);
                }
            }
            default -> throw failure(ControlDocumentError.INVALID_CONTROL_YAML);
        }
    }

    private static void validateScalarTag(Tag tag) throws ControlDocumentException {
        if (!(Tag.STR.equals(tag)
                || Tag.NULL.equals(tag)
                || Tag.BOOL.equals(tag)
                || Tag.INT.equals(tag)
                || Tag.FLOAT.equals(tag))) {
            throw failure(ControlDocumentError.INVALID_CONTROL_YAML);
        }
    }

    private static final class D017CoreSchema implements Schema {
        private final ScalarResolver resolver = new D017CoreScalarResolver();

        @Override
        public ScalarResolver getScalarResolver() {
            return resolver;
        }

        @Override
        public Map<Tag, org.snakeyaml.engine.v2.api.ConstructNode>
                getSchemaTagConstructors() {
            return Map.of();
        }
    }

    private static final class D017CoreScalarResolver implements ScalarResolver {
        private final ScalarResolver core = new CoreScalarResolver(false);

        @Override
        public Tag resolve(String value, Boolean implicit) {
            Tag resolved = core.resolve(value, implicit);
            return Tag.ENV_TAG.equals(resolved) ? Tag.STR : resolved;
        }
    }
}
