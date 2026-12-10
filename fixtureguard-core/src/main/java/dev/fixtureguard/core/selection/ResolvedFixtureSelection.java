package dev.fixtureguard.core.selection;

import dev.fixtureguard.core.waiver.ExactFingerprintWaiver;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** One complete immutable configuration-resolved fixture-selection result. */
public final class ResolvedFixtureSelection {
    private final Set<String> detectorIds;
    private final List<ExactFingerprintWaiver> waivers;
    private final List<LoadedFixture> fixtures;

    ResolvedFixtureSelection(
            Set<String> detectorIds,
            List<ExactFingerprintWaiver> waivers,
            List<LoadedFixture> fixtures) {
        this.detectorIds =
                Collections.unmodifiableSet(new LinkedHashSet<>(
                        Objects.requireNonNull(detectorIds, "detectorIds")));
        this.waivers = List.copyOf(Objects.requireNonNull(waivers, "waivers"));
        this.fixtures = List.copyOf(Objects.requireNonNull(fixtures, "fixtures"));
    }

    public Set<String> detectorIds() {
        return detectorIds;
    }

    public List<ExactFingerprintWaiver> waivers() {
        return waivers;
    }

    public List<LoadedFixture> fixtures() {
        return fixtures;
    }
}
