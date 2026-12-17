package com.bprr.casemanagement.dto;

import com.bprr.casemanagement.domain.PartyRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AddPartyRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull PartyRole role,
        @Size(max = 200) String organisation,
        @Email @Size(max = 254) String email,
        @Size(max = 50) String phone) {
}
