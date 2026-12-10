package llg.application;

import java.sql.SQLException;
import java.util.Map;
import llg.experiential.base.ExperientialBaseStore;
import llg.interpersonal.base.InterpersonalBaseStore;
import llg.logical.base.LogicalBaseStore;
import llg.textual.base.TextualBaseStore;
import org.postgresql.ds.PGSimpleDataSource;

public final class BaseStores {
    private final InterpersonalBaseStore interpersonal;
    private final TextualBaseStore textual;
    private final ExperientialBaseStore experiential;
    private final LogicalBaseStore logical;

    private BaseStores(PGSimpleDataSource dataSource) throws SQLException {
        interpersonal = new InterpersonalBaseStore(dataSource);
        textual = new TextualBaseStore(dataSource);
        experiential = new ExperientialBaseStore(dataSource);
        logical = new LogicalBaseStore(dataSource);
        interpersonal.initialise();
        textual.initialise();
        experiential.initialise();
        logical.initialise();
    }

    public static BaseStores open(Map<String, String> environment) throws SQLException {
        String url = required(environment, "LLG_DATABASE_URL");
        if (!url.startsWith("jdbc:postgresql:")) {
            throw new IllegalArgumentException("LLG_DATABASE_URL must be a PostgreSQL JDBC URL");
        }
        var dataSource = new PGSimpleDataSource();
        dataSource.setURL(url);
        dataSource.setUser(required(environment, "LLG_DATABASE_USER"));
        dataSource.setPassword(required(environment, "LLG_DATABASE_PASSWORD"));
        return new BaseStores(dataSource);
    }

    private static String required(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must be set");
        }
        return value;
    }

    public InterpersonalBaseStore interpersonal() {
        return interpersonal;
    }

    public TextualBaseStore textual() {
        return textual;
    }

    public ExperientialBaseStore experiential() {
        return experiential;
    }

    public LogicalBaseStore logical() {
        return logical;
    }
}
