package com.bprr.casemanagement.sla.domain;

import com.bprr.casemanagement.shared.AuditableEntity;
import com.bprr.casemanagement.sla.api.SlaKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** One escalation level reached by a clock (append-only); unique per clock and level. */
@Entity
@Table(name = "sla_escalation_history")
public class SlaEscalationRecord extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tracking_id", nullable = false, updatable = false)
    private Long trackingId;

    @Column(name = "case_id", nullable = false, updatable = false)
    private Long caseId;

    @Column(name = "case_number", nullable = false, length = 30, updatable = false)
    private String caseNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "sla_kind", nullable = false, length = 20, updatable = false)
    private SlaKind kind;

    @Column(nullable = false, updatable = false)
    private int level;

    @Column(name = "threshold_percent", nullable = false, updatable = false)
    private int thresholdPercent;

    @Column(name = "event_id", nullable = false, length = 36, updatable = false)
    private String eventId;

    @Column(name = "escalated_at", nullable = false, updatable = false)
    private Instant escalatedAt;

    protected SlaEscalationRecord() {
    }

    public SlaEscalationRecord(SlaTracking tracking, SlaEscalationLevel level, UUID eventId, Instant escalatedAt) {
        this.trackingId = tracking.getId();
        this.caseId = tracking.getCaseId();
        this.caseNumber = tracking.getCaseNumber();
        this.kind = tracking.getKind();
        this.level = level.getLevel();
        this.thresholdPercent = level.getThresholdPercent();
        this.eventId = eventId.toString();
        this.escalatedAt = escalatedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getCaseId() {
        return caseId;
    }

    public String getCaseNumber() {
        return caseNumber;
    }

    public SlaKind getKind() {
        return kind;
    }

    public int getLevel() {
        return level;
    }

    public int getThresholdPercent() {
        return thresholdPercent;
    }

    public String getEventId() {
        return eventId;
    }

    public Instant getEscalatedAt() {
        return escalatedAt;
    }
}
