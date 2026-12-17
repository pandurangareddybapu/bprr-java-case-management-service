package com.bprr.casemanagement.sla.api;

import java.time.Duration;
import java.util.List;

/** Aggregate SLA figures for the administration module, computed inside the SLA module. */
public interface SlaReportingApi {

    /** One entry per SLA kind. */
    List<SlaReports.KindSummary> summary(SlaReportFilter filter);

    /** Breaches per day and kind in the filter's period (required). Days without breaches are left out. */
    List<SlaReports.DailyBreaches> dailyBreaches(SlaReportFilter filter);

    /** Running clocks due within {@code within}, soonest first. */
    List<SlaReports.UpcomingDeadline> upcoming(SlaReportFilter filter, Duration within, int limit);
}
