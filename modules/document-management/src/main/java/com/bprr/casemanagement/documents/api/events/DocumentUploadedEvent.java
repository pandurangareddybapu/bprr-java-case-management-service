package com.bprr.casemanagement.documents.api.events;

import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;
import java.util.UUID;

/** A new document, or a new version of one, was uploaded. */
public record DocumentUploadedEvent(UUID eventId, Instant occurredAt, CaseId caseId, String caseNumber, String actor,
                                    Long documentId, String fileName, int versionNumber) implements DocumentEvent {
}
