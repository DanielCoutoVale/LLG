package llg;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import llg.experiential.base.ExperientialBaseRecord;
import llg.experiential.base.ExperientialBaseStore;
import llg.interpersonal.base.InterpersonalBaseRecord;
import llg.interpersonal.base.InterpersonalBaseStore;
import llg.logical.base.LogicalBaseRecord;
import llg.logical.base.LogicalBaseStore;
import llg.textual.base.TextualBaseRecord;
import llg.textual.base.TextualBaseStore;

class PersistenceIsolationTest {
    @Test void baseModulesKeepRecordsInSeparateSchemas() throws Exception {
        var ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        var interpersonal = new InterpersonalBaseStore(ds);
        var textual = new TextualBaseStore(ds);
        var experiential = new ExperientialBaseStore(ds);
        var logical = new LogicalBaseStore(ds);
        interpersonal.initialise();
        textual.initialise();
        experiential.initialise();
        logical.initialise();

        interpersonal.save(new InterpersonalBaseRecord("same-id", "interpersonal"));
        textual.save(new TextualBaseRecord("same-id", "textual"));
        experiential.save(new ExperientialBaseRecord("same-id", "experiential"));

        assertEquals("interpersonal", interpersonal.find("same-id").orElseThrow().content());
        assertEquals("textual", textual.find("same-id").orElseThrow().content());
        assertEquals("experiential", experiential.find("same-id").orElseThrow().content());
        assertTrue(logical.find("same-id").isEmpty());

        logical.save(new LogicalBaseRecord("same-id", "logical"));
        textual.save(new TextualBaseRecord("same-id", "textual updated"));
        assertEquals("logical", logical.find("same-id").orElseThrow().content());
        assertEquals("interpersonal", interpersonal.find("same-id").orElseThrow().content());

        List<String> tables = new ArrayList<>();
        try (var c = ds.getConnection(); var s = c.createStatement();
             var r = s.executeQuery("SELECT table_schema FROM information_schema.tables "
                 + "WHERE table_name = 'RECORDS' ORDER BY table_schema")) {
            while (r.next()) tables.add(r.getString(1).toLowerCase());
        }
        assertEquals(List.of("experiential_base", "interpersonal_base", "logical_base", "textual_base"), tables);
    }
}
