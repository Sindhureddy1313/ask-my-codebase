package com.askmycodebase.controller;

import com.askmycodebase.dto.IngestRequest;
import com.askmycodebase.dto.IngestResponse;
import com.askmycodebase.service.IngestionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class IngestController {

    private final IngestionService ingestionService;

    @PostMapping("/ingest")
    public IngestResponse ingest(@Valid @RequestBody IngestRequest ingestRequest) {
        return ingestionService.ingestPath(ingestRequest.path());
    }
}