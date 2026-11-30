package com.pipemend.pipeline.samples;

/** An element of GET /api/v1/ingestions/samples (docs/06 B.6). */
public record SampleResponse(String name, String sourceType, long sizeBytes) {}
