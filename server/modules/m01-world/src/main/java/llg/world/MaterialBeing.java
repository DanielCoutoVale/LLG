package llg.world;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.random.RandomGenerator;

public final class MaterialBeing {
    private final UUID id;
    private volatile SpatialConfiguration spatialConfiguration;
    private volatile boolean held;
    private volatile PhysicalProperties physicalProperties;
    private volatile CuttingInstrumentProperties cuttingInstrumentProperties;
    private volatile Double maximumApplicableForce;
    private volatile Double requiredCuttingForce;
    private volatile boolean exists = true;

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

    public MaterialBeing(SpatialConfiguration spatialConfiguration, PhysicalProperties physicalProperties) {
        this(UUID.randomUUID(), spatialConfiguration, physicalProperties);
    }

    public MaterialBeing(UUID id, SpatialConfiguration spatialConfiguration, PhysicalProperties physicalProperties) {
        this(id, spatialConfiguration);
        this.physicalProperties = Objects.requireNonNull(physicalProperties, "physicalProperties");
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

    public boolean exists() {
        return exists;
    }

    public Optional<PhysicalProperties> physicalProperties() {
        return Optional.ofNullable(physicalProperties);
    }

    public Optional<CuttingInstrumentProperties> cuttingInstrumentProperties() {
        return Optional.ofNullable(cuttingInstrumentProperties);
    }

    public OptionalDouble maximumApplicableForce() {
        return maximumApplicableForce == null ? OptionalDouble.empty() : OptionalDouble.of(maximumApplicableForce);
    }

    public OptionalDouble requiredCuttingForce() {
        return requiredCuttingForce == null ? OptionalDouble.empty() : OptionalDouble.of(requiredCuttingForce);
    }

    public boolean isUsableCuttingInstrument() {
        var properties = cuttingInstrumentProperties;
        return exists && properties != null && properties.isUsable();
    }

    public synchronized void configureCuttingInstrument(CuttingInstrumentProperties properties) {
        if (!exists) {
            throw new IllegalStateException("A non-existing being cannot be configured");
        }
        cuttingInstrumentProperties = Objects.requireNonNull(properties, "properties");
    }

    public synchronized void disableCuttingFunctionality() {
        if (cuttingInstrumentProperties != null) {
            cuttingInstrumentProperties = cuttingInstrumentProperties.withoutFunctionality();
        }
    }

    public void setMaximumApplicableForce(double force) {
        maximumApplicableForce = nonnegativeFinite(force, "Maximum applicable force");
    }

    public void setRequiredCuttingForce(double force) {
        requiredCuttingForce = nonnegativeFinite(force, "Required cutting force");
    }

    public CuttingResult cutThrough(
            MaterialBeing instrument,
            MaterialBeing target,
            RandomGenerator random) {
        Objects.requireNonNull(instrument, "instrument");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(random, "random");
        if (instrument == this || target == this || instrument == target
                || instrument.id.equals(target.id) || instrument.id.equals(id) || target.id.equals(id)) {
            return CuttingResult.of(CuttingResult.Outcome.UNCHANGED);
        }
        var force = maximumApplicableForce;
        var toolProperties = instrument.cuttingInstrumentProperties;
        var toolMaterial = instrument.physicalProperties;
        var targetMaterial = target.physicalProperties;
        var requiredForce = target.requiredCuttingForce;
        if (force == null || toolProperties == null || toolMaterial == null
                || targetMaterial == null || requiredForce == null) {
            return CuttingResult.of(CuttingResult.Outcome.UNCONFIGURED);
        }
        var firstLock = instrument.id.compareTo(target.id) < 0 ? instrument : target;
        var secondLock = firstLock == instrument ? target : instrument;
        synchronized (firstLock) {
            synchronized (secondLock) {
                if (!exists || !instrument.exists || !target.exists) {
                    return CuttingResult.of(CuttingResult.Outcome.UNCHANGED);
                }
                toolProperties = instrument.cuttingInstrumentProperties;
                if (toolProperties == null || !toolProperties.isUsable()) {
                    return CuttingResult.of(CuttingResult.Outcome.INSTRUMENT_UNUSABLE);
                }
                toolMaterial = instrument.physicalProperties;
                targetMaterial = target.physicalProperties;
                requiredForce = target.requiredCuttingForce;
                if (toolMaterial == null || targetMaterial == null || requiredForce == null) {
                    return CuttingResult.of(CuttingResult.Outcome.UNCONFIGURED);
                }
                if (toolMaterial.hardness() <= targetMaterial.hardness()) {
                    if (force > toolProperties.destructionForceLimit()) {
                        instrument.exists = false;
                        return CuttingResult.of(CuttingResult.Outcome.INSTRUMENT_DESTROYED);
                    }
                    return CuttingResult.of(CuttingResult.Outcome.UNCHANGED);
                }
                if (force <= requiredForce) {
                    return CuttingResult.of(CuttingResult.Outcome.UNCHANGED);
                }

                var axis = selectLongestAxis(targetMaterial.dimensions(), random);
                var dimension = targetMaterial.dimensions().length(axis);
                var offset = dimension / 4.0;
                var axisVector = axisVector(target.spatialConfiguration, axis);
                var originalCentre = target.spatialConfiguration.centre();
                var firstCentre = translate(originalCentre, axisVector, offset);
                var secondCentre = translate(originalCentre, axisVector, -offset);
                var first = new MaterialBeing(
                        target.spatialConfiguration.withCentre(firstCentre),
                        targetMaterial.halved(targetMaterial.mass() / 2.0, axis));
                var second = new MaterialBeing(
                        target.spatialConfiguration.withCentre(secondCentre),
                        targetMaterial.halved(targetMaterial.mass() / 2.0, axis));
                instrument.cuttingInstrumentProperties = toolProperties.afterSuccessfulCut();
                target.exists = false;
                return new CuttingResult(CuttingResult.Outcome.CUT, java.util.List.of(first, second));
            }
        }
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

    private static CuboidDimensions.Axis selectLongestAxis(
            CuboidDimensions dimensions,
            RandomGenerator random) {
        var longest = Math.max(dimensions.front(), Math.max(dimensions.top(), dimensions.lateral()));
        var candidates = java.util.Arrays.stream(CuboidDimensions.Axis.values())
                .filter(axis -> dimensions.length(axis) == longest)
                .toList();
        return candidates.get(random.nextInt(candidates.size()));
    }

    private static Vector3 axisVector(SpatialConfiguration spatial, CuboidDimensions.Axis axis) {
        return switch (axis) {
            case FRONT -> spatial.front();
            case TOP -> spatial.top();
            case LATERAL -> new Vector3(
                    spatial.front().y() * spatial.top().z() - spatial.front().z() * spatial.top().y(),
                    spatial.front().z() * spatial.top().x() - spatial.front().x() * spatial.top().z(),
                    spatial.front().x() * spatial.top().y() - spatial.front().y() * spatial.top().x());
        };
    }

    private static Vector3 translate(Vector3 centre, Vector3 axis, double distance) {
        return new Vector3(
                centre.x() + axis.x() * distance,
                centre.y() + axis.y() * distance,
                centre.z() + axis.z() * distance);
    }

    private static double nonnegativeFinite(double value, String property) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(property + " must be finite and nonnegative");
        }
        return value;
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
