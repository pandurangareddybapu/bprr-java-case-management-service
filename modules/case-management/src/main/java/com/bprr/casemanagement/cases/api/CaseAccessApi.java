package com.bprr.casemanagement.cases.api;

import com.bprr.casemanagement.shared.CaseId;

import java.util.Optional;

/**
 * What other modules may ask about a case. Access checks live here, in the module that owns cases,
 * so every module applies the same rules.
 */
public interface CaseAccessApi {

    boolean exists(CaseId caseId);

    Optional<CaseSummary> find(CaseId caseId);

    /**
     * Whether the current user may see the case and what belongs to it (documents, history…): admins see
     * every case, supervisors their teams' and unassigned-to-team cases, workers the cases they are
     * assigned to, opened, have a task on or that belong to their teams, viewers their teams' cases.
     */
    boolean canView(CaseId caseId);

    /**
     * Whether the current user may change what belongs to the case (e.g. add or remove documents): they
     * can see it, are not only a viewer, and the case is not closed (closed cases are read-only).
     */
    boolean canModify(CaseId caseId);
}
