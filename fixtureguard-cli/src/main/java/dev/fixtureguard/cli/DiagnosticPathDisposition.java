package dev.fixtureguard.cli;

/** The exact D020 disposition for a safe relative-path record. */
enum DiagnosticPathDisposition {
    ELIGIBLE,
    PATH_SCOPED_ONLY,
    OMIT
}
