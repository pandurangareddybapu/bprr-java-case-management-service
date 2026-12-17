package com.bprr.casemanagement.controller;

import com.bprr.casemanagement.dto.AddPartyRequest;
import com.bprr.casemanagement.dto.PartyResponse;
import com.bprr.casemanagement.service.CasePartyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/cases/{caseId}/parties")
@Tag(name = "Parties", description = "People and organisations involved in a case")
public class CasePartyController {

    private final CasePartyService service;

    public CasePartyController(CasePartyService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a party to a case")
    public PartyResponse add(@PathVariable Long caseId, @Valid @RequestBody AddPartyRequest request) {
        return service.add(caseId, request);
    }

    @GetMapping
    @Operation(summary = "List the parties of a case")
    public List<PartyResponse> list(@PathVariable Long caseId) {
        return service.list(caseId);
    }

    @DeleteMapping("/{partyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a party from a case")
    public void remove(@PathVariable Long caseId, @PathVariable Long partyId) {
        service.remove(caseId, partyId);
    }
}
