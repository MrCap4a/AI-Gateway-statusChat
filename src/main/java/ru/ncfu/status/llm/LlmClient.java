package ru.ncfu.status.llm;

public interface LlmClient {
    String providerName();

    /** Возвращает текст модели по подготовленному запросу. */
    String generate(String prompt) throws LlmException, InterruptedException;
}