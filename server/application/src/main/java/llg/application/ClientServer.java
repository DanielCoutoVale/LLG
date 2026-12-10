package llg.application;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class ClientServer implements AutoCloseable {
    private static final int MAX_MESSAGE_BYTES = 4096;
    private static final byte[] ACKNOWLEDGEMENT =
            "{\"response\":\"test message received\"}".getBytes(StandardCharsets.UTF_8);

    private final HttpServer server;
    private final Set<String> allowedOrigins;

    public ClientServer(int port) throws IOException {
        this("127.0.0.1", port, Set.of());
    }

    public ClientServer(String address, int port, Set<String> allowedOrigins) throws IOException {
        if (address == null || address.isBlank()) {
            throw new IllegalArgumentException("Bind address must not be empty");
        }
        this.allowedOrigins = allowedOrigins.stream().map(ClientServer::validateOrigin)
                .collect(Collectors.toUnmodifiableSet());
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getByName(address), port), 0);
        server.createContext("/message", this::handleMessage);
    }

    public static ClientServer fromEnvironment(Map<String, String> environment) throws IOException {
        String address = environment.getOrDefault("LLG_BIND_ADDRESS", "127.0.0.1");
        int port = Integer.parseInt(environment.getOrDefault("LLG_BIND_PORT", "8080"));
        String origins = environment.getOrDefault("LLG_ALLOWED_ORIGINS", "");
        Set<String> allowed = origins.isBlank() ? Set.of() :
                Arrays.stream(origins.split(",", -1)).map(String::trim)
                        .map(ClientServer::validateOrigin).collect(Collectors.toUnmodifiableSet());
        return new ClientServer(address, port, allowed);
    }

    private static String validateOrigin(String origin) {
        URI uri = URI.create(origin);
        if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getRawPath() == null || !uri.getRawPath().isEmpty()
                || uri.getRawQuery() != null || uri.getRawFragment() != null
                || uri.getPort() > 65535 || uri.getRawAuthority().endsWith(":")) {
            throw new IllegalArgumentException("Invalid allowed origin: " + origin);
        }
        return origin;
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
        exchange.getResponseHeaders().set("Vary", "Origin, Access-Control-Request-Method, Access-Control-Request-Headers");
        String origin = exchange.getRequestHeaders().getFirst("Origin");
        boolean allowedOrigin = origin != null && allowedOrigins.contains(origin);
        if (allowedOrigin) {
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", origin);
        }
        if (exchange.getRequestMethod().equals("OPTIONS")) {
            String method = exchange.getRequestHeaders().getFirst("Access-Control-Request-Method");
            String headers = exchange.getRequestHeaders().getFirst("Access-Control-Request-Headers");
            if (!allowedOrigin || !"POST".equals(method)
                    || (headers != null && !headers.trim().equalsIgnoreCase("content-type"))) {
                respond(exchange, 403, "{\"error\":\"preflight not allowed\"}");
                return;
            }
            exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "POST");
            exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "content-type");
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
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
