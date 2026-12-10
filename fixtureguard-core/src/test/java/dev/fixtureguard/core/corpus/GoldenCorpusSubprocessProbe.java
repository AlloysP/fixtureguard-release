package dev.fixtureguard.core.corpus;

import java.nio.file.Path;

/** Silent test-only subprocess entrypoint for ambient and working-directory evidence. */
final class GoldenCorpusSubprocessProbe {
    private GoldenCorpusSubprocessProbe() {}

    public static void main(String[] arguments) {
        try {
            if (arguments == null || arguments.length != 1) {
                System.exit(2);
                return;
            }
            GoldenCorpusHarness.Corpus corpus =
                    GoldenCorpusHarness.load(Path.of(arguments[0]));
            GoldenCorpusHarness.verifyAll(corpus);
            System.exit(0);
        } catch (Throwable ignored) {
            System.exit(2);
        }
    }
}
