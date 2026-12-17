package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.cases.api.CaseStatus;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static com.bprr.casemanagement.cases.api.CaseStatus.*;

/**
 * The case lifecycle as an explicit state machine.
 *
 * <pre>
 * NEW          -> ASSIGNED, ESCALATED, RESOLVED, CLOSED (e.g. duplicate or invalid)
 * ASSIGNED     -> IN_PROGRESS, PENDING, ESCALATED, RESOLVED
 * IN_PROGRESS  -> PENDING, ESCALATED, RESOLVED
 * PENDING      -> IN_PROGRESS, ESCALATED, RESOLVED
 * ESCALATED    -> ASSIGNED, IN_PROGRESS, RESOLVED
 * RESOLVED     -> CLOSED, REOPENED
 * CLOSED       -> REOPENED
 * REOPENED     -> ASSIGNED, IN_PROGRESS, ESCALATED, RESOLVED
 * </pre>
 * Business rules on top of this table (open tasks, open child cases, who may escalate…)
 * are applied by the application layer.
 */
public final class CaseStatusTransitions {

    private static final Map<CaseStatus, Set<CaseStatus>> TRANSITIONS = new EnumMap<>(CaseStatus.class);

    static {
        TRANSITIONS.put(NEW, EnumSet.of(ASSIGNED, ESCALATED, RESOLVED, CLOSED));
        TRANSITIONS.put(ASSIGNED, EnumSet.of(IN_PROGRESS, PENDING, ESCALATED, RESOLVED));
        TRANSITIONS.put(IN_PROGRESS, EnumSet.of(PENDING, ESCALATED, RESOLVED));
        TRANSITIONS.put(PENDING, EnumSet.of(IN_PROGRESS, ESCALATED, RESOLVED));
        TRANSITIONS.put(ESCALATED, EnumSet.of(ASSIGNED, IN_PROGRESS, RESOLVED));
        TRANSITIONS.put(RESOLVED, EnumSet.of(CLOSED, REOPENED));
        TRANSITIONS.put(CLOSED, EnumSet.of(REOPENED));
        TRANSITIONS.put(REOPENED, EnumSet.of(ASSIGNED, IN_PROGRESS, ESCALATED, RESOLVED));
    }

    private CaseStatusTransitions() {
    }

    public static Set<CaseStatus> allowedFrom(CaseStatus from) {
        return EnumSet.copyOf(TRANSITIONS.getOrDefault(from, EnumSet.noneOf(CaseStatus.class)));
    }

    public static boolean isAllowed(CaseStatus from, CaseStatus to) {
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    /** Throws if {@code from -> to} is not in the table. */
    public static void require(CaseStatus from, CaseStatus to) {
        if (!isAllowed(from, to)) {
            throw new InvalidStatusTransitionException(from, to, allowedFrom(from));
        }
    }
}
