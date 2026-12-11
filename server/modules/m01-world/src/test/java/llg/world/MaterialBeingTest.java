package llg.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class MaterialBeingTest {
    @Test
    void distinctBeingsRetainDistinctIdentities() {
        var firstFruit = new MaterialBeing();
        var secondFruit = new MaterialBeing();

        assertNotEquals(firstFruit.id(), secondFruit.id());
        assertEquals(firstFruit, new MaterialBeing(firstFruit.id()));
    }
}
