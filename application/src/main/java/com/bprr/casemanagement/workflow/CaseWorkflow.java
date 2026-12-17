package com.bprr.casemanagement.workflow;

import com.bprr.casemanagement.domain.CaseStatus;
import com.bprr.casemanagement.exception.InvalidStatusTransitionException;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static com.bprr.casemanagement.domain.CaseStatus.*;

/**
 * The case lifecycle as an explicit state machine.
 *
 * <pre>
 * NEW          -> ASSIGNED, RESOLVED, CLOSED (e.g. duplicate or invalid)
 * ASSIGNED     -> IN_PROGRESS, RESOLVED
 * IN_PROGRESS  -> PENDING_INFO, RESOLVED
 * PENDING_INFO -> IN_PROGRESS, RESOLVED
 * RESOLVED     -> CLOSED, REOPENED
 * CLOSED       -> REOPENED
 * REOPENED     -> ASSIGNED, IN_PROGRESS, RESOLVED
 * </pre>
 */
public final class CaseWorkflow {

    private static final Map<CaseStatus, Set<CaseStatus>> TRANSITIONS = new EnumMap<>(CaseStatus.class);

    static {
        TRANSITIONS.put(NEW, EnumSet.of(ASSIGNED, RESOLVED, CLOSED));
        TRANSITIONS.put(ASSIGNED, EnumSet.of(IN_PROGRESS, RESOLVED));
        TRANSITIONS.put(IN_PROGRESS, EnumSet.of(PENDING_INFO, RESOLVED));
        TRANSITIONS.put(PENDING_INFO, EnumSet.of(IN_PROGRESS, RESOLVED));
        TRANSITIONS.put(RESOLVED, EnumSet.of(CLOSED, REOPENED));
        TRANSITIONS.put(CLOSED, EnumSet.of(REOPENED));
        TRANSITIONS.put(REOPENED, EnumSet.of(ASSIGNED, IN_PROGRESS, RESOLVED));
    }

    private CaseWorkflow() {
    }

    public static Set<CaseStatus> allowedTransitions(CaseStatus from) {
        return EnumSet.copyOf(TRANSITIONS.getOrDefault(from, EnumSet.noneOf(CaseStatus.class)));
    }

    public static boolean canTransition(CaseStatus from, CaseStatus to) {
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    /** Throws if {@code from -> to} is not an allowed transition. */
    public static void requireTransition(CaseStatus from, CaseStatus to) {
        if (!canTransition(from, to)) {
            throw new InvalidStatusTransitionException(from, to, allowedTransitions(from));
        }
    }
}
