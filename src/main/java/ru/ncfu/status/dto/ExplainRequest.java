package ru.ncfu.status.dto;

import jakarta.validation.constraints.NotNull;
import ru.ncfu.status.domain.ApplicationStatus;

public record ExplainRequest(@NotNull ApplicationStatus status) { }