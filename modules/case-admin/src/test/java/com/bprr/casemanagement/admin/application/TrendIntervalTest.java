package com.bprr.casemanagement.admin.application;

import com.bprr.casemanagement.cases.api.CaseReportFilter;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class TrendIntervalTest {

    @Test
    void periodsStartOnTheDayMondayOrFirstOfTheMonth() {
        LocalDate thursday = LocalDate.parse("2026-12-17");
        assertThat(TrendInterval.DAY.periodStart(thursday)).isEqualTo(thursday);
        assertThat(TrendInterval.WEEK.periodStart(thursday)).isEqualTo(LocalDate.parse("2026-12-14"));
        assertThat(TrendInterval.WEEK.periodStart(LocalDate.parse("2026-12-14"))).isEqualTo(LocalDate.parse("2026-12-14"));
        assertThat(TrendInterval.MONTH.periodStart(thursday)).isEqualTo(LocalDate.parse("2026-12-01"));
        assertThat(TrendInterval.MONTH.next(LocalDate.parse("2026-12-01"))).isEqualTo(LocalDate.parse("2027-01-01"));
    }

    @Test
    void bucketsCoverThePeriodWithoutGaps() {
        var period = new CaseReportFilter(Instant.parse("2026-11-28T10:00:00Z"), Instant.parse("2026-12-03T00:00:00Z"),
                null, null, null, null, null, null, null, null);

        assertThat(AdminReportService.emptyBuckets(period, TrendInterval.DAY, 1).keySet())
                .containsExactly(LocalDate.parse("2026-11-28"), LocalDate.parse("2026-11-29"),
                        LocalDate.parse("2026-11-30"), LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-02"));
        assertThat(AdminReportService.emptyBuckets(period, TrendInterval.WEEK, 1).keySet())
                .containsExactly(LocalDate.parse("2026-11-23"), LocalDate.parse("2026-11-30"));
        assertThat(AdminReportService.emptyBuckets(period, TrendInterval.MONTH, 1).keySet())
                .containsExactly(LocalDate.parse("2026-11-01"), LocalDate.parse("2026-12-01"));
    }
}
