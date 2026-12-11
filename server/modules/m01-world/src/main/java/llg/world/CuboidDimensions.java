package llg.world;

public record CuboidDimensions(double front, double top, double lateral) {
    public CuboidDimensions {
        if (!isPositiveFinite(front) || !isPositiveFinite(top) || !isPositiveFinite(lateral)) {
            throw new IllegalArgumentException("Cuboid dimensions must be finite and positive");
        }
    }

    CuboidDimensions halved(Axis axis) {
        return switch (axis) {
            case FRONT -> new CuboidDimensions(front / 2.0, top, lateral);
            case TOP -> new CuboidDimensions(front, top / 2.0, lateral);
            case LATERAL -> new CuboidDimensions(front, top, lateral / 2.0);
        };
    }

    double length(Axis axis) {
        return switch (axis) {
            case FRONT -> front;
            case TOP -> top;
            case LATERAL -> lateral;
        };
    }

    enum Axis {
        FRONT,
        TOP,
        LATERAL
    }

    private static boolean isPositiveFinite(double value) {
        return Double.isFinite(value) && value > 0.0;
    }
}
