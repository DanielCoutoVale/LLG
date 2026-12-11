package llg.world;

import java.util.Objects;

public record Vector3(double x, double y, double z) {
    public Vector3 {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Vector coordinates must be finite");
        }
    }

    public double dot(Vector3 other) {
        Objects.requireNonNull(other, "other");
        return x * other.x + y * other.y + z * other.z;
    }

    public double length() {
        return Math.hypot(Math.hypot(x, y), z);
    }
}
