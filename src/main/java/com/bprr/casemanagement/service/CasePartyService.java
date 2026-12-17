package com.bprr.casemanagement.service;

import com.bprr.casemanagement.domain.CaseEventType;
import com.bprr.casemanagement.domain.CaseParty;
import com.bprr.casemanagement.dto.AddPartyRequest;
import com.bprr.casemanagement.dto.PartyResponse;
import com.bprr.casemanagement.exception.ResourceNotFoundException;
import com.bprr.casemanagement.mapper.CaseMapper;
import com.bprr.casemanagement.repository.CasePartyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** People and organisations involved in a case. */
@Service
@Transactional
public class CasePartyService {

    private final CasePartyRepository parties;
    private final CaseLookup lookup;
    private final CaseMapper mapper;

    public CasePartyService(CasePartyRepository parties, CaseLookup lookup, CaseMapper mapper) {
        this.parties = parties;
        this.lookup = lookup;
        this.mapper = mapper;
    }

    public PartyResponse add(Long caseId, AddPartyRequest request) {
        var caseFile = lookup.require(caseId);
        var party = parties.save(new CaseParty(caseFile, request.name(), request.role(), request.organisation(),
                request.email(), request.phone()));
        lookup.record(caseFile, CaseEventType.PARTY_ADDED, null, "%s (%s)".formatted(party.getName(), party.getRole()), null);
        return mapper.toResponse(party);
    }

    @Transactional(readOnly = true)
    public List<PartyResponse> list(Long caseId) {
        lookup.require(caseId);
        return parties.findByCaseFileIdOrderByIdAsc(caseId).stream().map(mapper::toResponse).toList();
    }

    public void remove(Long caseId, Long partyId) {
        var party = parties.findByIdAndCaseFileId(partyId, caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Party", partyId));
        lookup.record(party.getCaseFile(), CaseEventType.PARTY_REMOVED,
                "%s (%s)".formatted(party.getName(), party.getRole()), null, null);
        parties.delete(party);
    }
}
