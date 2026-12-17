package com.bprr.casemanagement.document;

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
