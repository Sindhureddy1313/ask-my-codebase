package com.askmycodebase.dto;

import jakarta.validation.constraints.NotBlank;

public record IngestRequest(@NotBlank String path){}