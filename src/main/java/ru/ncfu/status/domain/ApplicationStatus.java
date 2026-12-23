package ru.ncfu.status.domain;

/** Допустимые статусы и резервная фраза для каждого из них. */
public enum ApplicationStatus {
    RECEIVED("Заявление получено."),
    IN_REVIEW("Заявление находится на рассмотрении."),
    NEEDS_DOCUMENTS("Для продолжения нужны дополнительные документы."),
    APPROVED("Заявление одобрено."),
    REJECTED("Заявление отклонено.");

    private final String fallbackText;

    ApplicationStatus(String fallbackText) {
        this.fallbackText = fallbackText;
    }

    public String fallbackText() {
        return fallbackText;
    }
}
