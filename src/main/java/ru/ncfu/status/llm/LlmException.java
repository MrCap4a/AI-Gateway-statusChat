package ru.ncfu.status.llm;

public class LlmException extends Exception {
    private final boolean retryable;

    public LlmException(boolean retryable) {
        this.retryable = retryable;
    }

    public boolean retryable() {
        return retryable;
    }
}