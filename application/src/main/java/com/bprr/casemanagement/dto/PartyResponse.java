package com.bprr.casemanagement.dto;

import com.bprr.casemanagement.domain.PartyRole;

import java.time.Instant;

public record PartyResponse(
        Long id,
        String name,
        PartyRole role,
        String organisation,
        String email,
        String phone,
        Instant createdAt,
        String createdBy) {
}
