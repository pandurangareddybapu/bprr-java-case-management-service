package com.bprr.casemanagement.dto;

import java.time.Instant;

public record DocumentResponse(
        Long id,
        String fileName,
        String contentType,
        long sizeBytes,
        String sha256,
        Instant createdAt,
        String createdBy) {
}
