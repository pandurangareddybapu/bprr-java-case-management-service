package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.application.CaseCommands.AddParty;
import com.bprr.casemanagement.cases.application.CaseViews.PartyView;
import com.bprr.casemanagement.cases.domain.CaseEventType;
import com.bprr.casemanagement.cases.domain.CaseParty;
import com.bprr.casemanagement.cases.infrastructure.CasePartyRepository;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** People and organisations involved in a case. */
@Service
@Transactional
public class CasePartyService {

    private final CasePartyRepository parties;
    private final CaseQueries queries;
    private final CaseHistoryService history;
    private final CaseViewMapper mapper;

    CasePartyService(CasePartyRepository parties, CaseQueries queries, CaseHistoryService history,
                     CaseViewMapper mapper) {
        this.parties = parties;
        this.queries = queries;
        this.history = history;
        this.mapper = mapper;
    }

    public PartyView add(Long caseId, AddParty command) {
        var caseFile = queries.require(caseId);
        var party = parties.save(new CaseParty(caseFile, command.name(), command.role(), command.organisation(),
                command.email(), command.phone()));
        history.record(caseFile, CaseEventType.PARTY_ADDED, null, "%s (%s)".formatted(party.getName(), party.getRole()), null);
        return mapper.toView(party);
    }

    @Transactional(readOnly = true)
    public List<PartyView> list(Long caseId) {
        queries.require(caseId);
        return parties.findByCaseFileIdOrderByIdAsc(caseId).stream().map(mapper::toView).toList();
    }

    public void remove(Long caseId, Long partyId) {
        queries.require(caseId);
        var party = parties.findByIdAndCaseFileId(partyId, caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Party", partyId));
        history.record(party.getCaseFile(), CaseEventType.PARTY_REMOVED,
                "%s (%s)".formatted(party.getName(), party.getRole()), null, null);
        parties.delete(party);
    }
}
