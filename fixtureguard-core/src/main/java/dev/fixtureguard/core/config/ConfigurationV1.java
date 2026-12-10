package dev.fixtureguard.core.config;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Immutable semantic configuration produced from one complete configuration-v1 document. */
public final class ConfigurationV1 {
    private final List<String> paths;
    private final Set<String> detectorIds;
    private final String waiverFile;

    ConfigurationV1(List<String> paths, Set<String> detectorIds, String waiverFile) {
        this.paths = List.copyOf(paths);
        this.detectorIds =
                Collections.unmodifiableSet(new LinkedHashSet<>(detectorIds));
        this.waiverFile = waiverFile;
    }

    public List<String> paths() {
        return paths;
    }

    public Set<String> detectorIds() {
        return detectorIds;
    }

    public Optional<String> waiverFile() {
        return Optional.ofNullable(waiverFile);
    }

    @Override
    public boolean equals(Object other) {
        return this == other
                || (other instanceof ConfigurationV1 that
                        && paths.equals(that.paths)
                        && detectorIds.equals(that.detectorIds)
                        && Objects.equals(waiverFile, that.waiverFile));
    }

    @Override
    public int hashCode() {
        return Objects.hash(paths, detectorIds, waiverFile);
    }
}
