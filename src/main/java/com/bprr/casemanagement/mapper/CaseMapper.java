package com.bprr.casemanagement.mapper;

import com.bprr.casemanagement.domain.CaseDocument;
import com.bprr.casemanagement.domain.CaseFile;
import com.bprr.casemanagement.domain.CaseHistory;
import com.bprr.casemanagement.domain.CaseNote;
import com.bprr.casemanagement.domain.CaseParty;
import com.bprr.casemanagement.domain.CaseTask;
import com.bprr.casemanagement.dto.CaseResponse;
import com.bprr.casemanagement.dto.DocumentResponse;
import com.bprr.casemanagement.dto.HistoryResponse;
import com.bprr.casemanagement.dto.NoteResponse;
import com.bprr.casemanagement.dto.PartyResponse;
import com.bprr.casemanagement.dto.TaskResponse;
import com.bprr.casemanagement.workflow.CaseWorkflow;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/** Maps entities to API responses so entities never leave the service layer. */
@Component
public class CaseMapper {

    private final Clock clock;

    public CaseMapper(Clock clock) {
        this.clock = clock;
    }

    public CaseResponse toResponse(CaseFile c) {
        boolean overdue = c.getStatus().isOpen() && c.getDueAt().isBefore(Instant.now(clock));
        return new CaseResponse(c.getId(), c.getCaseNumber(), c.getTitle(), c.getDescription(), c.getType(),
                c.getStatus(), CaseWorkflow.allowedTransitions(c.getStatus()), c.getPriority(), c.getAssignee(),
                c.getDueAt(), overdue, c.getResolvedAt(), c.getClosedAt(), c.getEscalatedAt(), c.getCreatedAt(), c.getCreatedBy(),
                c.getUpdatedAt(), c.getUpdatedBy(), c.getVersion());
    }

    public NoteResponse toResponse(CaseNote n) {
        return new NoteResponse(n.getId(), n.getText(), n.isInternal(), n.getCreatedAt(), n.getCreatedBy());
    }

    public HistoryResponse toResponse(CaseHistory h) {
        return new HistoryResponse(h.getId(), h.getEventType(), h.getOldValue(), h.getNewValue(), h.getComment(),
                h.getCreatedAt(), h.getCreatedBy());
    }

    public TaskResponse toResponse(CaseTask t) {
        boolean overdue = t.getStatus().isOpen() && t.getDueAt() != null && t.getDueAt().isBefore(Instant.now(clock));
        return new TaskResponse(t.getId(), t.getCaseFile().getId(), t.getCaseFile().getCaseNumber(), t.getTitle(),
                t.getDescription(), t.getStatus(), t.getAssignee(), t.getDueAt(), overdue, t.getCompletedAt(),
                t.getCreatedAt(), t.getCreatedBy());
    }

    public PartyResponse toResponse(CaseParty p) {
        return new PartyResponse(p.getId(), p.getName(), p.getRole(), p.getOrganisation(), p.getEmail(), p.getPhone(),
                p.getCreatedAt(), p.getCreatedBy());
    }

    public DocumentResponse toResponse(CaseDocument d) {
        return new DocumentResponse(d.getId(), d.getFileName(), d.getContentType(), d.getSizeBytes(), d.getSha256(),
                d.getCreatedAt(), d.getCreatedBy());
    }
}
