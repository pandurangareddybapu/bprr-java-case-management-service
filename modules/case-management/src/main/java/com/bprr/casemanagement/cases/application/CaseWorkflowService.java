package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.application.CaseViews.WorkflowView;
import com.bprr.casemanagement.cases.domain.CaseEventType;
import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.domain.CaseStatusTransitions;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/** Moves cases through their lifecycle and records every move. */
@Service
@Transactional
public class CaseWorkflowService {

    private final CaseQueries queries;
    private final CaseStatusTransitionService transitions;
    private final CaseWorkflowRuleService workflowRules;
    private final CaseHistoryService history;
    private final CaseEventPublisher events;
    private final CaseSlaSynchronizer slaSync;
    private final Clock clock;

    CaseWorkflowService(CaseQueries queries, CaseStatusTransitionService transitions,
                        CaseWorkflowRuleService workflowRules, CaseHistoryService history,
                        CaseEventPublisher events, CaseSlaSynchronizer slaSync, Clock clock) {
        this.queries = queries;
        this.transitions = transitions;
        this.workflowRules = workflowRules;
        this.history = history;
        this.events = events;
        this.slaSync = slaSync;
        this.clock = clock;
    }

    /** A status change requested by a user: checked against the workflow and business rules. */
    public CaseFile changeStatus(Long caseId, CaseStatus to, String comment) {
        var caseFile = queries.require(caseId);
        transitions.validate(caseFile, to, comment);
        apply(caseFile, to, comment);
        if (to == CaseStatus.ESCALATED) {
            history.record(caseFile, CaseEventType.ESCALATED, null, null, comment);
            events.escalated(caseFile, comment);
        }
        return caseFile;
    }

    /**
     * Escalates a case (e.g. because its SLA was breached). Idempotent: a case that is already
     * escalated, or can no longer be escalated (resolved/closed), is left as it is.
     *
     * @return whether the case was escalated now
     */
    public boolean escalate(Long caseId, String reason) {
        var caseFile = queries.require(caseId);
        if (caseFile.getStatus() == CaseStatus.ESCALATED
                || !CaseStatusTransitions.isAllowed(caseFile.getStatus(), CaseStatus.ESCALATED)) {
            return false;
        }
        changeStatus(caseId, CaseStatus.ESCALATED, reason);
        return true;
    }

    /** Status change that follows from another action (e.g. assignment); only the transition table applies. */
    void applyAutomatic(CaseFile caseFile, CaseStatus to, String comment) {
        CaseStatusTransitions.require(caseFile.getStatus(), to);
        apply(caseFile, to, comment);
    }

    @Transactional(readOnly = true)
    public WorkflowView workflow(Long caseId) {
        var caseFile = queries.require(caseId);
        return new WorkflowView(caseFile.getId(), caseFile.getStatus(),
                CaseStatusTransitions.allowedFrom(caseFile.getStatus()),
                CaseWorkflowRuleService.toView(workflowRules.rulesFor(caseFile.getType())),
                transitions.openTasks(caseId), transitions.openChildCases(caseId),
                history.statusHistory(caseId));
    }

    private void apply(CaseFile caseFile, CaseStatus to, String comment) {
        CaseStatus from = caseFile.getStatus();
        Instant now = Instant.now(clock);
        switch (to) {
            case RESOLVED -> caseFile.setResolvedAt(now);
            case CLOSED -> caseFile.setClosedAt(now);
            case ESCALATED -> caseFile.setEscalatedAt(now);
            case REOPENED -> {
                caseFile.setResolvedAt(null);
                caseFile.setClosedAt(null);
            }
            default -> { }
        }
        caseFile.setStatus(to);
        slaSync.statusChanged(caseFile, to);
        history.recordStatusChange(caseFile, from, to, comment);
        events.statusChanged(caseFile, from, to, comment);
    }
}
