package com.bprr.casemanagement.sla.application;

import com.bprr.casemanagement.sla.api.SlaKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Request bodies of the SLA administration API. */
public final class SlaCommands {

    private static final String CODE = "[A-Za-z_]{1,50}";

    private SlaCommands() {
    }

    /**
     * An SLA policy. Criteria are the case module's names; leave one out to match any value.
     *
     * @param responseMinutes   working minutes until someone starts the case; null for no response SLA
     * @param resolutionMinutes working minutes until the case is resolved
     * @param pauseStatuses     case statuses that stop the clocks, e.g. PENDING
     */
    public record SavePolicy(
            @NotBlank @Size(max = 100) String name,
            @Pattern(regexp = CODE) String caseType,
            @Pattern(regexp = CODE) String priority,
            @Pattern(regexp = "[A-Za-z0-9_]{1,50}") String category,
            @Pattern(regexp = CODE) String severity,
            @Positive Integer responseMinutes,
            @NotNull @Positive Integer resolutionMinutes,
            Set<@Pattern(regexp = CODE) String> pauseStatuses,
            @NotNull Long calendarId,
            Boolean active,
            List<@Valid SaveLevel> levels) {
    }

    /**
     * One escalation level.
     *
     * @param thresholdPercent below 100 warns that the deadline is near; 100 or more is a breach
     * @param escalateCase     ask Case Management to move the case to ESCALATED
     */
    public record SaveLevel(
            @NotNull SlaKind kind,
            @NotNull @Min(1) @Max(10) Integer level,
            @NotNull @Min(1) @Max(1000) Integer thresholdPercent,
            List<@Size(max = 100) String> notifyUsers,
            Boolean escalateCase) {

        /** {@code escalateCase} is optional and defaults to false. */
        public SaveLevel {
            escalateCase = Boolean.TRUE.equals(escalateCase);
        }
    }

    /**
     * A business calendar.
     *
     * @param timeZone        IANA zone, e.g. Europe/London
     * @param twentyFourSeven count every hour of every day; hours and holidays are then ignored
     * @param hours           working window per weekday; days left out have no working time
     */
    public record SaveCalendar(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 50) String timeZone,
            Boolean twentyFourSeven,
            Boolean active,
            Map<DayOfWeek, @Valid Hours> hours,
            List<@Valid Holiday> holidays) {

        /** {@code twentyFourSeven} is optional and defaults to false. */
        public SaveCalendar {
            twentyFourSeven = Boolean.TRUE.equals(twentyFourSeven);
        }
    }

    /** @param end 00:00 means midnight at the end of the day */
    public record Hours(@NotNull LocalTime start, @NotNull LocalTime end) {
    }

    public record Holiday(@NotNull LocalDate date, @Size(max = 100) String name) {
    }
}
