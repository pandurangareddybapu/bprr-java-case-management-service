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

/** A missed SLA deadline (append-only). */
@Entity
@Table(name = "sla_breach_history")
public class SlaBreachRecord extends AuditableEntity {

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
    private Instant deadline;

    @Column(name = "detected_at", nullable = false, updatable = false)
    private Instant detectedAt;

    protected SlaBreachRecord() {
    }

    public SlaBreachRecord(SlaTracking tracking, Instant detectedAt) {
        this.trackingId = tracking.getId();
        this.caseId = tracking.getCaseId();
        this.caseNumber = tracking.getCaseNumber();
        this.kind = tracking.getKind();
        this.deadline = tracking.getDeadline();
        this.detectedAt = detectedAt;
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

    public Instant getDeadline() {
        return deadline;
    }

    public Instant getDetectedAt() {
        return detectedAt;
    }
}
