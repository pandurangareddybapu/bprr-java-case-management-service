package com.bprr.casemanagement.dto;

import java.time.Instant;

public record NoteResponse(Long id, String text, boolean internal, Instant createdAt, String createdBy) {
}
