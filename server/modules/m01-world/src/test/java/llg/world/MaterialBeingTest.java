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
    void holdingAndReleasingBeingChangesItsPhysicalHeldState() {
        var fruit = new MaterialBeing();
        var otherFruit = new MaterialBeing();

        assertFalse(fruit.isHeld());
        assertFalse(otherFruit.isHeld());

        fruit.hold();

        assertTrue(fruit.isHeld());
        assertFalse(otherFruit.isHeld());

        fruit.release();

        assertFalse(fruit.isHeld());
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
