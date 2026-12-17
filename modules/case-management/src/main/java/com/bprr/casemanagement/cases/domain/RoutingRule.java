package com.bprr.casemanagement.cases.domain;

import com.bprr.casemanagement.cases.api.CasePriority;
import com.bprr.casemanagement.cases.api.CaseSeverity;
import com.bprr.casemanagement.cases.api.CaseType;
import com.bprr.casemanagement.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Version;

/**
 * Sends matching cases to a team. Empty criteria match anything; rules are tried in
 * {@code ruleOrder} and the first match wins. If {@code requiredSkill} is set, only team
 * members with that skill are considered for the case.
 */
@Entity
@Table(name = "routing_rules")
public class RoutingRule extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "rule_order", nullable = false)
    private int ruleOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "case_type", length = 30)
    private CaseType caseType;

    @Column(name = "category_code", length = 50)
    private String categoryCode;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CaseSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CasePriority priority;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "required_skill", length = 50)
    private String requiredSkill;

    @Column(nullable = false)
    private boolean active = true;

    @Version
    private long version;

    protected RoutingRule() {
        // for JPA
    }

    public RoutingRule(String name, int ruleOrder, Long teamId) {
        this.name = name;
        this.ruleOrder = ruleOrder;
        this.teamId = teamId;
    }

    /** Whether the rule applies to a case with these attributes. */
    public boolean matches(CaseFile c) {
        return active
                && (caseType == null || caseType == c.getType())
                && (categoryCode == null || categoryCode.equals(c.getCategoryCode()))
                && (severity == null || severity == c.getSeverity())
                && (priority == null || priority == c.getPriority());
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

    public int getRuleOrder() {
        return ruleOrder;
    }

    public void setRuleOrder(int ruleOrder) {
        this.ruleOrder = ruleOrder;
    }

    public CaseType getCaseType() {
        return caseType;
    }

    public void setCaseType(CaseType caseType) {
        this.caseType = caseType;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode) {
        this.categoryCode = categoryCode;
    }

    public CaseSeverity getSeverity() {
        return severity;
    }

    public void setSeverity(CaseSeverity severity) {
        this.severity = severity;
    }

    public CasePriority getPriority() {
        return priority;
    }

    public void setPriority(CasePriority priority) {
        this.priority = priority;
    }

    public Long getTeamId() {
        return teamId;
    }

    public void setTeamId(Long teamId) {
        this.teamId = teamId;
    }

    public String getRequiredSkill() {
        return requiredSkill;
    }

    public void setRequiredSkill(String requiredSkill) {
        this.requiredSkill = requiredSkill == null || requiredSkill.isBlank() ? null : requiredSkill.trim().toUpperCase();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
