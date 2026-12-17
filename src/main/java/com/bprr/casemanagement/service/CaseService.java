package com.bprr.casemanagement.service;

import com.bprr.casemanagement.domain.CaseEventType;
import com.bprr.casemanagement.domain.CaseFile;
import com.bprr.casemanagement.domain.CaseHistory;
import com.bprr.casemanagement.domain.CaseNote;
import com.bprr.casemanagement.domain.CaseStatus;
import com.bprr.casemanagement.dto.AddNoteRequest;
import com.bprr.casemanagement.dto.AssignCaseRequest;
import com.bprr.casemanagement.dto.CaseResponse;
import com.bprr.casemanagement.dto.CaseSearchCriteria;
import com.bprr.casemanagement.dto.ChangeStatusRequest;
import com.bprr.casemanagement.dto.CreateCaseRequest;
import com.bprr.casemanagement.dto.HistoryResponse;
import com.bprr.casemanagement.dto.NoteResponse;
import com.bprr.casemanagement.dto.PageResponse;
import com.bprr.casemanagement.dto.UpdateCaseRequest;
import com.bprr.casemanagement.exception.BusinessRuleException;
import com.bprr.casemanagement.exception.ResourceNotFoundException;
import com.bprr.casemanagement.mapper.CaseMapper;
import com.bprr.casemanagement.repository.CaseHistoryRepository;
import com.bprr.casemanagement.repository.CaseNoteRepository;
import com.bprr.casemanagement.repository.CaseRepository;
import com.bprr.casemanagement.repository.CaseSpecifications;
import com.bprr.casemanagement.workflow.CaseWorkflow;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Business rules for cases: numbering, SLA due dates, workflow, assignment, notes and audit history. */
@Service
@Transactional
public class CaseService {

    private final CaseRepository cases;
    private final CaseNoteRepository notes;
    private final CaseHistoryRepository history;
    private final CaseMapper mapper;
    private final Clock clock;

    public CaseService(CaseRepository cases, CaseNoteRepository notes, CaseHistoryRepository history,
                       CaseMapper mapper, Clock clock) {
        this.cases = cases;
        this.notes = notes;
        this.history = history;
        this.mapper = mapper;
        this.clock = clock;
    }

    public CaseResponse create(CreateCaseRequest request) {
        Instant now = Instant.now(clock);
        var caseFile = new CaseFile(nextCaseNumber(now), request.title(), request.description(), request.type(),
                request.priority(), now.plus(request.priority().sla()));
        caseFile = cases.save(caseFile);
        record(caseFile, CaseEventType.CREATED, null, CaseStatus.NEW.name(), null);

        if (request.assignee() != null && !request.assignee().isBlank()) {
            assign(caseFile, request.assignee(), null);
        }
        return mapper.toResponse(caseFile);
    }

    @Transactional(readOnly = true)
    public CaseResponse get(Long id) {
        return mapper.toResponse(find(id));
    }

    @Transactional(readOnly = true)
    public CaseResponse getByNumber(String caseNumber) {
        return cases.findByCaseNumber(caseNumber)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Case", caseNumber));
    }

    @Transactional(readOnly = true)
    public PageResponse<CaseResponse> search(CaseSearchCriteria criteria, Pageable pageable) {
        var page = cases.findAll(CaseSpecifications.matching(criteria, Instant.now(clock)), pageable);
        return PageResponse.of(page, mapper::toResponse);
    }

