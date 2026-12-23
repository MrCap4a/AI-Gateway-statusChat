package ru.ncfu.status.service;

import org.springframework.stereotype.Service;
import ru.ncfu.status.domain.ApplicationStatus;
import ru.ncfu.status.dto.ExplainResponse;
import ru.ncfu.status.llm.AiGateway;
import ru.ncfu.status.llm.GenerationResult;

@Service
public class StatusExplanationService {
    private final AiGateway gateway;

    public StatusExplanationService(AiGateway gateway) {
        this.gateway = gateway;
    }

    public ExplainResponse explain(ApplicationStatus status) {
        String prompt = """
                Статус: %s
                Объясни гражданину значение этого статуса простым русским языком.
                Напиши одно или два коротких предложения, не более 500 символов.
                Не выдумывай причины, сроки или дополнительные решения.
                Верни только текст пояснения.
                """.formatted(status.name());
        GenerationResult result = gateway.generate(prompt, status.fallbackText());
        return new ExplainResponse(status, result.text(), result.fallback());
    }
}
