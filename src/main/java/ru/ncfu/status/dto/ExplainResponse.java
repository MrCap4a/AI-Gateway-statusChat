package ru.ncfu.status.dto;

import ru.ncfu.status.domain.ApplicationStatus;

public record ExplainResponse(ApplicationStatus status, String explanation,
                              boolean fallback) { }