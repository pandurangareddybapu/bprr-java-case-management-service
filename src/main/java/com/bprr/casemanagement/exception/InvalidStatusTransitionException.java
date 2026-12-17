package com.bprr.casemanagement.exception;

import com.bprr.casemanagement.domain.CaseStatus;

import java.util.Set;

public class InvalidStatusTransitionException extends RuntimeException {

    private final CaseStatus from;
    private final CaseStatus to;
    private final Set<CaseStatus> allowed;

    public InvalidStatusTransitionException(CaseStatus from, CaseStatus to, Set<CaseStatus> allowed) {
        super("A case cannot move from %s to %s. Allowed next statuses: %s".formatted(from, to, allowed));
        this.from = from;
        this.to = to;
        this.allowed = Set.copyOf(allowed);
    }

    public CaseStatus getFrom() {
        return from;
    }

    public CaseStatus getTo() {
        return to;
    }

    public Set<CaseStatus> getAllowed() {
        return allowed;
    }
}
