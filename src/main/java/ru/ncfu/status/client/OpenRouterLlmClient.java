package ru.ncfu.status.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import ru.ncfu.status.config.LlmProperties;
import ru.ncfu.status.llm.LlmClient;
import ru.ncfu.status.llm.LlmException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

/** Адаптер бесплатных моделей OpenRouter. Платные модели не используются. */
@Component
@ConditionalOnProperty(name = "llm.active-provider", havingValue = "openrouter")
public class OpenRouterLlmClient implements LlmClient {
    private final LlmProperties settings;
    private final ObjectMapper json;
    private final String key;
    private final HttpClient http;

    public OpenRouterLlmClient(LlmProperties settings, ObjectMapper json,
                               @Value("${openrouter.api-key:}") String key) {
        this.settings = settings;
        this.json = json;
        this.key = key;
        this.http = key.isBlank() ? null
                : HttpClient.newBuilder().connectTimeout(settings.timeout()).build();
    }

    @Override
    public String providerName() {
        return "openrouter";
    }

    @Override
    public String generate(String prompt) throws LlmException, InterruptedException {
        if (http == null) {
            throw new LlmException(false);
        }

        try {
            String body = json.writeValueAsString(Map.of(
                    "model", "openrouter/free",
                    "messages", List.of(Map.of("role", "user", "content", prompt)),
                    "max_tokens", 512,
                    "provider", Map.of("max_price", Map.of(
                            "prompt", 0, "completion", 0, "request", 0))
            ));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://openrouter.ai/api/v1/chat/completions"))
                    .timeout(settings.timeout())
                    .header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            int code = response.statusCode();
            if (code != 200) {
                throw new LlmException(code == 408 || code == 429 || code >= 500);
            }
            return json.readTree(response.body())
                    .path("choices").path(0).path("message").path("content").asText("");
        } catch (JsonProcessingException e) {
            throw new LlmException(false);
        } catch (IOException e) {
            throw new LlmException(true);
        }
    }
}
