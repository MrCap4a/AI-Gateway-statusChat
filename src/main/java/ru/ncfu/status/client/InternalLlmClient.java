package ru.ncfu.status.client;

import org.springframework.stereotype.Component;
import ru.ncfu.status.llm.LlmClient;
import ru.ncfu.status.llm.LlmException;

@Component
public class InternalLlmClient implements LlmClient {
    @Override
    public String providerName() {
        return "internal";
    }

    @Override
    public String generate(String prompt) throws LlmException {
        // Локальная детерминированная имитация ответа текстовой модели.
        String statusLine = prompt.lines().findFirst().orElse("");
        return switch (statusLine) {
            case "Статус: RECEIVED" -> "Ваше заявление поступило и зарегистрировано как полученное.";
            case "Статус: IN_REVIEW" -> "Ваше заявление сейчас рассматривают. Решение пока не принято.";
            case "Статус: NEEDS_DOCUMENTS" -> "Для продолжения рассмотрения необходимо предоставить дополнительные документы.";
            case "Статус: APPROVED" -> "По вашему заявлению принято положительное решение.";
            case "Статус: REJECTED" -> "По вашему заявлению принято отрицательное решение.";
            default -> throw new LlmException(false);
        };
    }
}
