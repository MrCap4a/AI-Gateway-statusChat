package ru.ncfu.status.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Configuration
public class LlmConfig {
    @Bean(destroyMethod = "shutdownNow")
    ExecutorService llmExecutor() {
        // Четыре обращения выполняются параллельно, ещё четыре могут ждать.
        return new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(4));
    }
}
