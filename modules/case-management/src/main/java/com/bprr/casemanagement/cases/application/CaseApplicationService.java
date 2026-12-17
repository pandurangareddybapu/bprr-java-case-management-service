package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.api.CaseSeverity;
import com.bprr.casemanagement.cases.api.CaseStatus;
import com.bprr.casemanagement.cases.application.CaseCommands.CreateCase;
import com.bprr.casemanagement.cases.application.CaseCommands.UpdateCase;
import com.bprr.casemanagement.cases.application.CaseViews.CaseView;
import com.bprr.casemanagement.cases.domain.CaseDomainService;
import com.bprr.casemanagement.cases.domain.CaseEventType;
import com.bprr.casemanagement.cases.domain.CaseFile;
import com.bprr.casemanagement.cases.domain.CaseRelationship;
import com.bprr.casemanagement.cases.infrastructure.CaseRelationshipRepository;
import com.bprr.casemanagement.cases.infrastructure.CaseRepository;
import com.bprr.casemanagement.cases.infrastructure.CaseSpecifications;
import com.bprr.casemanagement.shared.BusinessRuleException;
import com.bprr.casemanagement.shared.CaseId;
import com.bprr.casemanagement.shared.PageResponse;
import com.bprr.casemanagement.shared.ResourceNotFoundException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Creating, updating, finding and linking cases. */
@Service
@Transactional
public class CaseApplicationService {

    private final CaseRepository cases;
    private final CaseRelationshipRepository relationships;
    private final CaseQueries queries;
    private final CaseCategoryService categories;
    private final CaseAssignmentService assignments;
    private final CaseHistoryService history;
    private final CaseEventPublisher events;
    private final CaseViewMapper mapper;
    private final CaseDomainService domain;
    private final CaseModuleProperties properties;
    private final CaseSlaSynchronizer slaSync;
    private final CaseAccessPolicy access;
    private final Clock clock;

    CaseApplicationService(CaseRepository cases, CaseRelationshipRepository relationships, CaseQueries queries,
                           CaseCategoryService categories, CaseAssignmentService assignments,
                           CaseHistoryService history, CaseEventPublisher events, CaseViewMapper mapper,
                           CaseDomainService domain, CaseModuleProperties properties, CaseSlaSynchronizer slaSync,
                           CaseAccessPolicy access, Clock clock) {
        this.cases = cases;
        this.relationships = relationships;
        this.queries = queries;
        this.categories = categories;
        this.assignments = assignments;
        this.history = history;
        this.events = events;
        this.mapper = mapper;
        this.domain = domain;
        this.properties = properties;
        this.slaSync = slaSync;
        this.access = access;
        this.clock = clock;
    }

    public CaseView create(CreateCase command) {
        return view(createCase(command, null));
    }

    /** Creates a new case as a child of {@code parentId}. */
    public CaseView createChild(Long parentId, CreateCase command) {
        var parent = queries.require(parentId);
        if (!parent.getStatus().isOpen()) {
            throw new BusinessRuleException("Case %s is %s; child cases can only be added to open cases."
                    .formatted(parent.getCaseNumber(), parent.getStatus()));
        }
        // A brand-new case has no children of its own: only the parent's depth matters.
        domain.validateNewParent(parentId, -1, ancestorsOf(parentId), 1);
        return view(createCase(command, parent));
    }

    @Transactional(readOnly = true)
    public CaseView get(Long id) {
        return view(queries.require(id));
    }

    @Transactional(readOnly = true)
    public CaseView getByNumber(String caseNumber) {
        return cases.findByCaseNumber(caseNumber).filter(access::canSee).map(this::view)
                .orElseThrow(() -> new ResourceNotFoundException("Case", caseNumber));
    }

    @Transactional(readOnly = true)
    public PageResponse<CaseView> search(CaseSearchCriteria criteria, Pageable pageable) {
        var page = cases.findAll(CaseSpecifications.matching(criteria, Instant.now(clock))
                .and(CaseAccessPolicy.visibleTo(access.scope())), pageable);
        Map<Long, Long> parents = parentsOf(page.getContent().stream().map(CaseFile::getId).toList());
        var sla = mapper.slaOf(page.getContent());
        return PageResponse.of(page, c -> mapper.toView(c, parents.get(c.getId()), sla.get(CaseId.of(c.getId()))));
    }

    @Transactional(readOnly = true)
    public List<CaseView> children(Long parentId) {
        queries.require(parentId);
        var scope = access.scope();
        var children = cases.findAllById(relationships.findChildIds(parentId)).stream()
                .filter(c -> access.canSee(c, scope))
                .sorted((a, b) -> a.getId().compareTo(b.getId()))
                .toList();
        var sla = mapper.slaOf(children);
        return children.stream().map(c -> mapper.toView(c, parentId, sla.get(CaseId.of(c.getId())))).toList();
    }

