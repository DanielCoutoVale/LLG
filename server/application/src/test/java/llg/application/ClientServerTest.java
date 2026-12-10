package llg.application;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
