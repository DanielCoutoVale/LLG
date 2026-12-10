package llg.application;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public final class ClientServer implements AutoCloseable {
    private static final int MAX_MESSAGE_BYTES = 4096;
    private static final byte[] ACKNOWLEDGEMENT =
            "{\"response\":\"test message received\"}".getBytes(StandardCharsets.UTF_8);

    private final HttpServer server;

    public ClientServer(int port) throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 0);
        server.createContext("/message", this::handleMessage);
    }

    public void start() {
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private void handleMessage(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestURI().getPath().equals("/message")) {
            respond(exchange, 404, "{\"error\":\"not found\"}");
            return;
        }
        if (!exchange.getRequestMethod().equals("POST")) {
            exchange.getResponseHeaders().set("Allow", "POST");
            respond(exchange, 405, "{\"error\":\"method not allowed\"}");
            return;
        }

        byte[] message;
        try (var requestBody = exchange.getRequestBody()) {
            message = requestBody.readNBytes(MAX_MESSAGE_BYTES + 1);
        }
        if (message.length == 0) {
            respond(exchange, 400, "{\"error\":\"message required\"}");
        } else if (message.length > MAX_MESSAGE_BYTES) {
            respond(exchange, 413, "{\"error\":\"message too large\"}");
        } else {
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(200, ACKNOWLEDGEMENT.length);
            try (var responseBody = exchange.getResponseBody()) {
                responseBody.write(ACKNOWLEDGEMENT);
            }
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, response.length);
        try (var responseBody = exchange.getResponseBody()) {
            responseBody.write(response);
        }
    }
}
