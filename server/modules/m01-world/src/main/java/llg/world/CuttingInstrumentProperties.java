package llg.world;

public record CuttingInstrumentProperties(
        double destructionForceLimit,
        int remainingUses,
        boolean functional) {
    public CuttingInstrumentProperties {
        if (!Double.isFinite(destructionForceLimit) || destructionForceLimit < 0.0) {
            throw new IllegalArgumentException("Destruction force limit must be finite and nonnegative");
        }
        if (remainingUses < 0) {
            throw new IllegalArgumentException("Remaining uses must be nonnegative");
        }
    }

    public boolean isUsable() {
        return functional && remainingUses > 0;
    }

    CuttingInstrumentProperties afterSuccessfulCut() {
        return new CuttingInstrumentProperties(destructionForceLimit, remainingUses - 1, functional);
    }

    CuttingInstrumentProperties withoutFunctionality() {
        return new CuttingInstrumentProperties(destructionForceLimit, remainingUses, false);
    }
}
