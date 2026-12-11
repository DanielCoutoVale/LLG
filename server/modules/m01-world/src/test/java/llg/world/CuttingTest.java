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
    void destructionOfBeingInHoldingRelationIsNotDefined() {
        var actor = actorWithForce(20.0);
        var instrument = instrument(3.0, 100.0, 2, true);
        var target = being(10.0, 2.0, new CuboidDimensions(4.0, 2.0, 1.0));
        var holder = new MaterialBeing();
        holder.hold(target);

        assertThrows(UnsupportedOperationException.class, () -> actor.cutThrough(instrument, target, new Random(1)));
        assertTrue(target.exists());
        assertEquals(holder, target.holder().orElseThrow());
        assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());

        holder.release(target);
        assertEquals(CuttingResult.Outcome.CUT, actor.cutThrough(instrument, target, new Random(1)).outcome());

        var weakInstrument = instrument(2.0, 5.0, 2, true);
        var hardTarget = being(5.0, 3.0, new CuboidDimensions(2.0, 1.0, 1.0));
        weakInstrument.hold(new MaterialBeing());
        assertThrows(UnsupportedOperationException.class,
                () -> actor.cutThrough(weakInstrument, hardTarget, new Random(1)));
        assertTrue(weakInstrument.exists());
        assertTrue(hardTarget.exists());
    }

    @Test
    void successfulCutConservesMassAndReplacesTargetWithOrientedHalves() {
        var actor = actorWithForce(20.0);
        var instrument = instrument(3.0, 100.0, 2, true);
        var target = being(10.0, 2.0, new CuboidDimensions(4.0, 2.0, 1.0));

        var result = actor.cutThrough(instrument, target, new Random(1));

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

        var firstCut = actor.cutThrough(instrument, target, new Random(1));

        assertEquals(CuttingResult.Outcome.CUT, firstCut.outcome());
        assertEquals(2, firstCut.resultingBeings().size());
        for (var part : firstCut.resultingBeings()) {
            assertEquals(2.0, part.physicalProperties().orElseThrow().hardness());
            assertEquals(5.5, part.requiredCuttingForce().orElseThrow());
            assertEquals(CuttingResult.Outcome.CUT,
                    actor.cutThrough(instrument, part, new Random(2)).outcome());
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
                actor.cutThrough(instrument, target, new Random(1)).outcome());
        assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
        assertTrue(target.exists());

        actor.setMaximumApplicableForce(5.0);
        var equalForceTarget = being(5.0, 2.0, new CuboidDimensions(2.0, 1.0, 1.0));
        assertEquals(CuttingResult.Outcome.UNCHANGED,
                actor.cutThrough(instrument, equalForceTarget, new Random(1)).outcome());
        assertTrue(equalForceTarget.exists());

        var equalHardnessTarget = being(5.0, 3.0, new CuboidDimensions(2.0, 1.0, 1.0));
        assertEquals(CuttingResult.Outcome.UNCHANGED,
                actor.cutThrough(instrument, equalHardnessTarget, new Random(1)).outcome());
        assertTrue(equalHardnessTarget.exists());

        actor.setMaximumApplicableForce(6.0);
        var insufficientForceTarget = being(5.0, 2.0, new CuboidDimensions(6.0, 1.0, 1.0), 6.0);
        assertEquals(CuttingResult.Outcome.UNCHANGED,
                actor.cutThrough(instrument, insufficientForceTarget, new Random(1)).outcome());
        assertTrue(insufficientForceTarget.exists());
        assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
    }

    @Test
    void destructionRequiresHardnessNotExceedingTargetAndForceExceedingLimit() {
        var actor = actorWithForce(4.0);
        var instrument = instrument(2.0, 5.0, 2, true);
        var target = being(5.0, 3.0, new CuboidDimensions(2.0, 1.0, 1.0));

        assertEquals(CuttingResult.Outcome.UNCHANGED,
                actor.cutThrough(instrument, target, new Random(1)).outcome());
        assertTrue(instrument.exists());
        assertTrue(target.exists());

        actor.setMaximumApplicableForce(5.0);
        assertEquals(CuttingResult.Outcome.UNCHANGED,
                actor.cutThrough(instrument, target, new Random(1)).outcome());
        assertTrue(instrument.exists());

        actor.setMaximumApplicableForce(5.01);
        assertEquals(CuttingResult.Outcome.INSTRUMENT_DESTROYED,
                actor.cutThrough(instrument, target, new Random(1)).outcome());
        assertFalse(instrument.exists());
        assertTrue(target.exists());
        assertEquals(2, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
    }

    @Test
    void repeatedCutsExhaustDurabilityWithoutDestroyingInstrument() {
        var actor = actorWithForce(10.0);
        var instrument = instrument(3.0, 20.0, 2, true);

        for (int use = 0; use < 2; use++) {
            var target = being(4.0, 2.0, new CuboidDimensions(2.0, 1.0, 1.0));
            assertEquals(CuttingResult.Outcome.CUT,
                    actor.cutThrough(instrument, target, new Random(use)).outcome());
        }

        assertTrue(instrument.exists());
        assertFalse(instrument.isUsableCuttingInstrument());
        assertEquals(0, instrument.cuttingInstrumentProperties().orElseThrow().remainingUses());
        var finalTarget = being(4.0, 2.0, new CuboidDimensions(2.0, 1.0, 1.0));
        assertEquals(CuttingResult.Outcome.INSTRUMENT_UNUSABLE,
                actor.cutThrough(instrument, finalTarget, new Random(3)).outcome());
        assertTrue(instrument.exists());
        assertTrue(finalTarget.exists());
    }

    @Test
    void tiedLongestAxisCanOnlyBeSelectedFromEligibleDimensions() {
        var actor = actorWithForce(10.0);
        var instrument = instrument(3.0, 20.0, 20, true);
        var random = new Random(7);

        for (int use = 0; use < 20; use++) {
            var target = being(6.0, 2.0, new CuboidDimensions(4.0, 4.0, 1.0));
            var result = actor.cutThrough(instrument, target, random);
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

        var result = actor.cutThrough(instrument, target, new Random(2));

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
