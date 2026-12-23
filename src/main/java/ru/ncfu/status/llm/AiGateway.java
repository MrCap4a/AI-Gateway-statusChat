package ru.ncfu.status.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.ncfu.status.config.LlmProperties;

import java.util.List;
import java.util.concurrent.*;

@Component
public class AiGateway {
    private static final Logger LOG = LoggerFactory.getLogger(AiGateway.class);
    private final LlmClient client;
    private final LlmProperties settings;
    private final ExecutorService executor;
    private final LlmMetrics metrics;

    public AiGateway(List<LlmClient> clients, LlmProperties settings,
                     ExecutorService executor, LlmMetrics metrics) {
        this.client = clients.stream()
                .filter(item -> item.providerName().equals(settings.activeProvider()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Неизвестный LLM-провайдер"));
        this.settings = settings;
        this.executor = executor;
        this.metrics = metrics;
    }

    public GenerationResult generate(String prompt, String fallbackText) {
        for (int attempt = 0; attempt <= settings.retries(); attempt++) {
            Future<String> task;
            try {
                task = executor.submit(() -> client.generate(prompt));
            } catch (RejectedExecutionException e) {
                record("busy");
                break;
            }

            try {
                String result = task.get(settings.timeout().toMillis(), TimeUnit.MILLISECONDS);
                String text = result == null ? "" : result.strip();
                if (!text.isEmpty() && text.length() <= 500) {
                    record("success");
                    return new GenerationResult(text, false);
                }
                record("invalid_output");
                break;
            } catch (TimeoutException e) {
                task.cancel(true);
                record("timeout");
            } catch (ExecutionException e) {
                record("provider_error");
                if (!(e.getCause() instanceof LlmException error) || !error.retryable()) {
                    break;
                }
            } catch (InterruptedException e) {
                task.cancel(true);
                Thread.currentThread().interrupt();
                record("interrupted");
                break;
            }
        }

        record("fallback");
        return new GenerationResult(fallbackText, true);
    }

    private void record(String outcome) {
        long total = metrics.increment(outcome);
        LOG.info("LLM provider={} outcome={} total={}", client.providerName(), outcome, total);
    }
}
