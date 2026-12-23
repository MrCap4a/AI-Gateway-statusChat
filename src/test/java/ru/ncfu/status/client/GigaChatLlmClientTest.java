package ru.ncfu.status.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import ru.ncfu.status.config.LlmProperties;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class GigaChatLlmClientTest {
    @Test
    void initializesTlsWithBundledRoot() {
        GigaChatLlmClient client = new GigaChatLlmClient(
                new LlmProperties("gigachat", Duration.ofSeconds(5), 0, "", ""),
                new ObjectMapper(), "test-key");
        assertEquals("gigachat", client.providerName());
    }

    @Test
    void exchangesKeyAndReusesTokenForTwoRequests() throws Exception {
        ObjectMapper json = new ObjectMapper();
        AtomicInteger oauthCalls = new AtomicInteger();
        AtomicInteger chatCalls = new AtomicInteger();
        AtomicReference<String> oauthAuth = new AtomicReference<>();
        AtomicReference<String> scope = new AtomicReference<>();
        AtomicReference<String> chatAuth = new AtomicReference<>();
        AtomicReference<String> chatBody = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/oauth", exchange -> {
            oauthCalls.incrementAndGet();
            oauthAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            scope.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, "{\"access_token\":\"temporary-test-token\",\"expires_at\":"
                    + (System.currentTimeMillis() + 1_800_000) + "}");
        });
        server.createContext("/v1/models", exchange -> {
            respond(exchange, "{\"data\":[{\"id\":\"GigaChat-2\"},{\"id\":\"GigaChat\"}]}");
        });
        server.createContext("/chat", exchange -> {
            chatCalls.incrementAndGet();
            chatAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            chatBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, "{\"choices\":[{\"message\":{\"content\":\"Текст модели\"}}]}");
        });
        server.start();
        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            GigaChatLlmClient client = new GigaChatLlmClient(
                    new LlmProperties("gigachat", Duration.ofSeconds(5), 0, "", ""),
                    json, "test-authorization-key", HttpClient.newHttpClient(),
                    URI.create(base + "/oauth"), URI.create(base + "/chat"));
            assertEquals("Текст модели", client.generate("IN_REVIEW"));
            assertEquals("Текст модели", client.generate("APPROVED"));
            assertEquals(1, oauthCalls.get());
            assertEquals(2, chatCalls.get());
            assertEquals("Basic test-authorization-key", oauthAuth.get());
            assertEquals("scope=GIGACHAT_API_PERS", scope.get());
            assertEquals("Bearer temporary-test-token", chatAuth.get());
            assertEquals("GigaChat-2", json.readTree(chatBody.get()).path("model").asText());
            assertEquals("APPROVED", json.readTree(chatBody.get()).path("messages")
                    .path(0).path("content").asText());
        } finally {
            server.stop(0);
        }
    }

    private static void respond(HttpExchange exchange, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        try (var stream = exchange.getResponseBody()) {
            stream.write(bytes);
        }
    }
}
