package com.bprr.casemanagement.sla.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import com.bprr.casemanagement.sla.api.CaseSlaRequest;
import com.bprr.casemanagement.sla.api.SlaKind;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * SLA targets for the cases it matches. Empty criteria match anything; when several policies match,
 * the one with the most criteria wins (ties: the lowest id).
 */
@Entity
@Table(name = "sla_policies")
public class SlaPolicy extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "case_type", length = 30)
    private String caseType;

    @Column(length = 20)
    private String priority;

    @Column(name = "category_code", length = 50)
    private String categoryCode;

    @Column(length = 20)
    private String severity;

    /** Null: no response SLA. */
    @Column(name = "response_minutes")
    private Integer responseMinutes;

    @Column(name = "resolution_minutes", nullable = false)
    private int resolutionMinutes;

    /** Comma-separated case statuses that stop the clocks, e.g. {@code PENDING}. */
    @Column(name = "pause_statuses", length = 200)
    private String pauseStatuses;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "calendar_id", nullable = false)
    private BusinessCalendar calendar;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "policy", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("slaKind, level")
    private List<SlaEscalationLevel> levels = new ArrayList<>();

    @Version
    private long version;

    protected SlaPolicy() {
    }

    public SlaPolicy(String name, int resolutionMinutes, BusinessCalendar calendar) {
        this.name = name;
        this.resolutionMinutes = resolutionMinutes;
        this.calendar = calendar;
    }

    public boolean matches(CaseSlaRequest request) {
        return active
                && criterion(caseType, request.caseType())
                && criterion(priority, request.priority())
                && criterion(categoryCode, request.category())
                && criterion(severity, request.severity());
    }

    /** How many criteria the policy sets: more is more specific. */
    public int specificity() {
        return (int) java.util.stream.Stream.of(caseType, priority, categoryCode, severity).filter(Objects::nonNull).count();
    }

    public static Comparator<SlaPolicy> mostSpecificFirst() {
        return Comparator.comparingInt(SlaPolicy::specificity).reversed().thenComparing(SlaPolicy::getId);
    }

    public boolean pauses(String status) {
        return status != null && pauseStatusSet().contains(status.toUpperCase(Locale.ROOT));
    }

    public Set<String> pauseStatusSet() {
        if (pauseStatuses == null || pauseStatuses.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(pauseStatuses.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(s -> s.toUpperCase(Locale.ROOT)).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public void setPauseStatusSet(Set<String> statuses) {
        this.pauseStatuses = statuses == null || statuses.isEmpty() ? null : statuses.stream()
                .map(s -> s.trim().toUpperCase(Locale.ROOT)).distinct().collect(Collectors.joining(","));
    }

    public Integer targetMinutes(SlaKind kind) {
        return kind == SlaKind.RESPONSE ? responseMinutes : Integer.valueOf(resolutionMinutes);
    }

    public List<SlaEscalationLevel> levelsFor(SlaKind kind) {
        return levels.stream().filter(l -> l.getSlaKind() == kind)
                .sorted(Comparator.comparingInt(SlaEscalationLevel::getLevel)).toList();
    }

    public void replaceLevels(List<SlaEscalationLevel.Definition> definitions) {
        levels.clear();
        definitions.forEach(d -> levels.add(new SlaEscalationLevel(this, d)));
    }

    private static boolean criterion(String expected, String actual) {
        return expected == null || (actual != null && expected.equalsIgnoreCase(actual));
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCaseType() {
        return caseType;
    }

    public void setCaseType(String caseType) {
        this.caseType = upper(caseType);
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = upper(priority);
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode) {
        this.categoryCode = upper(categoryCode);
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = upper(severity);
    }

    public Integer getResponseMinutes() {
        return responseMinutes;
    }

    public void setResponseMinutes(Integer responseMinutes) {
        this.responseMinutes = responseMinutes;
    }

    public int getResolutionMinutes() {
        return resolutionMinutes;
    }

    public void setResolutionMinutes(int resolutionMinutes) {
        this.resolutionMinutes = resolutionMinutes;
    }

    public BusinessCalendar getCalendar() {
        return calendar;
    }

    public void setCalendar(BusinessCalendar calendar) {
        this.calendar = calendar;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public List<SlaEscalationLevel> getLevels() {
        return List.copyOf(levels);
    }

    private static String upper(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT);
    }
}
