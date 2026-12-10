package llg.application;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClientServerTest {
    @Test
    void acknowledgesMessageWithoutReturningSubmittedContent() throws Exception {
        try (var server = new ClientServer(0)) {
            server.start();
            var request = HttpRequest.newBuilder(URI.create(
                            "http://127.0.0.1:" + server.port() + "/message"))
                    .header("Content-Type", "text/plain")
                    .POST(HttpRequest.BodyPublishers.ofString("test message"))
                    .build();

            var response = HttpClient.newHttpClient().send(
                    request, HttpResponse.BodyHandlers.ofString());

            assertEquals(200, response.statusCode());
            assertEquals("{\"response\":\"test message received\"}", response.body());
        }
    }

    @Test
    void acceptsConnectionsOnConfiguredAddressAndPort() throws Exception {
        try (var server = ClientServer.fromEnvironment(Map.of(
                "LLG_BIND_ADDRESS", "0.0.0.0", "LLG_BIND_PORT", "0"))) {
            server.start();
            var request = HttpRequest.newBuilder(URI.create(
                            "http://127.0.0.1:" + server.port() + "/message"))
                    .POST(HttpRequest.BodyPublishers.ofString("remote client"))
                    .build();
            var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            assertEquals("{\"response\":\"test message received\"}", response.body());
        }
    }

    @Test
    void corsIsLimitedToExplicitOriginsAndPreflight() throws Exception {
        try (var server = new ClientServer("127.0.0.1", 0, Set.of("https://client.example"))) {
            server.start();
            var client = HttpClient.newHttpClient();
            var uri = URI.create("http://127.0.0.1:" + server.port() + "/message");
            var preflight = HttpRequest.newBuilder(uri)
                    .header("Origin", "https://client.example")
                    .header("Access-Control-Request-Method", "POST")
                    .header("Access-Control-Request-Headers", "content-type")
                    .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build();
            var allowed = client.send(preflight, HttpResponse.BodyHandlers.ofString());
            assertEquals(204, allowed.statusCode());
            assertEquals("https://client.example", allowed.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
            assertEquals("POST", allowed.headers().firstValue("Access-Control-Allow-Methods").orElseThrow());
            assertEquals("content-type", allowed.headers().firstValue("Access-Control-Allow-Headers").orElseThrow());
            var post = HttpRequest.newBuilder(uri).header("Origin", "https://client.example")
                    .POST(HttpRequest.BodyPublishers.ofString("test")).build();
            var response = client.send(post, HttpResponse.BodyHandlers.ofString());
            assertEquals("https://client.example", response.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
            assertEquals("{\"response\":\"test message received\"}", response.body());
            var denied = client.send(HttpRequest.newBuilder(uri).header("Origin", "https://evil.example")
                    .POST(HttpRequest.BodyPublishers.ofString("test")).build(), HttpResponse.BodyHandlers.ofString());
            assertFalse(denied.headers().firstValue("Access-Control-Allow-Origin").isPresent());
            var deniedPreflight = client.send(HttpRequest.newBuilder(uri).header("Origin", "https://evil.example")
                    .header("Access-Control-Request-Method", "POST")
                    .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(403, deniedPreflight.statusCode());
            var deniedHeaders = client.send(HttpRequest.newBuilder(uri).header("Origin", "https://client.example")
                    .header("Access-Control-Request-Method", "POST")
                    .header("Access-Control-Request-Headers", "authorization")
                    .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(403, deniedHeaders.statusCode());
        }
    }

    @Test
    void rejectsInvalidNetworkConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> ClientServer.fromEnvironment(Map.of("LLG_BIND_PORT", "-1")));
        assertThrows(IllegalArgumentException.class, () -> ClientServer.fromEnvironment(Map.of("LLG_BIND_PORT", "65536")));
        assertThrows(IllegalArgumentException.class, () -> ClientServer.fromEnvironment(Map.of("LLG_ALLOWED_ORIGINS", "*")));
        assertThrows(IllegalArgumentException.class, () -> ClientServer.fromEnvironment(Map.of("LLG_ALLOWED_ORIGINS", "https://example.com/path")));
    }
}
