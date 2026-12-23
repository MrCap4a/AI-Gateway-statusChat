package ru.ncfu.status.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import ru.ncfu.status.dto.ExplainRequest;
import ru.ncfu.status.dto.ExplainResponse;
import ru.ncfu.status.service.StatusExplanationService;

@RestController
@RequestMapping("/api/status")
public class StatusExplanationController {
    private final StatusExplanationService service;

    public StatusExplanationController(StatusExplanationService service) {
        this.service = service;
    }

    @PostMapping("/explain")
    public ExplainResponse explain(@Valid @RequestBody ExplainRequest request) {
        return service.explain(request.status());
    }
}