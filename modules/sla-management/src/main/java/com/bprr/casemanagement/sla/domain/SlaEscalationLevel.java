package com.bprr.casemanagement.sla.domain;

import com.bprr.casemanagement.sla.api.SlaKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Arrays;
import java.util.List;

/**
 * One rung of a policy's escalation ladder, for example: resolution level 1 at 80% (warning),
 * level 2 at 100% (breach, escalate the case), level 3 at 150% (tell a manager).
 */
@Entity
@Table(name = "sla_escalation_levels")
public class SlaEscalationLevel {

    /** What a level does, as given by an administrator. */
    public record Definition(SlaKind kind, int level, int thresholdPercent, List<String> notifyUsers,
                             boolean escalateCase) {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false, updatable = false)
    private SlaPolicy policy;

    @Enumerated(EnumType.STRING)
    @Column(name = "sla_kind", nullable = false, length = 20)
    private SlaKind slaKind;

    @Column(nullable = false)
    private int level;

    @Column(name = "threshold_percent", nullable = false)
    private int thresholdPercent;

    /** Comma-separated usernames. */
    @Column(name = "notify_users", length = 500)
    private String notifyUsers;

    @Column(name = "escalate_case", nullable = false)
    private boolean escalateCase;

    protected SlaEscalationLevel() {
    }

    SlaEscalationLevel(SlaPolicy policy, Definition d) {
        this.policy = policy;
        this.slaKind = d.kind();
        this.level = d.level();
        this.thresholdPercent = d.thresholdPercent();
        this.notifyUsers = d.notifyUsers() == null || d.notifyUsers().isEmpty() ? null
                : String.join(",", d.notifyUsers().stream().map(String::trim).filter(u -> !u.isEmpty()).toList());
        this.escalateCase = d.escalateCase();
    }

    /** True when the level means the deadline was missed. */
    public boolean isBreach() {
        return thresholdPercent >= 100;
    }

    public SlaKind getSlaKind() {
        return slaKind;
    }

    public int getLevel() {
        return level;
    }

    public int getThresholdPercent() {
        return thresholdPercent;
    }

    public List<String> notifyUserList() {
        return notifyUsers == null ? List.of()
                : Arrays.stream(notifyUsers.split(",")).map(String::trim).filter(u -> !u.isEmpty()).toList();
    }

    public boolean isEscalateCase() {
        return escalateCase;
    }

    public Definition toDefinition() {
        return new Definition(slaKind, level, thresholdPercent, notifyUserList(), escalateCase);
    }
}
