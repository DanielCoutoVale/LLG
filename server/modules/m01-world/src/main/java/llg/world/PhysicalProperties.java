package llg.world;

import java.util.Objects;

public record PhysicalProperties(double mass, double hardness, CuboidDimensions dimensions) {
    public PhysicalProperties {
        if (!Double.isFinite(mass) || mass <= 0.0) {
            throw new IllegalArgumentException("Mass must be finite and positive");
        }
        if (!Double.isFinite(hardness) || hardness < 0.0) {
            throw new IllegalArgumentException("Hardness must be finite and nonnegative");
        }
        Objects.requireNonNull(dimensions, "dimensions");
    }

    PhysicalProperties halved(double massEach, CuboidDimensions.Axis axis) {
        return new PhysicalProperties(massEach, hardness, dimensions.halved(axis));
    }
}
