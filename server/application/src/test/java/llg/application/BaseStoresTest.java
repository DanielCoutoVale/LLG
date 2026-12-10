package llg.application;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class BaseStoresTest {
    @Test void rejectsMissingOrInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> BaseStores.open(Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> BaseStores.open(Map.of("LLG_DATABASE_URL", "jdbc:h2:mem:test")));
        assertThrows(IllegalArgumentException.class,
                () -> BaseStores.open(Map.of("LLG_DATABASE_URL", "jdbc:postgresql://localhost/test")));
        assertThrows(IllegalArgumentException.class, () -> BaseStores.open(Map.of(
                "LLG_DATABASE_URL", "jdbc:postgresql://localhost/test",
                "LLG_DATABASE_USER", "user", "LLG_DATABASE_PASSWORD", " ")));
    }
}
