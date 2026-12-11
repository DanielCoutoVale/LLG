package llg.world;

import java.util.Objects;

public record SpatialConfiguration(Vector3 centre, Vector3 front, Vector3 top) {
    public static final double ORIENTATION_TOLERANCE = 1e-9;

    public SpatialConfiguration {
        Objects.requireNonNull(centre, "centre");
        Objects.requireNonNull(front, "front");
        Objects.requireNonNull(top, "top");
        if (!isUnit(front) || !isUnit(top)) {
            throw new IllegalArgumentException("Orientation vectors must be unit vectors");
        }
        if (Math.abs(front.dot(top)) > ORIENTATION_TOLERANCE) {
            throw new IllegalArgumentException("Orientation vectors must be orthogonal");
        }
    }

    public static SpatialConfiguration atOrigin() {
        return new SpatialConfiguration(
                new Vector3(0.0, 0.0, 0.0),
                new Vector3(1.0, 0.0, 0.0),
                new Vector3(0.0, 1.0, 0.0));
    }

    public SpatialConfiguration withCentre(Vector3 newCentre) {
        return new SpatialConfiguration(newCentre, front, top);
    }

    public SpatialConfiguration withOrientation(Vector3 newFront, Vector3 newTop) {
        return new SpatialConfiguration(centre, newFront, newTop);
    }

    private static boolean isUnit(Vector3 vector) {
        return Math.abs(vector.length() - 1.0) <= ORIENTATION_TOLERANCE;
    }
}
