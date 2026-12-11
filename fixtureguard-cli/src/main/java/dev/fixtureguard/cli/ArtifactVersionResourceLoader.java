package dev.fixtureguard.cli;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;

/**
 * Loads the one Maven-filtered CLI artifact-version token from the defining
 * class loader.
 */
final class ArtifactVersionResourceLoader {
    private ArtifactVersionResourceLoader() {}

    static String load() throws InvalidArtifactVersionException {
        return loadForTest(FixturePrivacyLintCli.class.getClassLoader());
    }

    static String loadForTest(ClassLoader classLoader)
            throws InvalidArtifactVersionException {
        try {
            Enumeration<URL> resources =
                    classLoader.getResources(
                            "dev/fixtureguard/cli/artifact-version.txt");
            if (!resources.hasMoreElements()) {
                throw new InvalidArtifactVersionException();
            }
            URL resource = resources.nextElement();
            if (resource == null || resources.hasMoreElements()) {
                throw new InvalidArtifactVersionException();
            }

            byte[] encoded;
            try (InputStream input = resource.openStream()) {
                encoded = input.readAllBytes();
            }
            return decodeToken(encoded);
        } catch (InvalidArtifactVersionException invalid) {
            throw invalid;
        } catch (IOException | RuntimeException ignored) {
            throw new InvalidArtifactVersionException();
        }
    }

    private static String decodeToken(byte[] encoded)
            throws InvalidArtifactVersionException {
        String line;
        try {
            line =
                    StandardCharsets.UTF_8
                            .newDecoder()
                            .onMalformedInput(CodingErrorAction.REPORT)
                            .onUnmappableCharacter(CodingErrorAction.REPORT)
                            .decode(ByteBuffer.wrap(encoded))
                            .toString();
        } catch (CharacterCodingException ignored) {
            throw new InvalidArtifactVersionException();
        }

        int finalLf = line.length() - 1;
        if (finalLf < 1 || line.charAt(finalLf) != '\n') {
            throw new InvalidArtifactVersionException();
        }
        if (line.indexOf('\n') != finalLf
                || line.indexOf('\r') >= 0
                || line.charAt(0) == '\uFEFF') {
            throw new InvalidArtifactVersionException();
        }

        String token = line.substring(0, finalLf);
        int first = token.codePointAt(0);
        int last = token.codePointBefore(token.length());
        if (Character.isWhitespace(first)
                || Character.isSpaceChar(first)
                || Character.isWhitespace(last)
                || Character.isSpaceChar(last)) {
            throw new InvalidArtifactVersionException();
        }
        return token;
    }
}
