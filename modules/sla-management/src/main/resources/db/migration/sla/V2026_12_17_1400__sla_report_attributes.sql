-- SLA reports by case attributes (refactoring step 5): each clock keeps a copy of the case's type,
-- priority, severity and category, as given to the SLA module when the policy was chosen.
alter table sla_tracking add column case_type varchar(30);
alter table sla_tracking add column priority varchar(20);
alter table sla_tracking add column severity varchar(20);
alter table sla_tracking add column category_code varchar(50);

create index idx_sla_tracking_report on sla_tracking (priority, case_type);
create index idx_sla_breach_history_tracking on sla_breach_history (tracking_id);

-- One-time backfill of existing clocks from the case table (the only read of another module's table,
-- done once at migration time).
update sla_tracking set
    case_type     = (select c.type          from cases c where c.id = sla_tracking.case_id),
    priority      = (select c.priority      from cases c where c.id = sla_tracking.case_id),
    severity      = (select c.severity      from cases c where c.id = sla_tracking.case_id),
    category_code = (select c.category_code from cases c where c.id = sla_tracking.case_id);
