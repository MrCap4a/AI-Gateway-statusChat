package ru.ncfu.status.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ru.ncfu.status.config.LlmProperties;
import ru.ncfu.status.domain.ApplicationStatus;
import ru.ncfu.status.dto.ExplainResponse;
import ru.ncfu.status.llm.AiGateway;
import ru.ncfu.status.llm.LlmClient;
import ru.ncfu.status.llm.LlmMetrics;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatusExplanationServiceTest {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String prompt;

    @AfterEach
    void shutDownExecutor() {
        executor.shutdownNow();
    }

    @Test
    void keepsStatusAndReturnsGeneratedExplanation() {
        ApplicationStatus status = ApplicationStatus.IN_REVIEW;
        ExplainResponse response = serviceWithModelReply("Ваш запрос рассматривается.").explain(status);

        assertEquals(new ExplainResponse(status, "Ваш запрос рассматривается.", false), response);
        assertTrue(prompt.contains("IN_REVIEW"));
        assertTrue(prompt.contains("Объясни гражданину"));
    }

    @Test
    void passesFallbackFlagToResponse() {
        ApplicationStatus status = ApplicationStatus.NEEDS_DOCUMENTS;
        ExplainResponse response = serviceWithModelReply(" ").explain(status);

        assertEquals(new ExplainResponse(status, status.fallbackText(), true), response);
    }

    private StatusExplanationService serviceWithModelReply(String reply) {
        LlmClient model = new LlmClient() {
            public String providerName() {
                return "test";
            }

            public String generate(String request) {
                prompt = request;
                return reply;
            }
        };
        var settings = new LlmProperties("test", Duration.ofSeconds(1), 0, "", "");
        var gateway = new AiGateway(List.of(model), settings, executor, new LlmMetrics());
        return new StatusExplanationService(gateway);
    }
}
