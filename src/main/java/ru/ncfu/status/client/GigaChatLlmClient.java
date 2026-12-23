package ru.ncfu.status.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import ru.ncfu.status.config.LlmProperties;
import ru.ncfu.status.llm.LlmClient;
import ru.ncfu.status.llm.LlmException;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "llm.active-provider", havingValue = "gigachat")
public class GigaChatLlmClient implements LlmClient {
    private static final Logger LOG = LoggerFactory.getLogger(GigaChatLlmClient.class);
    private final LlmProperties settings;
    private final ObjectMapper json;
    private final String key;
    private final HttpClient http;
    private final URI oauthUri;
    private final URI chatUri;
    private String accessToken = "";
    private long expiresAt;
    private List<String> models = List.of();

    @Autowired
    public GigaChatLlmClient(LlmProperties settings, ObjectMapper json,
                             @Value("${gigachat.authorization-key:}") String key) {
        this(settings, json, key,
                key.isBlank() ? null : createHttpClient(settings),
                URI.create("https://ngw.devices.sberbank.ru:9443/api/v2/oauth"),
                URI.create("https://api.giga.chat/v1/chat/completions"));
    }

    // Package-private constructor allows testing the two HTTP requests with a local server.
    GigaChatLlmClient(LlmProperties settings, ObjectMapper json, String key,
                     HttpClient http, URI oauthUri, URI chatUri) {
        this.settings = settings;
        this.json = json;
        this.key = key.strip();
        this.http = http;
        this.oauthUri = oauthUri;
        this.chatUri = chatUri;
    }

    @Override
    public String providerName() {
        return "gigachat";
    }

    // Freemium permits one request stream. Reuse the token until 60 sec before expiry.
    @Override
    public synchronized String generate(String prompt) throws LlmException, InterruptedException {
        if (http == null || key.isBlank()) {
            throw new LlmException(false);
        }
        try {
            if (accessToken.isBlank() || System.currentTimeMillis() + 60_000 >= expiresAt) {
                refreshAccessToken();
            }
            if (models.isEmpty()) {
                models = availableFreeModels();
            }
            HttpResponse<String> response = null;
            for (String model : List.copyOf(models)) {
                response = requestChat(prompt, model);
                LOG.info("GigaChat model={} status={}", model, response.statusCode());
                if (response.statusCode() != 404) break;
                models.remove(model);
            }
            if (response == null) throw new LlmException(false);
            if (response.statusCode() == 401) {
                accessToken = "";
                expiresAt = 0;
            }
            checkStatus(response.statusCode(), "chat");
            JsonNode choice = json.readTree(response.body()).path("choices").path(0);
            if ("blacklist".equals(choice.path("finish_reason").asText())) {
                throw new LlmException(false);
            }
            return choice.path("message").path("content").asText("");
        } catch (JsonProcessingException e) {
            LOG.warn("GigaChat response format error: {}", e.getClass().getSimpleName());
            throw new LlmException(false);
        } catch (IOException e) {
            LOG.warn("GigaChat network/TLS error: {}", e.getClass().getSimpleName());
            throw new LlmException(true);
        }
    }

    private List<String> availableFreeModels() throws IOException, InterruptedException, LlmException {
        HttpRequest request = HttpRequest.newBuilder(chatUri.resolve("/v1/models"))
                .timeout(settings.timeout())
                .header("Authorization", "Bearer " + accessToken)
                .header("Accept", "application/json")
                .GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        checkStatus(response.statusCode(), "models");
        List<String> available = new ArrayList<>();
        for (JsonNode item : json.readTree(response.body()).path("data")) {
            String id = item.path("id").asText("");
            if (id.matches("[A-Za-z0-9._:-]{1,100}")) available.add(id);
        }
        LOG.info("GigaChat available model IDs: {}", available);
        List<String> free = new ArrayList<>();
        for (String name : List.of("GigaChat-2", "GigaChat", "GigaChat-2-Pro", "GigaChat-Pro",
                "GigaChat-2-Max", "GigaChat-Max", "GigaChat-3-Ultra")) {
            if (available.contains(name)) free.add(name);
        }
        return free;
    }

    private HttpResponse<String> requestChat(String prompt, String model) throws IOException, InterruptedException {
        String body = json.writeValueAsString(Map.of(
                "model", model,
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "max_tokens", 256,
                "stream", false
        ));
        HttpRequest request = HttpRequest.newBuilder(chatUri)
                .timeout(settings.timeout())
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private void refreshAccessToken() throws IOException, InterruptedException, LlmException {
        HttpRequest request = HttpRequest.newBuilder(oauthUri)
                .timeout(settings.timeout())
                .header("Authorization", "Basic " + key)
                .header("RqUID", UUID.randomUUID().toString())
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("scope=GIGACHAT_API_PERS"))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        checkStatus(response.statusCode(), "oauth");
        JsonNode token = json.readTree(response.body());
        accessToken = token.path("access_token").asText("");
        expiresAt = token.path("expires_at").asLong(0);
        if (accessToken.isBlank() || expiresAt <= System.currentTimeMillis()) {
            accessToken = "";
            LOG.warn("GigaChat OAuth response has an empty or expired token");
            throw new LlmException(false);
        }
    }

    private static void checkStatus(int code, String phase) throws LlmException {
        LOG.info("GigaChat HTTP phase={} status={}", phase, code);
        if (code != 200) {
            throw new LlmException(code == 408 || code == 429 || code >= 500);
        }
    }

    // Trust the official GigaChat CA only in this client, retaining normal TLS checks.
    private static HttpClient createHttpClient(LlmProperties settings) {
        try {
            TrustManagerFactory defaults = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            defaults.init((KeyStore) null);
            KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
            store.load(null, null);
            int i = 0;
            for (TrustManager manager : defaults.getTrustManagers()) {
                if (manager instanceof X509TrustManager x509) {
                    for (X509Certificate cert : x509.getAcceptedIssuers()) {
                        store.setCertificateEntry("default-" + i++, cert);
                    }
                }
            }
            try (InputStream stream = GigaChatLlmClient.class.getResourceAsStream(
                    "/certs/russian-trusted-root-ca.crt")) {
                if (stream == null) throw new IOException("GigaChat CA missing");
                store.setCertificateEntry("gigachat-root",
                        CertificateFactory.getInstance("X.509").generateCertificate(stream));
            }
            TrustManagerFactory trusted = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trusted.init(store);
            SSLContext tls = SSLContext.getInstance("TLS");
            tls.init(null, trusted.getTrustManagers(), null);
            return HttpClient.newBuilder().sslContext(tls).connectTimeout(settings.timeout()).build();
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось настроить TLS для GigaChat", e);
        }
    }
}
