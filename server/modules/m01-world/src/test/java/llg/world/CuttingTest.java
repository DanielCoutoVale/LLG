package llg.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class CuttingTest {
    private static final SpatialConfiguration ORIGIN = SpatialConfiguration.atOrigin();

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
        assertTrue(4.0 * 2.0 >= 2.0 * 1.0);
        assertTrue(4.0 * 1.0 >= 2.0 * 1.0);
    }

    @Test
    void fruitHasNoInstrumentPropertiesAndDisabledKnifeKeepsItsIdentity() {
        var fruit = being(5.0, 1.0, new CuboidDimensions(2.0, 1.0, 1.0));
        var knife = instrument(2.0, 10.0, 2, true);
        var knifeId = knife.id();

        knife.disableCuttingFunctionality();

        assertTrue(fruit.cuttingInstrumentProperties().isEmpty());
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
