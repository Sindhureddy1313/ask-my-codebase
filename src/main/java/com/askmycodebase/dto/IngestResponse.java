package com.askmycodebase.dto;

public record IngestResponse(int filesIndexed, int chunksCreated, long elapsedMillis){}