    public CaseView update(Long id, UpdateCase command) {
        var caseFile = queries.require(id);
        var changes = new ArrayList<String>();
        if (!Objects.equals(caseFile.getTitle(), command.title())) {
            changes.add("title");
        }
        if (!Objects.equals(caseFile.getDescription(), command.description())) {
            changes.add("description");
        }
        if (caseFile.getType() != command.type()) {
            changes.add("type: %s -> %s".formatted(caseFile.getType(), command.type()));
        }
        if (command.severity() != null && caseFile.getSeverity() != command.severity()) {
            changes.add("severity: %s -> %s".formatted(caseFile.getSeverity(), command.severity()));
            caseFile.setSeverity(command.severity());
        }
        if (command.category() != null) {
            String category = categories.requireActiveCode(command.category());
            if (!Objects.equals(caseFile.getCategoryCode(), category)) {
                changes.add("category: %s -> %s".formatted(caseFile.getCategoryCode(), category));
                caseFile.setCategoryCode(category);
            }
        }
        if (caseFile.getPriority() != command.priority()) {
            changes.add("priority: %s -> %s".formatted(caseFile.getPriority(), command.priority()));
        }
        if (changes.isEmpty()) {
            return view(caseFile);
        }
        boolean reclassified = caseFile.getType() != command.type() || caseFile.getPriority() != command.priority()
                || changes.stream().anyMatch(c -> c.startsWith("severity") || c.startsWith("category"));
        caseFile.setTitle(command.title());
        caseFile.setDescription(command.description());
        caseFile.setType(command.type());
        caseFile.setPriority(command.priority());
        history.record(caseFile, CaseEventType.UPDATED, null, null, String.join("; ", changes));
        if (reclassified) {
            // The SLA policy may change: deadlines are recomputed from when the case was opened.
            slaSync.reclassify(caseFile);
        }
        return view(caseFile);
    }

    /** Moves an existing case under a (new) parent, preventing cycles and over-deep hierarchies. */
    public CaseView setParent(Long childId, Long parentId) {
        var child = queries.require(childId);
        var parent = queries.require(parentId);
        domain.validateNewParent(parentId, childId, ancestorsOf(parentId), subtreeHeight(childId));
        var existing = relationships.findByChildCaseId(childId);
        Long previousParent = existing.map(CaseRelationship::getParentCaseId).orElse(null);
        if (parentId.equals(previousParent)) {
            return view(child);
        }
        existing.ifPresentOrElse(r -> r.setParentCaseId(parentId),
                () -> relationships.save(new CaseRelationship(parentId, childId)));
        history.record(child, CaseEventType.PARENT_CHANGED, str(previousParent), parent.getCaseNumber(), null);
        history.record(parent, CaseEventType.CHILD_ADDED, null, child.getCaseNumber(), null);
        if (previousParent != null) {
            history.record(queries.load(previousParent), CaseEventType.CHILD_REMOVED, child.getCaseNumber(), null, null);
        }
        return mapper.toView(child, parentId);
    }

    public CaseView removeParent(Long childId) {
        var child = queries.require(childId);
        relationships.findByChildCaseId(childId).ifPresent(r -> {
            var parent = queries.load(r.getParentCaseId());
            relationships.delete(r);
            history.record(child, CaseEventType.PARENT_CHANGED, parent.getCaseNumber(), null, null);
            history.record(parent, CaseEventType.CHILD_REMOVED, child.getCaseNumber(), null, null);
        });
        return mapper.toView(child, null);
    }

    private CaseFile createCase(CreateCase command, CaseFile parent) {
        Instant now = Instant.now(clock);
        String category = command.category() == null || command.category().isBlank()
                ? null : categories.requireActiveCode(command.category());
        var caseFile = cases.save(new CaseFile(nextCaseNumber(now), command.title(), command.description(),
                command.type(), category, command.priority(),
                command.severity() != null ? command.severity() : CaseSeverity.MEDIUM));
        history.recordStatusChange(caseFile, null, CaseStatus.NEW, null);
        slaSync.start(caseFile);
        if (parent != null) {
            relationships.save(new CaseRelationship(parent.getId(), caseFile.getId()));
            history.record(caseFile, CaseEventType.PARENT_CHANGED, null, parent.getCaseNumber(), null);
            history.record(parent, CaseEventType.CHILD_ADDED, null, caseFile.getCaseNumber(), null);
        }
        events.created(caseFile, parent == null ? null : parent.getId());

        String assignee = command.assignee() == null || command.assignee().isBlank() ? null : command.assignee();
        if (assignee != null) {
            assignments.assignTo(caseFile, assignee, command.teamId());
        } else if (command.teamId() != null || properties.autoAssignOnCreate()) {
            assignments.autoAssign(caseFile, command.teamId());
        }
        return caseFile;
    }

    /** The parent's ancestors, nearest first (bounded, in case stored data is ever inconsistent). */
    private List<Long> ancestorsOf(Long caseId) {
        var ancestors = new ArrayList<Long>();
        Optional<CaseRelationship> link = relationships.findByChildCaseId(caseId);
        while (link.isPresent() && ancestors.size() <= domain.maxHierarchyDepth()) {
            Long parent = link.get().getParentCaseId();
            ancestors.add(parent);
            link = relationships.findByChildCaseId(parent);
        }
        return ancestors;
    }

    /** Number of levels in the case's subtree, counting the case itself. */
    private int subtreeHeight(Long caseId) {
        int height = 1;
        List<Long> level = List.of(caseId);
        while (height <= domain.maxHierarchyDepth()) {
            level = relationships.findChildIdsOfAny(level);
            if (level.isEmpty()) {
                break;
            }
            height++;
        }
        return height;
    }

    private Map<Long, Long> parentsOf(List<Long> caseIds) {
        Map<Long, Long> parents = new HashMap<>();
        if (!caseIds.isEmpty()) {
            relationships.findByChildCaseIdIn(caseIds).forEach(r -> parents.put(r.getChildCaseId(), r.getParentCaseId()));
        }
        return parents;
    }

    private CaseView view(CaseFile caseFile) {
        Long parent = relationships.findByChildCaseId(caseFile.getId()).map(CaseRelationship::getParentCaseId).orElse(null);
        return mapper.toView(caseFile, parent);
    }

    private String nextCaseNumber(Instant now) {
        int year = now.atZone(ZoneOffset.UTC).getYear();
        return "CASE-%d-%06d".formatted(year, cases.nextCaseNumber());
    }

    private static String str(Long value) {
        return value == null ? null : value.toString();
    }
}
