package com.bprr.casemanagement.escalation;

import com.bprr.casemanagement.cases.application.CaseWorkflowService;
import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.infrastructure.CaseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Finds open cases past their due date that have not been escalated yet, and escalates them once.
 * Moves to the SLA module in refactoring step 2.
 */
@Service
public class EscalationService {

    private static final Logger log = LoggerFactory.getLogger(EscalationService.class);

    private final CaseRepository cases;
    private final CaseWorkflowService workflow;
    private final Clock clock;

    public EscalationService(CaseRepository cases, CaseWorkflowService workflow, Clock clock) {
        this.cases = cases;
        this.workflow = workflow;
        this.clock = clock;
    }

    /** @return how many cases were escalated */
    @Transactional
    public int escalateOverdueCases() {
        Instant now = Instant.now(clock);
        List<CaseFile> overdue = cases.findOverdueNotEscalated(now);
        int escalated = 0;
        for (CaseFile caseFile : overdue) {
            if (workflow.escalate(caseFile.getId(), "SLA breached: due " + caseFile.getDueAt())) {
                escalated++;
            }
        }
        if (escalated > 0) {
            log.info("Escalated {} overdue case(s)", escalated);
        }
        return escalated;
    }
}
