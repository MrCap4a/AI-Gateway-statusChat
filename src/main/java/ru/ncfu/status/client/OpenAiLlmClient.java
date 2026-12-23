package ru.ncfu.status.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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

@Component
@ConditionalOnProperty(name = "llm.active-provider", havingValue = "openai")
public class OpenAiLlmClient implements LlmClient {
    private final LlmProperties settings;
    private final ObjectMapper json;
    private final HttpClient http;

    public OpenAiLlmClient(LlmProperties settings, ObjectMapper json) {
        this.settings = settings;
        this.json = json;
        this.http = settings.openAiKey().isBlank() ? null
                : HttpClient.newBuilder().connectTimeout(settings.timeout()).build();
    }

    @Override
    public String providerName() {
        return "openai";
    }

    @Override
    public String generate(String prompt) throws LlmException, InterruptedException {
        if (http == null) {
            throw new LlmException(false);
        }

        try {
            String body = json.writeValueAsString(Map.of(
                    "model", settings.openAiModel(),
                    "messages", List.of(Map.of("role", "user", "content", prompt)),
                    "max_completion_tokens", 180
            ));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                    .timeout(settings.timeout())
                    .header("Authorization", "Bearer " + settings.openAiKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = http.send(
                    request, HttpResponse.BodyHandlers.ofString());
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
