package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.shared.BusinessRuleException;

import java.util.Map;
import java.util.Set;

public class InvalidStatusTransitionException extends BusinessRuleException {

    public InvalidStatusTransitionException(CaseStatus from, CaseStatus to, Set<CaseStatus> allowed) {
        super("Invalid status transition",
                "A case cannot move from %s to %s. Allowed next statuses: %s".formatted(from, to, allowed),
                Map.of("currentStatus", from, "requestedStatus", to, "allowedStatuses", Set.copyOf(allowed)));
    }
}
