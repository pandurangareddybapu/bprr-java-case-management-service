package com.bprr.casemanagement.escalation;

import com.bprr.casemanagement.domain.CaseEventType;
import com.bprr.casemanagement.domain.CaseFile;
import com.bprr.casemanagement.event.CaseDomainEvent;
import com.bprr.casemanagement.repository.CaseRepository;
import com.bprr.casemanagement.shared.CurrentUser;
import com.bprr.casemanagement.service.CaseLookup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** Finds open cases past their due date that have not been escalated yet, and escalates them once. */
@Service
public class EscalationService {

    private static final Logger log = LoggerFactory.getLogger(EscalationService.class);

    private final CaseRepository cases;
    private final CaseLookup lookup;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final CurrentUser currentUser;

    public EscalationService(CaseRepository cases, CaseLookup lookup, ApplicationEventPublisher events, Clock clock, CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.cases = cases;
        this.lookup = lookup;
        this.events = events;
        this.clock = clock;
    }

    /** @return how many cases were escalated */
    @Transactional
    public int escalateOverdueCases() {
        Instant now = Instant.now(clock);
        List<CaseFile> overdue = cases.findOverdueNotEscalated(now);
        for (CaseFile caseFile : overdue) {
            caseFile.setEscalatedAt(now);
            lookup.record(caseFile, CaseEventType.ESCALATED, null, null,
                    "SLA breached: due " + caseFile.getDueAt());
            events.publishEvent(new CaseDomainEvent.CaseEscalated(caseFile.getId(), caseFile.getCaseNumber(),
                    caseFile.getAssignee(), caseFile.getDueAt(), currentUser.username()));
        }
        if (!overdue.isEmpty()) {
            log.info("Escalated {} overdue case(s)", overdue.size());
        }
        return overdue.size();
    }
}
