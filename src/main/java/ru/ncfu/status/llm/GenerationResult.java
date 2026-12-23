package ru.ncfu.status.llm;

public record GenerationResult(String text, boolean fallback) { }