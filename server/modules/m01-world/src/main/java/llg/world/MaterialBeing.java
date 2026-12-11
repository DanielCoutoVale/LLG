package llg.world;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;

public final class MaterialBeing {
    private static final Object HOLDING_LOCK = new Object();
    private final UUID id;
    private volatile SpatialConfiguration spatialConfiguration;
    private volatile MaterialBeing holder;
    private final Set<MaterialBeing> heldBeings = new HashSet<>();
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
        return holder != null;
    }

    public Optional<MaterialBeing> holder() {
        return Optional.ofNullable(holder);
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
        synchronized (HOLDING_LOCK) {
            return cutThroughLocked(instrument, target, random);
        }
    }

    private CuttingResult cutThroughLocked(
            MaterialBeing instrument,
            MaterialBeing target,
            RandomGenerator random) {
        Objects.requireNonNull(instrument, "instrument");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(random, "random");
        if (!exists || !instrument.exists || !target.exists) {
            return CuttingResult.of(CuttingResult.Outcome.UNCHANGED);
        }
        if (instrument == this || target == this || instrument == target
                || instrument.id.equals(target.id) || instrument.id.equals(id) || target.id.equals(id)) {
            return CuttingResult.of(CuttingResult.Outcome.UNCHANGED);
        }
        if (instrument.holder != this) {
            return CuttingResult.of(CuttingResult.Outcome.INSTRUMENT_NOT_HELD);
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
                        instrument.cuttingInstrumentProperties = toolProperties.withoutFunctionality();
                        return CuttingResult.of(CuttingResult.Outcome.INSTRUMENT_BROKEN);
                    }
                    return CuttingResult.of(CuttingResult.Outcome.UNCHANGED);
                }
                if (force <= requiredForce) {
                    return CuttingResult.of(CuttingResult.Outcome.UNCHANGED);
                }

                target.requireNoHoldingRelations();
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
                first.setRequiredCuttingForce(requiredForce);
                second.setRequiredCuttingForce(requiredForce);
                instrument.cuttingInstrumentProperties = toolProperties.afterSuccessfulCut();
                target.exists = false;
                return new CuttingResult(CuttingResult.Outcome.CUT, java.util.List.of(first, second));
            }
        }
    }

    public void hold(MaterialBeing being) {
        Objects.requireNonNull(being, "being");
        synchronized (HOLDING_LOCK) {
            if (!exists || !being.exists) {
                throw new IllegalStateException("Non-existing beings cannot hold or be held");
            }
            for (var current = this; current != null; current = current.holder) {
                if (current.equals(being)) {
                    throw new IllegalArgumentException("Holding cannot form a cycle");
                }
            }
            if (being.holder == this) {
                return;
            }
            if (being.holder != null) {
                throw new UnsupportedOperationException("Multiple holders are not defined");
            }
            if (!heldBeings.add(being)) {
                throw new IllegalArgumentException("A being with this identity is already held");
            }
            being.holder = this;
        }
    }

    public void release(MaterialBeing being) {
        Objects.requireNonNull(being, "being");
        synchronized (HOLDING_LOCK) {
            if (!exists || !being.exists) {
                throw new IllegalStateException("Non-existing beings cannot release or be released");
            }
            if (being.holder == this) {
                heldBeings.remove(being);
                being.holder = null;
            }
        }
    }

    public void moveTo(Vector3 centre) {
        Objects.requireNonNull(centre, "centre");
        synchronized (HOLDING_LOCK) {
            requireExistence();
            if (heldBeings.isEmpty()) {
                spatialConfiguration = spatialConfiguration.withCentre(centre);
                return;
            }
            var old = spatialConfiguration.centre();
            translateHeld(new Vector3(centre.x() - old.x(), centre.y() - old.y(), centre.z() - old.z()), centre);
        }
    }

    public void displace(Vector3 displacement) {
        Objects.requireNonNull(displacement, "displacement");
        synchronized (HOLDING_LOCK) {
            requireExistence();
            translateHeld(displacement, null);
        }
    }

    public void setOrientation(Vector3 front, Vector3 top) {
        synchronized (HOLDING_LOCK) {
            requireExistence();
            spatialConfiguration = spatialConfiguration.withOrientation(front, top);
        }
    }

    private void requireExistence() {
        if (!exists) {
            throw new IllegalStateException("A non-existing being cannot perform physical actions");
        }
    }

    private void translateHeld(Vector3 displacement, Vector3 destination) {
        Map<MaterialBeing, SpatialConfiguration> updates = new LinkedHashMap<>();
        var pending = new ArrayList<MaterialBeing>();
        pending.add(this);
        for (int i = 0; i < pending.size(); i++) {
            var being = pending.get(i);
            var centre = being.spatialConfiguration.centre();
            var next = being == this && destination != null ? destination : new Vector3(
                    centre.x() + displacement.x(),
                    centre.y() + displacement.y(),
                    centre.z() + displacement.z());
            updates.put(being, being.spatialConfiguration.withCentre(next));
            pending.addAll(being.heldBeings);
        }
        updates.forEach((being, spatial) -> being.spatialConfiguration = spatial);
    }

    private void requireNoHoldingRelations() {
        if (holder != null || !heldBeings.isEmpty()) {
            throw new UnsupportedOperationException("Destruction of beings in holding relations is not defined");
        }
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
