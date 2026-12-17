package com.bprr.casemanagement.sla.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One run of the SLA monitor: what it checked and what it raised. */
@Entity
@Table(name = "sla_monitoring_runs")
public class SlaMonitoringRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(nullable = false)
    private int checked;

    @Column(name = "levels_raised", nullable = false)
    private int levelsRaised;

    @Column(nullable = false)
    private int breaches;

    @Column(nullable = false)
    private int failures;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(length = 1000)
    private String error;

    protected SlaMonitoringRun() {
    }

    public SlaMonitoringRun(Instant startedAt) {
        this.startedAt = startedAt;
        this.status = "RUNNING";
    }

    public void finish(Instant at, int checked, int levelsRaised, int breaches, int failures, String error) {
        this.finishedAt = at;
        this.checked = checked;
        this.levelsRaised = levelsRaised;
        this.breaches = breaches;
        this.failures = failures;
        this.status = failures == 0 ? "SUCCEEDED" : "COMPLETED_WITH_ERRORS";
        this.error = error == null ? null : error.substring(0, Math.min(error.length(), 1000));
    }

    public Long getId() {
        return id;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public int getChecked() {
        return checked;
    }

    public int getLevelsRaised() {
        return levelsRaised;
    }

    public int getBreaches() {
        return breaches;
    }

    public int getFailures() {
        return failures;
    }

    public String getStatus() {
        return status;
    }

    public String getError() {
        return error;
    }
}
