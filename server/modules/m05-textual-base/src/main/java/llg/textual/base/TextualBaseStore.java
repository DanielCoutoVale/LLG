package llg.textual.base;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import java.util.Optional;

/** Stores records of this module in its own database schema, {@code textual_base}. */
public final class TextualBaseStore {
    public static final String SCHEMA = "textual_base";
    private static final String TABLE = SCHEMA + ".records";

    private final DataSource dataSource;

    public TextualBaseStore(DataSource dataSource) {
        this.dataSource = java.util.Objects.requireNonNull(dataSource);
    }

    /** Creates the module-owned schema and table if they do not exist. */
    public void initialise() throws SQLException {
        try (Connection c = dataSource.getConnection(); var s = c.createStatement()) {
            s.execute("CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
            s.execute("CREATE TABLE IF NOT EXISTS " + TABLE
                + " (record_id VARCHAR(255) PRIMARY KEY, content VARCHAR(100000) NOT NULL)");
        }
    }

    public void save(TextualBaseRecord record) throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            try (var u = c.prepareStatement("UPDATE " + TABLE + " SET content = ? WHERE record_id = ?")) {
                u.setString(1, record.content());
                u.setString(2, record.id());
                if (u.executeUpdate() > 0) return;
            }
            try (var i = c.prepareStatement("INSERT INTO " + TABLE + " (record_id, content) VALUES (?, ?)")) {
                i.setString(1, record.id());
                i.setString(2, record.content());
                i.executeUpdate();
            }
        }
    }

    public Optional<TextualBaseRecord> find(String id) throws SQLException {
        try (Connection c = dataSource.getConnection();
             var q = c.prepareStatement("SELECT content FROM " + TABLE + " WHERE record_id = ?")) {
            q.setString(1, id);
            try (var r = q.executeQuery()) {
                return r.next() ? Optional.of(new TextualBaseRecord(id, r.getString(1))) : Optional.empty();
            }
        }
    }
}
