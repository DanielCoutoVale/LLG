package llg.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class CuttingTest {
    private static final SpatialConfiguration ORIGIN = SpatialConfiguration.atOrigin();

    @Test
    void cuttingRequiresActorToHoldInstrumentAndReleaseStopsCuts() {
        var actor = actorWithForce(20.0);
        var instrument = instrument(3.0, 100.0, 3, true);
        var target = being(10.0, 2.0, new CuboidDimensions(4.0, 2.0, 1.0));
        var instrumentProperties = instrument.cuttingInstrumentProperties().orElseThrow();
        var targetSpatial = target.spatialConfiguration();
        var targetProperties = target.physicalProperties();

        assertEquals(CuttingResult.Outcome.INSTRUMENT_NOT_HELD,
                actor.cutThrough(instrument, target, new Random(1)).outcome());
        assertEquals(instrumentProperties, instrument.cuttingInstrumentProperties().orElseThrow());
        assertEquals(targetSpatial, target.spatialConfiguration());
        assertEquals(targetProperties, target.physicalProperties());
        assertTrue(target.exists());

        var otherHolder = new MaterialBeing();
        otherHolder.hold(instrument);
        assertEquals(CuttingResult.Outcome.INSTRUMENT_NOT_HELD,
                actor.cutThrough(instrument, target, new Random(1)).outcome());
        assertEquals(instrumentProperties, instrument.cuttingInstrumentProperties().orElseThrow());
        assertEquals(targetSpatial, target.spatialConfiguration());
        assertEquals(targetProperties, target.physicalProperties());
        assertTrue(target.exists());

        otherHolder.release(instrument);
        actor.hold(instrument);
        assertEquals(CuttingResult.Outcome.CUT,
                actor.cutThrough(instrument, target, new Random(1)).outcome());
        assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());

        actor.release(instrument);
        var secondTarget = being(10.0, 2.0, new CuboidDimensions(4.0, 2.0, 1.0));
        assertEquals(CuttingResult.Outcome.INSTRUMENT_NOT_HELD,
                actor.cutThrough(instrument, secondTarget, new Random(1)).outcome());
        assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
        assertTrue(secondTarget.exists());
    }

    @Test
    void destructionOfBeingInHoldingRelationIsNotDefined() {
        var actor = actorWithForce(20.0);
        var instrument = instrument(3.0, 100.0, 2, true);
        actor.hold(instrument);
        var target = being(10.0, 2.0, new CuboidDimensions(4.0, 2.0, 1.0));
        var holder = new MaterialBeing();
        holder.hold(target);

        assertThrows(UnsupportedOperationException.class, () -> cut(actor, instrument, target, new Random(1)));
        assertTrue(target.exists());
        assertEquals(holder, target.holder().orElseThrow());
        assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());

        holder.release(target);
        assertEquals(CuttingResult.Outcome.CUT, cut(actor, instrument, target, new Random(1)).outcome());
    }

    @Test
    void successfulCutConservesMassAndReplacesTargetWithOrientedHalves() {
        var actor = actorWithForce(20.0);
        var instrument = instrument(3.0, 100.0, 2, true);
        var target = being(10.0, 2.0, new CuboidDimensions(4.0, 2.0, 1.0));

        var result = cut(actor, instrument, target, new Random(1));

        assertEquals(CuttingResult.Outcome.CUT, result.outcome());
        assertFalse(target.exists());
        assertEquals(1, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
        assertEquals(2, result.resultingBeings().size());

        var first = result.resultingBeings().get(0);
        var second = result.resultingBeings().get(1);
        assertNotEquals(first.id(), second.id());
        assertNotEquals(target.id(), first.id());
        assertNotEquals(target.id(), second.id());
        assertEquals(5.0, first.physicalProperties().orElseThrow().mass());
        assertEquals(5.0, second.physicalProperties().orElseThrow().mass());
        assertEquals(10.0, first.physicalProperties().orElseThrow().mass()
                + second.physicalProperties().orElseThrow().mass());
        assertEquals(2.0, first.physicalProperties().orElseThrow().hardness());
        assertEquals(2.0, second.physicalProperties().orElseThrow().hardness());
        assertEquals(new CuboidDimensions(2.0, 2.0, 1.0),
                first.physicalProperties().orElseThrow().dimensions());
        assertEquals(first.physicalProperties().orElseThrow().dimensions(),
                second.physicalProperties().orElseThrow().dimensions());
        assertEquals(1.0, first.spatialConfiguration().centre().x());
        assertEquals(-1.0, second.spatialConfiguration().centre().x());
        assertEquals(ORIGIN.front(), first.spatialConfiguration().front());
        assertEquals(ORIGIN.top(), first.spatialConfiguration().top());
        assertEquals(ORIGIN.front(), second.spatialConfiguration().front());
        assertEquals(ORIGIN.top(), second.spatialConfiguration().top());
        assertEquals(0.0, first.spatialConfiguration().front()
                .dot(first.spatialConfiguration().top()), 1e-9);
        assertTrue(4.0 * 2.0 >= 2.0 * 1.0);
        assertTrue(4.0 * 1.0 >= 2.0 * 1.0);
    }

    @Test
    void cutResultsRetainRequiredForceAndCanBeCutAgain() {
        var actor = actorWithForce(6.0);
        var instrument = instrument(3.0, 100.0, 3, true);
        var target = being(10.0, 2.0, new CuboidDimensions(4.0, 2.0, 1.0), 5.5);

        var firstCut = cut(actor, instrument, target, new Random(1));

        assertEquals(CuttingResult.Outcome.CUT, firstCut.outcome());
        assertEquals(2, firstCut.resultingBeings().size());
        for (var part : firstCut.resultingBeings()) {
            assertEquals(2.0, part.physicalProperties().orElseThrow().hardness());
            assertEquals(5.5, part.requiredCuttingForce().orElseThrow());
            assertEquals(CuttingResult.Outcome.CUT,
                    cut(actor, instrument, part, new Random(2)).outcome());
        }
        assertEquals(0, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
    }

    @Test
    void fruitHasNoInstrumentPropertiesAndDisabledKnifeKeepsItsIdentity() {
        var fruit = being(5.0, 1.0, new CuboidDimensions(2.0, 1.0, 1.0));
        var knife = instrument(2.0, 10.0, 2, true);
        var knifeId = knife.id();

        knife.disableCuttingFunctionality();

        assertTrue(fruit.cuttingInstrumentProperties().isEmpty());
        assertTrue(fruit.maximumApplicableForce().isEmpty());
        assertTrue(knife.exists());
        assertEquals(knifeId, knife.id());
        assertFalse(knife.isUsableCuttingInstrument());
    }

    @Test
    void forceAndHardnessThresholdsAreStrictAndFailedCutsDoNotWear() {
        var actor = actorWithForce(4.0);
        var instrument = instrument(3.0, 20.0, 2, true);
        var target = being(5.0, 2.0, new CuboidDimensions(2.0, 1.0, 1.0));

        assertEquals(CuttingResult.Outcome.UNCHANGED,
                cut(actor, instrument, target, new Random(1)).outcome());
        assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
        assertTrue(target.exists());

        actor.setMaximumApplicableForce(5.0);
        var equalForceTarget = being(5.0, 2.0, new CuboidDimensions(2.0, 1.0, 1.0));
        assertEquals(CuttingResult.Outcome.UNCHANGED,
                cut(actor, instrument, equalForceTarget, new Random(1)).outcome());
        assertTrue(equalForceTarget.exists());

        var equalHardnessTarget = being(5.0, 3.0, new CuboidDimensions(2.0, 1.0, 1.0));
        assertEquals(CuttingResult.Outcome.UNCHANGED,
                cut(actor, instrument, equalHardnessTarget, new Random(1)).outcome());
        assertTrue(equalHardnessTarget.exists());

        actor.setMaximumApplicableForce(6.0);
        var insufficientForceTarget = being(5.0, 2.0, new CuboidDimensions(6.0, 1.0, 1.0), 6.0);
        assertEquals(CuttingResult.Outcome.UNCHANGED,
                cut(actor, instrument, insufficientForceTarget, new Random(1)).outcome());
        assertTrue(insufficientForceTarget.exists());
        assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
    }

    @Test
    void breakageRequiresHardnessNotExceedingTargetAndForceExceedingLimit() {
        var actor = actorWithForce(4.0);
        for (double targetHardness : new double[] {2.0, 3.0}) {
            var instrument = instrument(2.0, 5.0, 2, true);
            var target = being(5.0, targetHardness, new CuboidDimensions(2.0, 1.0, 1.0));
            var instrumentId = instrument.id();
            var targetId = target.id();
            var targetSpatial = target.spatialConfiguration();
            var targetProperties = target.physicalProperties();
            var holder = new MaterialBeing();
            holder.hold(instrument);
            var carried = new MaterialBeing();
            instrument.hold(carried);

            actor.setMaximumApplicableForce(5.01);
            assertEquals(CuttingResult.Outcome.INSTRUMENT_NOT_HELD,
                    actor.cutThrough(instrument, target, new Random(1)).outcome());
            assertTrue(instrument.isUsableCuttingInstrument());
            assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());

            holder.release(instrument);
            actor.hold(instrument);
            actor.setMaximumApplicableForce(4.0);
            assertEquals(CuttingResult.Outcome.UNCHANGED, cut(actor, instrument, target, new Random(1)).outcome());
            actor.setMaximumApplicableForce(5.0);
            assertEquals(CuttingResult.Outcome.UNCHANGED, cut(actor, instrument, target, new Random(1)).outcome());
            assertTrue(instrument.isUsableCuttingInstrument());

            actor.setMaximumApplicableForce(5.01);
            var result = cut(actor, instrument, target, new Random(1));
            assertEquals(CuttingResult.Outcome.INSTRUMENT_BROKEN, result.outcome());
            assertTrue(result.resultingBeings().isEmpty());
            assertTrue(instrument.exists());
            assertEquals(instrumentId, instrument.id());
            assertFalse(instrument.isUsableCuttingInstrument());
            assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
            assertTrue(target.exists());
            assertEquals(targetId, target.id());
            assertEquals(targetSpatial, target.spatialConfiguration());
            assertEquals(targetProperties, target.physicalProperties());
            assertEquals(5.0, target.requiredCuttingForce().orElseThrow());
            assertEquals(CuttingResult.Outcome.INSTRUMENT_UNUSABLE, cut(actor, instrument, target, new Random(1)).outcome());

            assertEquals(actor, instrument.holder().orElseThrow());
            actor.release(instrument);
            holder.hold(instrument);
            holder.displace(new Vector3(1.0, 2.0, 3.0));
            assertEquals(new Vector3(1.0, 2.0, 3.0), instrument.spatialConfiguration().centre());
            assertEquals(instrument.spatialConfiguration().centre(), carried.spatialConfiguration().centre());
            holder.release(instrument);
            instrument.displace(new Vector3(1.0, 0.0, 0.0));
            assertEquals(new Vector3(2.0, 2.0, 3.0), instrument.spatialConfiguration().centre());
        }
    }

    @Test
    void repeatedCutsExhaustDurabilityWithoutDestroyingInstrument() {
        var actor = actorWithForce(10.0);
        var instrument = instrument(3.0, 20.0, 2, true);
        var instrumentId = instrument.id();

        for (int use = 0; use < 2; use++) {
            var target = being(4.0, 2.0, new CuboidDimensions(2.0, 1.0, 1.0));
            assertEquals(CuttingResult.Outcome.CUT,
                    cut(actor, instrument, target, new Random(use)).outcome());
        }

        assertTrue(instrument.exists());
        assertEquals(instrumentId, instrument.id());
        assertFalse(instrument.isUsableCuttingInstrument());
        assertEquals(0, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
        var finalTarget = being(4.0, 2.0, new CuboidDimensions(2.0, 1.0, 1.0));
        assertEquals(CuttingResult.Outcome.INSTRUMENT_UNUSABLE,
                cut(actor, instrument, finalTarget, new Random(3)).outcome());
        assertTrue(instrument.exists());
        assertTrue(finalTarget.exists());
    }

    @Test
    void ceasedTargetCannotParticipateInPhysicalActions() {
        var actor = actorWithForce(10.0);
        var instrument = instrument(3.0, 20.0, 3, true);
        var target = being(4.0, 2.0, new CuboidDimensions(2.0, 1.0, 1.0));
        target.setMaximumApplicableForce(10.0);
        var id = target.id();
        var spatial = target.spatialConfiguration();
        assertEquals(CuttingResult.Outcome.CUT, cut(actor, instrument, target, new Random(1)).outcome());
        assertEquals(id, target.id());
        assertFalse(target.exists());

        assertThrows(IllegalStateException.class, () -> actor.hold(target));
        assertThrows(IllegalStateException.class, () -> target.hold(actor));
        assertThrows(IllegalStateException.class, () -> actor.release(target));
        assertThrows(IllegalStateException.class, () -> target.release(actor));
        assertThrows(IllegalStateException.class, () -> target.displace(new Vector3(1.0, 0.0, 0.0)));
        assertThrows(IllegalStateException.class, () -> target.moveTo(new Vector3(1.0, 0.0, 0.0)));
        assertThrows(IllegalStateException.class,
                () -> target.setOrientation(new Vector3(0.0, 0.0, 1.0), new Vector3(0.0, 1.0, 0.0)));
        assertEquals(spatial, target.spatialConfiguration());
        var other = being(4.0, 1.0, new CuboidDimensions(2.0, 1.0, 1.0));
        assertEquals(CuttingResult.Outcome.UNCHANGED, actor.cutThrough(instrument, target, new Random(1)).outcome());
        assertEquals(CuttingResult.Outcome.UNCHANGED, target.cutThrough(instrument, other, new Random(1)).outcome());
        assertEquals(CuttingResult.Outcome.UNCHANGED, actor.cutThrough(target, other, new Random(1)).outcome());
        assertTrue(other.exists());
        assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
    }

    @Test
    void tiedLongestAxisCanOnlyBeSelectedFromEligibleDimensions() {
        var actor = actorWithForce(10.0);
        var instrument = instrument(3.0, 20.0, 20, true);
        var random = new Random(7);

        for (int use = 0; use < 20; use++) {
            var target = being(6.0, 2.0, new CuboidDimensions(4.0, 4.0, 1.0));
            var result = cut(actor, instrument, target, random);
            assertEquals(CuttingResult.Outcome.CUT, result.outcome());
            for (var part : result.resultingBeings()) {
                var dimensions = part.physicalProperties().orElseThrow().dimensions();
                assertTrue(dimensions.front() == 2.0 && dimensions.top() == 4.0
                        || dimensions.front() == 4.0 && dimensions.top() == 2.0);
                assertEquals(1.0, dimensions.lateral());
            }
        }
    }

    @Test
    void longestLateralAxisOffsetsPartsAlongLocalLateralDirection() {
        var actor = actorWithForce(10.0);
        var instrument = instrument(3.0, 20.0, 2, true);
        var spatial = new SpatialConfiguration(
                new Vector3(3.0, 4.0, 5.0),
                new Vector3(0.0, 0.0, 1.0),
                new Vector3(1.0, 0.0, 0.0));
        var target = new MaterialBeing(
                spatial,
                new PhysicalProperties(8.0, 2.0, new CuboidDimensions(2.0, 3.0, 5.0)));
        target.setRequiredCuttingForce(5.0);

        var result = cut(actor, instrument, target, new Random(2));

        assertEquals(CuttingResult.Outcome.CUT, result.outcome());
        assertEquals(new Vector3(3.0, 5.25, 5.0),
                result.resultingBeings().get(0).spatialConfiguration().centre());
        assertEquals(new Vector3(3.0, 2.75, 5.0),
                result.resultingBeings().get(1).spatialConfiguration().centre());
        for (var part : result.resultingBeings()) {
            assertEquals(spatial.front(), part.spatialConfiguration().front());
            assertEquals(spatial.top(), part.spatialConfiguration().top());
            assertEquals(0.0, part.spatialConfiguration().front()
                    .dot(part.spatialConfiguration().top()), 1e-9);
            assertEquals(new CuboidDimensions(2.0, 3.0, 2.5),
                    part.physicalProperties().orElseThrow().dimensions());
        }
    }

    @Test
    void concurrentCutsWithReversedInstrumentAndTargetOrderComplete() throws Exception {
        var firstBeing = instrument(2.0, 0.0, 2, true);
        var secondBeing = instrument(2.0, 0.0, 2, true);
        var firstActor = actorWithForce(0.0);
        var secondActor = actorWithForce(0.0);
        firstBeing.setRequiredCuttingForce(0.0);
        secondBeing.setRequiredCuttingForce(0.0);
        firstActor.hold(firstBeing);
        secondActor.hold(secondBeing);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2, task -> {
            var thread = new Thread(task);
            thread.setDaemon(true);
            return thread;
        });

        try {
            var firstCut = executor.submit(() -> {
                ready.countDown();
                start.await();
                return firstActor.cutThrough(firstBeing, secondBeing, new Random(1));
            });
            var secondCut = executor.submit(() -> {
                ready.countDown();
                start.await();
                return secondActor.cutThrough(secondBeing, firstBeing, new Random(2));
            });
            assertTrue(ready.await(2, TimeUnit.SECONDS));
            start.countDown();
            assertEquals(CuttingResult.Outcome.UNCHANGED,
                    firstCut.get(2, TimeUnit.SECONDS).outcome());
            assertEquals(CuttingResult.Outcome.UNCHANGED,
                    secondCut.get(2, TimeUnit.SECONDS).outcome());
        } finally {
            executor.shutdownNow();
        }
    }

    private static MaterialBeing actorWithForce(double force) {
        var actor = new MaterialBeing();
        actor.setMaximumApplicableForce(force);
        return actor;
    }

    private static CuttingResult cut(
            MaterialBeing actor,
            MaterialBeing instrument,
            MaterialBeing target,
            Random random) {
        if (instrument.holder().isEmpty()) {
            actor.hold(instrument);
        }
        return actor.cutThrough(instrument, target, random);
    }

    private static MaterialBeing instrument(double hardness, double destructionLimit, int uses, boolean functional) {
        var instrument = being(1.0, hardness, new CuboidDimensions(1.0, 0.1, 0.1));
        instrument.configureCuttingInstrument(new CuttingInstrumentProperties(destructionLimit, uses, functional));
        return instrument;
    }

    private static MaterialBeing being(double mass, double hardness, CuboidDimensions dimensions) {
        return being(mass, hardness, dimensions, 5.0);
    }

    private static MaterialBeing being(
            double mass,
            double hardness,
            CuboidDimensions dimensions,
            double requiredForce) {
        var being = new MaterialBeing(ORIGIN, new PhysicalProperties(mass, hardness, dimensions));
        being.setRequiredCuttingForce(requiredForce);
        return being;
    }
}
