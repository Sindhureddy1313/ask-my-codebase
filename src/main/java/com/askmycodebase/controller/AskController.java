package com.askmycodebase.controller;

import com.askmycodebase.dto.AskRequest;
import com.askmycodebase.dto.AskResponse;
import com.askmycodebase.service.RagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AskController {
    private final RagService ragService;

    @PostMapping("/ask")
    public AskResponse ask(@Valid @RequestBody AskRequest askRequest) {
        return ragService.ask(askRequest.question());
    }

}