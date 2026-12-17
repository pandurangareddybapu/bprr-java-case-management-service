package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.application.CaseViews.AssignmentView;
import com.bprr.casemanagement.cases.application.CaseViews.HistoryView;
import com.bprr.casemanagement.cases.application.CaseViews.StatusChangeView;
import com.bprr.casemanagement.cases.domain.AssignmentType;
import com.bprr.casemanagement.cases.domain.CaseAssignment;
import com.bprr.casemanagement.cases.domain.CaseEventType;
import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.domain.CaseHistory;
import com.bprr.casemanagement.cases.domain.CaseStatusHistory;
import com.bprr.casemanagement.cases.infrastructure.CaseAssignmentRepository;
import com.bprr.casemanagement.cases.infrastructure.CaseHistoryRepository;
import com.bprr.casemanagement.cases.infrastructure.CaseStatusHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * The case's audit trail. Every change goes into the timeline ({@code case_history});
 * status changes and assignments are also kept in their own history tables.
 * Entries are written in the same transaction as the change.
 */
@Service
@Transactional
public class CaseHistoryService {

    private final CaseHistoryRepository timeline;
    private final CaseStatusHistoryRepository statusHistory;
    private final CaseAssignmentRepository assignments;
    private final CaseQueries queries;

    public CaseHistoryService(CaseHistoryRepository timeline, CaseStatusHistoryRepository statusHistory,
                              CaseAssignmentRepository assignments, CaseQueries queries) {
        this.timeline = timeline;
        this.statusHistory = statusHistory;
        this.assignments = assignments;
        this.queries = queries;
    }

    public void record(CaseFile caseFile, CaseEventType type, String oldValue, String newValue, String comment) {
        timeline.save(new CaseHistory(caseFile, type, oldValue, newValue, comment));
    }

    public void recordStatusChange(CaseFile caseFile, CaseStatus from, CaseStatus to, String comment) {
        statusHistory.save(new CaseStatusHistory(caseFile.getId(), from, to, comment));
        record(caseFile, from == null ? CaseEventType.CREATED : CaseEventType.STATUS_CHANGED,
                from == null ? null : from.name(), to.name(), comment);
    }

    public void recordAssignment(CaseFile caseFile, String from, String to, Long teamId, AssignmentType type,
                                 String reason) {
        assignments.save(new CaseAssignment(caseFile.getId(), from, to, teamId, type, reason));
        String comment = type == AssignmentType.AUTOMATIC
                ? joinNonNull("automatic", reason)
                : reason;
        record(caseFile, from == null ? CaseEventType.ASSIGNED : CaseEventType.REASSIGNED, from, to, comment);
    }

    @Transactional(readOnly = true)
    public List<HistoryView> timeline(Long caseId) {
        queries.require(caseId);
        return timeline.findByCaseFileIdOrderByCreatedAtAscIdAsc(caseId).stream()
                .map(h -> new HistoryView(h.getId(), h.getEventType(), h.getOldValue(), h.getNewValue(),
                        h.getComment(), h.getCreatedAt(), h.getCreatedBy()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StatusChangeView> statusHistory(Long caseId) {
        return statusHistory.findByCaseIdOrderByCreatedAtAscIdAsc(caseId).stream()
                .map(s -> new StatusChangeView(s.getId(), s.getFromStatus(), s.getToStatus(), s.getComment(),
                        s.getCreatedAt(), s.getCreatedBy()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AssignmentView> assignments(Long caseId) {
        queries.require(caseId);
        return assignments.findByCaseIdOrderByCreatedAtAscIdAsc(caseId).stream()
                .map(a -> new AssignmentView(a.getId(), a.getFromAssignee(), a.getToAssignee(), a.getTeamId(),
                        a.getAssignmentType(), a.getReason(), a.getCreatedAt(), a.getCreatedBy()))
                .toList();
    }

    private static String joinNonNull(String a, String b) {
        return b == null || b.isBlank() || Objects.equals(a, b) ? a : a + ": " + b;
    }
}
