package llg.world;

import java.util.Objects;
import java.util.UUID;

public final class MaterialBeing {
    private final UUID id;
    private volatile SpatialConfiguration spatialConfiguration;
    private volatile boolean held;

    public MaterialBeing(UUID id) {
        this(id, SpatialConfiguration.atOrigin());
    }

    public MaterialBeing() {
        this(UUID.randomUUID());
    }

    public MaterialBeing(UUID id, SpatialConfiguration spatialConfiguration) {
        this.id = Objects.requireNonNull(id, "id");
        this.spatialConfiguration = Objects.requireNonNull(spatialConfiguration, "spatialConfiguration");
    }

    public UUID id() {
        return id;
    }

    public SpatialConfiguration spatialConfiguration() {
        return spatialConfiguration;
    }

    public boolean isHeld() {
        return held;
    }

    public synchronized void hold() {
        held = true;
    }

    public synchronized void release() {
        held = false;
    }

    public synchronized void moveTo(Vector3 centre) {
        spatialConfiguration = spatialConfiguration.withCentre(centre);
    }

    public synchronized void displace(Vector3 displacement) {
        Objects.requireNonNull(displacement, "displacement");
        var centre = spatialConfiguration.centre();
        spatialConfiguration = spatialConfiguration.withCentre(new Vector3(
                centre.x() + displacement.x(),
                centre.y() + displacement.y(),
                centre.z() + displacement.z()));
    }

    public synchronized void setOrientation(Vector3 front, Vector3 top) {
        spatialConfiguration = spatialConfiguration.withOrientation(front, top);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof MaterialBeing being && id.equals(being.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "MaterialBeing[id=" + id + "]";
    }
}
