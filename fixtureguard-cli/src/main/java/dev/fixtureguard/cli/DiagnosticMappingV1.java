package dev.fixtureguard.cli;

import java.util.Objects;

/** One fixed D020 category and path-disposition mapping. */
record DiagnosticMappingV1(
        DiagnosticCategoryV1 category,
        DiagnosticPathDisposition pathDisposition) {

    DiagnosticMappingV1 {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(pathDisposition, "pathDisposition");
    }
}
