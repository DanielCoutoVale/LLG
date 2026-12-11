package llg.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MaterialBeingTest {
    @Test
    void distinctBeingsRetainDistinctIdentities() {
        var firstFruit = new MaterialBeing();
        var secondFruit = new MaterialBeing();

        assertNotEquals(firstFruit.id(), secondFruit.id());
        assertEquals(firstFruit, new MaterialBeing(firstFruit.id()));
    }

    @Test
    void movingBeingChangesItsCentreWithoutChangingItsOrientation() {
        var fruit = new MaterialBeing();
        var originalFront = fruit.spatialConfiguration().front();
        var originalTop = fruit.spatialConfiguration().top();
        var destination = new Vector3(3.0, -2.0, 5.0);

        fruit.moveTo(destination);

        assertEquals(destination, fruit.spatialConfiguration().centre());
        assertEquals(originalFront, fruit.spatialConfiguration().front());
        assertEquals(originalTop, fruit.spatialConfiguration().top());
    }

    @Test
    void displacingBeingAddsToItsCentreWithoutChangingItsOrientation() {
        var fruit = new MaterialBeing();
        var originalFront = fruit.spatialConfiguration().front();
        var originalTop = fruit.spatialConfiguration().top();

        fruit.displace(new Vector3(3.0, -2.0, 5.0));
        fruit.displace(new Vector3(-1.0, 4.0, 2.0));

        assertEquals(new Vector3(2.0, 2.0, 7.0), fruit.spatialConfiguration().centre());
        assertEquals(originalFront, fruit.spatialConfiguration().front());
        assertEquals(originalTop, fruit.spatialConfiguration().top());
    }

    @Test
    void holdingAndReleasingIdentifiesTheHolderAndCouplesTranslation() {
        var firstHolder = new MaterialBeing();
        var secondHolder = new MaterialBeing();
        var fruit = new MaterialBeing();
        var otherFruit = new MaterialBeing();
        fruit.moveTo(new Vector3(1.0, 2.0, 3.0));
        otherFruit.moveTo(new Vector3(-1.0, -2.0, -3.0));

        assertFalse(fruit.isHeld());
        firstHolder.hold(fruit);
        secondHolder.hold(otherFruit);
        assertTrue(fruit.isHeld());
        assertEquals(firstHolder, fruit.holder().orElseThrow());
        assertEquals(secondHolder, otherFruit.holder().orElseThrow());

        firstHolder.displace(new Vector3(3.0, -2.0, 5.0));
        assertEquals(new Vector3(4.0, 0.0, 8.0), fruit.spatialConfiguration().centre());
        assertEquals(new Vector3(-1.0, -2.0, -3.0), otherFruit.spatialConfiguration().centre());

        firstHolder.release(fruit);
        assertFalse(fruit.isHeld());
        assertTrue(fruit.holder().isEmpty());
        firstHolder.displace(new Vector3(1.0, 1.0, 1.0));
        assertEquals(new Vector3(4.0, 0.0, 8.0), fruit.spatialConfiguration().centre());
        assertTrue(otherFruit.isHeld());
    }

    @Test
    void movingHolderTranslatesHeldBeingAndPreservesOrientations() {
        var holder = new MaterialBeing();
        var fruit = new MaterialBeing();
        fruit.moveTo(new Vector3(2.0, 3.0, 4.0));
        var originalSpatial = fruit.spatialConfiguration();

        holder.hold(fruit);
        holder.moveTo(new Vector3(5.0, 6.0, 7.0));

        assertEquals(new Vector3(7.0, 9.0, 11.0), fruit.spatialConfiguration().centre());
        assertEquals(originalSpatial.front(), fruit.spatialConfiguration().front());
        assertEquals(originalSpatial.top(), fruit.spatialConfiguration().top());
    }

    @Test
    void anotherBeingCannotReleaseOrSimultaneouslyHoldTheHeldBeing() {
        var holder = new MaterialBeing();
        var other = new MaterialBeing();
        var fruit = new MaterialBeing();
        holder.hold(fruit);

        other.release(fruit);
        assertEquals(holder, fruit.holder().orElseThrow());
        assertThrows(UnsupportedOperationException.class, () -> other.hold(fruit));
        assertEquals(holder, fruit.holder().orElseThrow());
    }

    @Test
    void heldBeingsCanCarryOthersWithoutCreatingCycles() {
        var first = new MaterialBeing();
        var second = new MaterialBeing();
        var third = new MaterialBeing();
        first.hold(second);
        second.hold(third);

        assertThrows(IllegalArgumentException.class, () -> third.hold(first));
        assertThrows(IllegalArgumentException.class, () -> first.hold(first));
        first.displace(new Vector3(1.0, 2.0, 3.0));
        assertEquals(first.spatialConfiguration().centre(), second.spatialConfiguration().centre());
        assertEquals(first.spatialConfiguration().centre(), third.spatialConfiguration().centre());
    }

    @Test
    void failedTranslationDoesNotMoveOnlyPartOfHoldingChain() {
        var holder = new MaterialBeing();
        var fruit = new MaterialBeing();
        fruit.moveTo(new Vector3(Double.MAX_VALUE, 0.0, 0.0));
        holder.hold(fruit);

        assertThrows(IllegalArgumentException.class, () -> holder.displace(new Vector3(Double.MAX_VALUE, 0.0, 0.0)));
        assertEquals(new Vector3(0.0, 0.0, 0.0), holder.spatialConfiguration().centre());
        assertEquals(new Vector3(Double.MAX_VALUE, 0.0, 0.0), fruit.spatialConfiguration().centre());
    }

    @Test
    void changingOrientationPreservesCentreAndOrthogonality() {
        var fruit = new MaterialBeing();
        var centre = new Vector3(4.0, 5.0, 6.0);
        fruit.moveTo(centre);

        fruit.setOrientation(new Vector3(0.0, 0.0, 1.0), new Vector3(0.0, 1.0, 0.0));

        var spatial = fruit.spatialConfiguration();
        assertEquals(centre, spatial.centre());
        assertEquals(1.0, spatial.front().length(), 1e-9);
        assertEquals(1.0, spatial.top().length(), 1e-9);
        assertEquals(0.0, spatial.front().dot(spatial.top()), 1e-9);
    }

    @Test
    void rejectsInvalidOrientations() {
        var centre = new Vector3(0.0, 0.0, 0.0);
        var unit = new Vector3(1.0, 0.0, 0.0);
        var perpendicular = new Vector3(0.0, 1.0, 0.0);

        assertThrows(IllegalArgumentException.class,
                () -> new SpatialConfiguration(centre, new Vector3(0.0, 0.0, 0.0), perpendicular));
        assertThrows(IllegalArgumentException.class,
                () -> new SpatialConfiguration(centre, new Vector3(2.0, 0.0, 0.0), perpendicular));
        assertThrows(IllegalArgumentException.class,
                () -> new SpatialConfiguration(centre, unit, unit));
        var fruit = new MaterialBeing();
        var originalSpatial = fruit.spatialConfiguration();
        assertThrows(IllegalArgumentException.class,
                () -> fruit.setOrientation(new Vector3(0.0, 0.0, 0.0), perpendicular));
        assertEquals(originalSpatial, fruit.spatialConfiguration());
    }
}
