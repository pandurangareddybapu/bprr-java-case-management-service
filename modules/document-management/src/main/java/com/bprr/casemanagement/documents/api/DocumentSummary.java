package com.bprr.casemanagement.documents.api;

import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;

public record DocumentSummary(Long id, CaseId caseId, String fileName, DocumentStatus status, int currentVersion,
                              String contentType, long sizeBytes, Instant updatedAt) {
}
