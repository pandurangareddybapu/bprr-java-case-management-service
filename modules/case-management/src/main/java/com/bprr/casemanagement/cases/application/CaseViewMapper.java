package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.application.CaseViews.CaseView;
import com.bprr.casemanagement.cases.application.CaseViews.CommentView;
import com.bprr.casemanagement.cases.application.CaseViews.PartyView;
import com.bprr.casemanagement.cases.application.CaseViews.TaskView;
import com.bprr.casemanagement.cases.domain.CaseComment;
import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.domain.CaseParty;
import com.bprr.casemanagement.cases.domain.CaseStatusTransitions;
import com.bprr.casemanagement.cases.domain.CaseTask;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/** Maps entities to views inside the transaction, so entities never leave the module. */
@Component
class CaseViewMapper {

    private final Clock clock;

    CaseViewMapper(Clock clock) {
        this.clock = clock;
    }

    CaseView toView(CaseFile c, Long parentCaseId) {
        boolean overdue = c.getStatus().isOpen() && c.getDueAt().isBefore(Instant.now(clock));
        return new CaseView(c.getId(), c.getCaseNumber(), c.getTitle(), c.getDescription(), c.getType(),
                c.getCategoryCode(), c.getStatus(), CaseStatusTransitions.allowedFrom(c.getStatus()), c.getPriority(),
                c.getSeverity(), c.getAssignee(), c.getTeamId(), parentCaseId, c.getDueAt(), overdue,
                c.getResolvedAt(), c.getClosedAt(), c.getEscalatedAt(), c.getCreatedAt(), c.getCreatedBy(),
                c.getUpdatedAt(), c.getUpdatedBy(), c.getVersion());
    }

    TaskView toView(CaseTask t) {
        boolean overdue = t.getStatus().isOpen() && t.getDueAt() != null && t.getDueAt().isBefore(Instant.now(clock));
        return new TaskView(t.getId(), t.getCaseFile().getId(), t.getCaseFile().getCaseNumber(), t.getTitle(),
                t.getDescription(), t.getStatus(), t.getAssignee(), t.getDueAt(), overdue, t.getCompletedAt(),
                t.getCreatedAt(), t.getCreatedBy());
    }

    PartyView toView(CaseParty p) {
        return new PartyView(p.getId(), p.getName(), p.getRole(), p.getOrganisation(), p.getEmail(), p.getPhone(),
                p.getCreatedAt(), p.getCreatedBy());
    }

    CommentView toView(CaseComment n) {
        return new CommentView(n.getId(), n.getText(), n.isInternal(), n.getCreatedAt(), n.getCreatedBy());
    }
}
