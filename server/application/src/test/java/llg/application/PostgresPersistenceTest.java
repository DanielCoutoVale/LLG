package llg.application;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import llg.experiential.base.ExperientialBaseRecord;
import llg.experiential.base.ExperientialBaseStore;
import llg.interpersonal.base.InterpersonalBaseRecord;
import llg.interpersonal.base.InterpersonalBaseStore;
import llg.logical.base.LogicalBaseRecord;
import llg.logical.base.LogicalBaseStore;
import llg.textual.base.TextualBaseRecord;
import llg.textual.base.TextualBaseStore;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;

@Tag("postgres")
class PostgresPersistenceTest {
    @Test void storesSurviveApplicationRestartAndRemainIsolated() throws Exception {
        String url = required("LLG_DATABASE_URL");
        String user = required("LLG_DATABASE_USER");
        String password = required("LLG_DATABASE_PASSWORD");
        assertTrue(url.startsWith("jdbc:postgresql:"), "A PostgreSQL JDBC URL is required");
        var dataSource = new PGSimpleDataSource();
        dataSource.setURL(url);
        dataSource.setUser(user);
        dataSource.setPassword(password);
        var interpersonal = new InterpersonalBaseStore(dataSource);
        var textual = new TextualBaseStore(dataSource);
        var experiential = new ExperientialBaseStore(dataSource);
        var logical = new LogicalBaseStore(dataSource);
        String id = UUID.randomUUID().toString();
        String[] schemas = {"interpersonal_base", "textual_base", "experiential_base", "logical_base"};
        boolean started = false;

        try {
            Process first = startApplication();
            started = true;
            try {
                interpersonal.save(new InterpersonalBaseRecord(id, "interpersonal"));
                textual.save(new TextualBaseRecord(id, "textual"));
                experiential.save(new ExperientialBaseRecord(id, "experiential"));
                assertTrue(logical.find(id).isEmpty());
                logical.save(new LogicalBaseRecord(id, "logical"));
                textual.save(new TextualBaseRecord(id, "textual updated"));
                assertEquals("interpersonal", interpersonal.find(id).orElseThrow().content());
                assertEquals("textual updated", textual.find(id).orElseThrow().content());
                assertEquals("experiential", experiential.find(id).orElseThrow().content());
                assertEquals("logical", logical.find(id).orElseThrow().content());
                var tables = new ArrayList<String>();
                try (var connection = DriverManager.getConnection(url, user, password);
                     var statement = connection.createStatement();
                     var rows = statement.executeQuery("SELECT table_schema FROM information_schema.tables "
                             + "WHERE table_name = 'records' AND table_schema IN "
                             + "('interpersonal_base', 'textual_base', 'experiential_base', 'logical_base') "
                             + "ORDER BY table_schema")) {
                    while (rows.next()) tables.add(rows.getString(1));
                }
                assertEquals(List.of("experiential_base", "interpersonal_base", "logical_base", "textual_base"), tables);
            } finally {
                stop(first);
            }

            Process second = startApplication();
            try {
                assertEquals("interpersonal", interpersonal.find(id).orElseThrow().content());
                assertEquals("textual updated", textual.find(id).orElseThrow().content());
                assertEquals("experiential", experiential.find(id).orElseThrow().content());
                assertEquals("logical", logical.find(id).orElseThrow().content());
            } finally {
                stop(second);
            }
        } finally {
            if (started) try (var connection = DriverManager.getConnection(url, user, password)) {
                for (String schema : schemas) {
                    try (var exists = connection.prepareStatement("SELECT to_regclass(?)")) {
                        exists.setString(1, schema + ".records");
                        try (var result = exists.executeQuery()) {
                            result.next();
                            if (result.getString(1) == null) continue;
                        }
                    }
                    try (var statement = connection.prepareStatement("DELETE FROM " + schema + ".records WHERE record_id = ?")) {
                        statement.setString(1, id);
                        statement.executeUpdate();
                    }
                }
            }
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        assertNotNull(value, name + " must be set for postgresTest");
        assertFalse(value.isBlank(), name + " must not be blank");
        return value;
    }

    private static Process startApplication() throws Exception {
        try (var socket = new java.net.ServerSocket()) {
            socket.bind(new java.net.InetSocketAddress("127.0.0.1", 8080));
        }
        var log = Files.createTempFile("llg-postgres-test-", ".log");
        Process process = new ProcessBuilder(
                System.getProperty("java.home") + "/bin/java",
                "-cp", System.getProperty("llg.applicationClasspath"),
                "llg.application.Main").redirectErrorStream(true).redirectOutput(log.toFile()).start();
        var client = HttpClient.newHttpClient();
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:8080/message"))
                .timeout(Duration.ofSeconds(1)).POST(HttpRequest.BodyPublishers.ofString("test")).build();
        try {
            for (int attempt = 0; attempt < 100; attempt++) {
                if (!process.isAlive()) fail("Application exited during startup; see " + log);
                try {
                    if (client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200) return process;
                } catch (java.io.IOException ignored) {
                    // The server may not yet be listening.
                }
                Thread.sleep(100);
            }
            fail("Application did not start; see " + log);
            return process;
        } catch (Throwable failure) {
            stop(process);
            throw failure;
        }
    }

    private static void stop(Process process) throws InterruptedException {
        process.destroy();
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            assertTrue(process.waitFor(10, TimeUnit.SECONDS));
        }
    }
}
