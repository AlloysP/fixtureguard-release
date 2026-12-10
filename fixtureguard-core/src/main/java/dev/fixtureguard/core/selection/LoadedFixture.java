package dev.fixtureguard.core.selection;

import java.util.Objects;

/** One selected fixture whose complete text is held only in memory for later core evaluation. */
public final class LoadedFixture {
    private final String relativePath;
    private final String content;

    LoadedFixture(String relativePath, String content) {
        this.relativePath = Objects.requireNonNull(relativePath, "relativePath");
        this.content = Objects.requireNonNull(content, "content");
    }

    public String relativePath() {
        return relativePath;
    }

    public String content() {
        return content;
    }

    @Override
    public String toString() {
        return "LoadedFixture[relativePath=" + relativePath + "]";
    }
}
