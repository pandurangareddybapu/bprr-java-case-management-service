package com.bprr.casemanagement.documents.api.events;

import com.bprr.casemanagement.shared.CaseId;

import java.time.Instant;
import java.util.UUID;

public record DocumentDeletedEvent(UUID eventId, Instant occurredAt, CaseId caseId, String caseNumber, String actor,
                                   Long documentId, String fileName) implements DocumentEvent {
}
