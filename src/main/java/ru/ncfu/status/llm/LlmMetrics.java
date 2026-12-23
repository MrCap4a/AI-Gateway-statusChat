package ru.ncfu.status.llm;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Счётчики исходов для активного провайдера за время работы приложения. */
@Component
public class LlmMetrics {
    private final ConcurrentHashMap<String, AtomicLong> counters = new ConcurrentHashMap<>();

    public long increment(String outcome) {
        return counters.computeIfAbsent(outcome, key -> new AtomicLong()).incrementAndGet();
    }

    public long count(String outcome) {
        AtomicLong counter = counters.get(outcome);
        return counter == null ? 0 : counter.get();
    }
}
