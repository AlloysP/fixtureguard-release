package dev.fixtureguard.cli;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.fixtureguard.core.report.CanonicalTextV1StringEncoder;

/** Renders one complete D020 diagnostic line. */
public final class DiagnosticV1Renderer {
    private DiagnosticV1Renderer() {}

    public static byte[] render(DiagnosticV1 diagnostic) {
        if (diagnostic == null) {
            throw new NullPointerException("diagnostic is required");
        }

        StringBuilder line = new StringBuilder();
        line.append("fixtureguard.diagnostic.v1 category=");
        line.append(diagnostic.category().token());
        diagnostic.path().ifPresent(path -> {
            line.append(" path=");
            line.append(CanonicalTextV1StringEncoder.encodeQuoted(path));
        });
        line.append('\n');
        return line.toString().getBytes(UTF_8);
    }
}
