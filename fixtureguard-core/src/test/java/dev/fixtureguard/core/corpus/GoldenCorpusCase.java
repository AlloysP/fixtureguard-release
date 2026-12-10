package dev.fixtureguard.core.corpus;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/** One test-only closed golden-corpus case descriptor. */
record GoldenCorpusCase(
        String id,
        String origin,
        Path configuration,
        LocalDate referenceDate,
        DetectorMode detectorMode,
        List<String> detectorIds,
        Outcome outcome) {
    enum DetectorMode {
        DEFAULT,
        EXPLICIT
    }

    enum Outcome {
        CLEAN,
        FAILING,
        MISSING_NOMINATION
    }
}
