package llg.world;

import java.util.List;
import java.util.Objects;

public record CuttingResult(Outcome outcome, List<MaterialBeing> resultingBeings) {
    public CuttingResult {
        Objects.requireNonNull(outcome, "outcome");
        resultingBeings = List.copyOf(resultingBeings);
        if (outcome == Outcome.CUT && resultingBeings.size() != 2) {
            throw new IllegalArgumentException("A successful cut must produce exactly two beings");
        }
        if (outcome == Outcome.CUT
                && resultingBeings.get(0).id().equals(resultingBeings.get(1).id())) {
            throw new IllegalArgumentException("A successful cut must produce distinct beings");
        }
        if (outcome != Outcome.CUT && !resultingBeings.isEmpty()) {
            throw new IllegalArgumentException("An unsuccessful cut cannot produce beings");
        }
    }

    static CuttingResult of(Outcome outcome) {
        return new CuttingResult(outcome, List.of());
    }

    public enum Outcome {
        CUT,
        INSTRUMENT_NOT_HELD,
        INSTRUMENT_BROKEN,
        INSTRUMENT_UNUSABLE,
        UNCONFIGURED,
        UNCHANGED
    }
}
