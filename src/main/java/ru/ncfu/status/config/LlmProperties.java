package ru.ncfu.status.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.time.Duration;

@ConfigurationProperties("llm")
public record LlmProperties(String activeProvider, Duration timeout, int retries,
                            String openAiKey, String openAiModel) {
    public LlmProperties {
        if (timeout == null || timeout.toMillis() < 1 || retries < 0 || retries > 3) {
            throw new IllegalArgumentException("Проверьте llm.timeout и llm.retries (0–3)");
        }
    }
}