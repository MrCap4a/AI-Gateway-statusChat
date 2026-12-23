package ru.ncfu.status.llm;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ru.ncfu.status.config.LlmProperties;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiGatewayTest {
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final LlmMetrics metrics = new LlmMetrics();
    private final AtomicInteger calls = new AtomicInteger();

    @AfterEach
    void cleanUp() {
        executor.shutdownNow();
    }

    @Test
    void retriesTemporaryErrorAndReturnsGeneratedText() {
        AiGateway gateway = gateway(Duration.ofSeconds(1), 1, attempt -> {
            if (attempt == 1) {
                throw new LlmException(true);
            }
            return "Сформированное пояснение.";
        });

        assertEquals(new GenerationResult("Сформированное пояснение.", false),
                gateway.generate("prompt", "Резерв"));
        assertEquals(2, calls.get());
        assertEquals(1L, metrics.count("success"));
    }

    @Test
    void fallsBackWhenOutputIsInvalid() {
        AiGateway gateway = gateway(Duration.ofSeconds(1), 1,
                attempt -> "   ");

        assertEquals(new GenerationResult("Резерв", true),
                gateway.generate("prompt", "Резерв"));
        assertEquals(1, calls.get());
        assertEquals(1L, metrics.count("invalid_output"));
        assertEquals(1L, metrics.count("fallback"));
    }

    @Test
    void fallsBackAfterTimeout() {
        AiGateway gateway = gateway(Duration.ofMillis(50), 0, attempt -> {
            Thread.sleep(2_000);
            return "Сформированное пояснение.";
        });

        assertEquals(new GenerationResult("Резерв", true),
                gateway.generate("prompt", "Резерв"));
        assertEquals(1L, metrics.count("timeout"));
    }

    @Test
    void doesNotRetryPermanentError() {
        AiGateway gateway = gateway(Duration.ofSeconds(1), 1, attempt -> {
            throw new LlmException(false);
        });

        assertEquals(new GenerationResult("Резерв", true),
                gateway.generate("prompt", "Резерв"));
        assertEquals(1, calls.get());
    }

    @Test
    void fallsBackWhenTextIsTooLong() {
        AiGateway gateway = gateway(Duration.ofSeconds(1), 0,
                attempt -> "x".repeat(501));
        assertEquals(new GenerationResult("Резерв", true),
                gateway.generate("prompt", "Резерв"));
        assertEquals(1L, metrics.count("invalid_output"));
    }

    @Test
    void returnsGeneratedTextWithoutReplacingItsContent() {
        AiGateway gateway = gateway(Duration.ofSeconds(1), 0,
                attempt -> "  Новое пояснение статуса.  ");
        assertEquals(new GenerationResult("Новое пояснение статуса.", false),
                gateway.generate("prompt", "Резерв"));
    }

    private AiGateway gateway(Duration timeout, int retries, ModelReply reply) {
        LlmClient client = new LlmClient() {
            public String providerName() {
                return "test";
            }

            public String generate(String prompt) throws LlmException, InterruptedException {
                return reply.generate(calls.incrementAndGet());
            }
        };
        var settings = new LlmProperties("test", timeout, retries, "", "");
        return new AiGateway(List.of(client), settings, executor, metrics);
    }

    private interface ModelReply {
        String generate(int attempt) throws LlmException, InterruptedException;
    }
}
