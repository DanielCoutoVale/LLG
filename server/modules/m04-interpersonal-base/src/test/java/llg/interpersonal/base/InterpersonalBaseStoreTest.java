package llg.interpersonal.base;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

class InterpersonalBaseStoreTest {
    private static InterpersonalBaseStore newStore() throws Exception {
        var ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        var store = new InterpersonalBaseStore(ds);
        store.initialise();
        return store;
    }

    @Test void recordRoundTrips() throws Exception {
        var store = newStore();
        store.save(new InterpersonalBaseRecord("r1", "content one"));
        assertEquals(new InterpersonalBaseRecord("r1", "content one"), store.find("r1").orElseThrow());
    }

    @Test void saveReplacesExistingRecordAndMissingIsEmpty() throws Exception {
        var store = newStore();
        store.save(new InterpersonalBaseRecord("r1", "a"));
        store.save(new InterpersonalBaseRecord("r1", "b"));
        assertEquals("b", store.find("r1").orElseThrow().content());
        assertTrue(store.find("absent").isEmpty());
    }

    @Test void initialiseIsIdempotent() throws Exception {
        var store = newStore();
        store.save(new InterpersonalBaseRecord("r1", "a"));
        store.initialise();
        assertTrue(store.find("r1").isPresent());
    }
}