    public CaseResponse update(Long id, UpdateCaseRequest request) {
        var caseFile = find(id);
        var changes = new ArrayList<String>();
        if (!Objects.equals(caseFile.getTitle(), request.title())) {
            changes.add("title");
        }
        if (!Objects.equals(caseFile.getDescription(), request.description())) {
            changes.add("description");
        }
        if (caseFile.getType() != request.type()) {
            changes.add("type: %s -> %s".formatted(caseFile.getType(), request.type()));
        }
        if (caseFile.getPriority() != request.priority()) {
            changes.add("priority: %s -> %s".formatted(caseFile.getPriority(), request.priority()));
            // A new priority means a new SLA, measured from when the case was opened.
            caseFile.setDueAt(caseFile.getCreatedAt().plus(request.priority().sla()));
        }
        if (changes.isEmpty()) {
            return mapper.toResponse(caseFile);
        }
        caseFile.setTitle(request.title());
        caseFile.setDescription(request.description());
        caseFile.setType(request.type());
        caseFile.setPriority(request.priority());
        record(caseFile, CaseEventType.UPDATED, null, null, String.join("; ", changes));
        return mapper.toResponse(caseFile);
    }

    public CaseResponse changeStatus(Long id, ChangeStatusRequest request) {
        var caseFile = find(id);
        CaseStatus from = caseFile.getStatus();
        CaseStatus to = request.status();
        CaseWorkflow.requireTransition(from, to);

        Instant now = Instant.now(clock);
        switch (to) {
            case RESOLVED -> caseFile.setResolvedAt(now);
            case CLOSED -> caseFile.setClosedAt(now);
            case REOPENED -> {
                caseFile.setResolvedAt(null);
                caseFile.setClosedAt(null);
            }
            default -> { }
        }
        caseFile.setStatus(to);
        record(caseFile, CaseEventType.STATUS_CHANGED, from.name(), to.name(), request.comment());
        return mapper.toResponse(caseFile);
    }

    public CaseResponse assign(Long id, AssignCaseRequest request) {
        var caseFile = find(id);
        assign(caseFile, request.assignee(), request.comment());
        return mapper.toResponse(caseFile);
    }

    public NoteResponse addNote(Long caseId, AddNoteRequest request) {
        var caseFile = find(caseId);
        var note = notes.save(new CaseNote(caseFile, request.text(), request.internal()));
        record(caseFile, CaseEventType.NOTE_ADDED, null, null, request.internal() ? "internal note" : "note");
        return mapper.toResponse(note);
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> notes(Long caseId) {
        find(caseId);
        return notes.findByCaseFileIdOrderByCreatedAtAsc(caseId).stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<HistoryResponse> history(Long caseId) {
        find(caseId);
        return history.findByCaseFileIdOrderByCreatedAtAscIdAsc(caseId).stream().map(mapper::toResponse).toList();
    }

    /**
     * Assigning a NEW (or REOPENED) case also moves it to ASSIGNED, so the queue of
     * unassigned work stays accurate.
     */
    private void assign(CaseFile caseFile, String assignee, String comment) {
        if (!caseFile.getStatus().isOpen()) {
            throw new BusinessRuleException("Case %s is %s; reopen it before assigning it."
                    .formatted(caseFile.getCaseNumber(), caseFile.getStatus()));
        }
        String previous = caseFile.getAssignee();
        if (Objects.equals(previous, assignee)) {
            return;
        }
        caseFile.setAssignee(assignee);
        record(caseFile, CaseEventType.ASSIGNED, previous, assignee, comment);

        CaseStatus status = caseFile.getStatus();
        if (status == CaseStatus.NEW || status == CaseStatus.REOPENED) {
            caseFile.setStatus(CaseStatus.ASSIGNED);
            record(caseFile, CaseEventType.STATUS_CHANGED, status.name(), CaseStatus.ASSIGNED.name(), "auto: case assigned");
        }
    }

    private CaseFile find(Long id) {
        return cases.findById(id).orElseThrow(() -> new ResourceNotFoundException("Case", id));
    }

    private void record(CaseFile caseFile, CaseEventType type, String oldValue, String newValue, String comment) {
        history.save(new CaseHistory(caseFile, type, oldValue, newValue, comment));
    }

    private String nextCaseNumber(Instant now) {
        int year = now.atZone(ZoneOffset.UTC).getYear();
        return "CASE-%d-%06d".formatted(year, cases.nextCaseNumber());
    }
}
