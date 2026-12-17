# Modular Monolith Refactoring: Analysis and Proposal

**Status: approved with the recommended answers to D1–D8, and implemented (steps 0–7); see [Progress](#progress).
The current design is described in [APPROACH.md](APPROACH.md).**

This document answers Phase 1 (existing application analysis), Phase 2 (target architecture) and
Phase 3 (database design) of the refactoring specification, plus the migration plan. Section 9
lists the decisions that need your approval before implementation starts.

It also respects the rule agreed earlier: **other systems integrate only through REST**.
All events in this design are in-process Spring events stored in the application's own database
(see section 4). No Kafka, RabbitMQ or other broker is introduced.

---

## 1. Phase 1: assessment of the current application

### 1.1 What exists today

One Maven module, Java 25, Spring Boot 4.2, about 3,400 lines of main code in 16 packages,
organised **by technical layer** (`controller`, `service`, `repository`, `domain`, `dto`…),
not by business capability.

| Spec module | What already exists | Where it lives today |
|---|---|---|
| **1. Case Management** | Case CRUD, `CASE-yyyy-nnnnnn` numbers, type, priority, search/filter/sort/paging, notes, tasks, parties, audit history, workflow state machine, manual assignment, optimistic locking | `controller`, `service`, `domain`, `repository`, `workflow`, `mapper`, `dto` |
| **2. SLA Management** | Fixed SLA per priority (enum), `dueAt`, `overdue` flag, scheduled one-time escalation | Mixed in: `CasePriority.sla()`, `CaseFile.dueAt/escalatedAt`, `escalation` package |
| **3. Notification** | In-app notifications, read/unread, plain-text email via `@Async`, after-commit listener | `notification` package, reads `escalation` config |
| **4. Document Management** | Upload/list/download/delete, SHA-256, file-name cleaning, local file storage behind an interface | `document` package, uses case repository via `CaseLookup` |
| **5. Administration & Reporting** | Summary (counts, overdue, SLA %, average resolution time) and workload per assignee | `report` package, JPQL directly over the case tables |
| Cross-cutting | Security (JWT/Keycloak + Basic), ProblemDetail errors, correlation id, Prometheus metrics, Flyway (V1, V2), Testcontainers, CI, Docker | `security`, `exception`, `observability`, `config` |

**Tests:** 62 (unit plus full-stack MockMvc on H2) and one PostgreSQL Testcontainers test, which runs in CI.

### 1.2 Coupling found (imports between packages)

```
service       -> domain dto event exception mapper repository security workflow
notification  -> domain dto escalation event exception repository security
escalation    -> domain event repository security service
document      -> domain dto exception mapper repository service
report        -> domain                      (queries case + task entities directly)
mapper        -> domain dto workflow         (one mapper for every feature)
```

Main problems, measured against the spec's module rules:

1. **One shared entity package.** All 7 entities and all enums sit in `domain`. Every feature
   reads every entity, so no business module owns its data.
2. **Shared repositories.** `document` and `escalation` reach case data through `CaseLookup` and
   `CaseRepository`. `report` queries `CaseFile` and `CaseTask` entities directly. The spec forbids
   both ("do not access another module's repositories", "admin uses reporting interfaces").
3. **SLA is not a module.** The SLA rule is hard-coded in the `CasePriority` enum, and SLA state
   (`due_at`, `escalated_at`) lives in the `cases` table, which the case module owns.
4. **Notification depends on another module's internals.** It imports `EscalationProperties`
   from `escalation`, and `domain` enums.
5. **One mapper and one DTO package for every feature**, so a change in one feature touches shared files.
6. **Cross-module foreign keys.** `case_documents`, `notifications` and `case_history` all reference
   `cases(id)`, which ties the tables together and would block extracting a module later.

**What is already good and will be kept:** the workflow state machine, domain events as a sealed
interface, after-commit listeners, ProblemDetail errors, security rules, the correlation id,
metrics, Testcontainers and CI.

### 1.3 Gaps against the specification

| Module | Missing |
|---|---|
| Case | category, severity; parent–child cases with completion rules and cycle prevention; automatic routing (workload / skill / team / category); a separate reassign action; assignment history; `PENDING` and `ESCALATED` statuses; workflow endpoint; configurable closure rules; teams |
| SLA | policies by type/priority/category/severity; response vs resolution SLAs; business calendars, working hours, holidays; elapsed/remaining time; pause/resume; "approaching" detection; multi-level escalation; monitoring run history; protection against duplicate runs on several instances |
| Notification | HTML templates with variables; preferences; delivery status, history, retries, de-duplication; dedicated thread pool; triggers for creation, reassignment, SLA approaching/breach, document upload, resolution, closure; outbox |
| Document | versions; archive; S3 and MinIO storage; file-type allowlist; access history; richer metadata; `/documents/{id}` routes |
| Admin | category breakdowns; trends (creation, closure, SLA breaches); date/status/priority/category/user/team/type filters; response-time metrics; team workload; `/admin/*` routes |
| Security | team-level and case-level permissions |
| Config | `dev`, `sit`, `uat`, `prod` profiles |

### 1.4 Refactoring risks

| Risk | Mitigation |
|---|---|
| Breaking existing API clients | Keep every current `/api/v1` route; add the spec's routes next to them (section 6) |
| Losing data in existing tables | Forward-only Flyway migrations that copy data, never drop-and-recreate (section 5.4) |
| Moving events after commit / async makes behaviour harder to test | Spring Modulith `Scenario` tests and its event publication registry (section 4.1) |
| Regressions during a big move | Step 0 moves code without changing behaviour; the 62 existing tests must stay green after every step |
| H2 and PostgreSQL behave differently (e.g. date functions in trends) | Reporting SQL limited to functions both support; PostgreSQL test in CI on every push |
| Scheduler running on every instance | ShedLock (JDBC lock table) |

---

## 2. Phase 2: target architecture

### 2.1 Maven structure

The specification's layout, with the existing base package `com.bprr.casemanagement`:

```
bprr-java-case-management-service/
├── pom.xml                         parent: Java 25, Spring Boot 4.2 parent, dependency versions
├── modules/
│   ├── shared-kernel/              small genuinely-shared types only (2.4)
│   ├── case-management/
│   ├── sla-management/
│   ├── notification/
│   ├── document-management/
│   └── case-admin/
├── application/                    the single Spring Boot app: main class, security, error handling,
│                                   observability, OpenAPI, profiles; builds the one executable JAR
├── config/                         docker-compose, Keycloak realm, Prometheus (moved from ops/)
└── docs/
```

**One Maven module per business module**, not separate `-api` and `-impl` artifacts. Inside each
module, only the `api` package is public to other modules, and **Spring Modulith enforces** that
with a test (`ApplicationModules.of(...).verify()`) that fails the build if:

- a module uses another module's non-`api` types
- module dependencies form a cycle

*Trade-off:* separate api/impl artifacts would let the compiler enforce boundaries too, but they
double the number of POMs (twelve instead of six) for little extra safety, given the verification
test. This choice can be revisited when a module is actually extracted.

### 2.2 Package layout inside each module

```
com.bprr.casemanagement.<module>
├── api/              public: facade interfaces, DTO records, integration events   (@NamedInterface)
├── application/      use cases, transactions, orchestration (the only callers of repositories)
├── domain/           entities, value objects, domain services, business rules (no Spring web)
├── infrastructure/   JPA repositories, storage, mail, schedulers, external adapters
└── web/              REST controllers, request/response DTOs, validation
```

Module names (Java packages): `cases`, `sla`, `notifications`, `documents`, `admin`, `shared`, plus
`platform` for the application's cross-cutting code. *(Plural `notifications` and `documents`
avoid a package split with the old `notification`/`document` packages while code is being moved.)*

### 2.3 Module dependencies (no cycles)

```mermaid
flowchart LR
    cases[case-management] -->|SlaApi: start/pause/resume/stop tracking, read deadlines| sla[sla-management]
    sla -. SlaApproaching / SlaBreached events .-> cases
    document[document-management] -->|CaseAccessApi: case exists? may user see it?| cases
    notification -. listens to events .-> cases
    notification -. listens to events .-> sla
    notification -. listens to events .-> document
    admin[case-admin] -->|CaseReportingApi| cases
    admin -->|SlaReportingApi| sla
    all[all modules] --> shared[shared-kernel]
```

Solid arrows are synchronous calls on the target's `api`. Dotted arrows are events whose contracts
live in the publisher's `api`. The **build dependency always follows the arrow**: notification
depends on cases, sla and document, never the reverse.

**Key decision: SLA and Case without a cycle.** Case Management calls SLA synchronously, which is
the spec's own example. On creation it calls `slaApi.startTracking(...)`; on a status change it
calls `pause`, `resume` or `stop`; to show deadlines it calls `slaApi.deadlines(caseId)`.

The SLA module never calls Case Management. When a deadline is near or missed, it publishes
`SlaApproachingEvent` or `SlaBreachedEvent`. Case Management listens to `SlaBreachedEvent`, moves
the case to `ESCALATED` and publishes `CaseEscalatedEvent`. So the case module owns case status,
and the SLA module owns time.

### 2.4 Shared kernel (deliberately small)

| Type | Why it is shared |
|---|---|
| `CaseId` | Typed case reference used in every module's API and events (wraps `Long`) |
| `AuditableEntity` | Same audit columns in every table |
| `CurrentUser` (interface) + implementation | Every module needs "who is acting" |
| `BusinessRuleException`, `ResourceNotFoundException` | One error format across modules |
| `PageResponse<T>` | One paging shape across the API |

Security configuration, error handling, the correlation filter and OpenAPI go into `application`,
not the shared kernel.

### 2.5 Public module APIs (synchronous)

| Module | Interface | Operations |
|---|---|---|
| cases | `CaseAccessApi` | `exists(CaseId)`, `canView(CaseId, user)`, `canModify(CaseId, user)`, `summary(CaseId)` |
| cases | `CaseReportingApi` | counts by status/priority/category/type, trends, workload by user/team (with filters) |
| sla | `SlaApi` | `startTracking(CaseSlaRequest)`, `pause`, `resume`, `stop`, `deadlines(CaseId)` |
| sla | `SlaReportingApi` | compliance %, breach counts and trends, upcoming deadlines, average response and resolution time |
| document | `DocumentApi` | `countFor(CaseId)`, `list(CaseId)` |
| notification | (none needed) | It only listens. Preferences are managed through its own REST API |

### 2.6 Event contracts

Immutable records in each publisher's `api.events` package, with IDs and values only (never entities):

| Publisher | Events |
|---|---|
| cases | `CaseCreatedEvent`, `CaseAssignedEvent`, `CaseReassignedEvent`, `CaseStatusChangedEvent`, `CaseEscalatedEvent`, `CaseResolvedEvent`, `CaseClosedEvent` |
| sla | `SlaApproachingEvent`, `SlaBreachedEvent` |
| document | `DocumentUploadedEvent`, `DocumentDeletedEvent` |

Each event carries an `eventId` (UUID), `occurredAt`, `actor` and `caseId`, plus its specific fields.
`eventId` is what makes duplicate handling detectable (4.2).

---

## 3. Module designs

### 3.1 Case Management (`cases`)

- **New fields:** `category` (configurable table, not an enum, so admins can add categories),
  `severity` (enum: LOW…CRITICAL), `teamId`, `parentCaseId`.
- **Parent–child cases:**
  - `POST /cases/{parentId}/children` creates a child; `GET /cases/{id}/children` lists them.
  - Each child follows its own workflow.
  - **Parent completion rule**, configurable per case type:
    - `ALL_CHILDREN_CLOSED`: a parent cannot be resolved while a child is open (default)
    - `INDEPENDENT`: no restriction
  - **Cycle prevention:** a new parent may not be the case itself or any of its descendants,
    checked with a recursive query. Maximum depth is configurable (default 5).
- **Statuses:** NEW, ASSIGNED, IN_PROGRESS, PENDING, ESCALATED, RESOLVED, CLOSED, REOPENED
  (decision D3 in section 9). The transitions stay in one table-driven state machine
  (`CaseStatusTransitionService`).
  - Every status change is written to `case_status_history`.
  - `GET /cases/{id}/workflow` returns the current status, allowed actions and status history.
- **Assignment and routing:**
  - `CaseAssignmentService` handles manual assign and reassign. Each change is a row in
    `case_assignments` with from, to, by, reason and time.
  - `CaseRoutingService` handles automatic assignment. It applies the first matching
    `routing_rules` row (category / type / severity → team), then picks the member of that team
    who has the required skill and the fewest open cases.
  - Teams, members and skills are managed in this module (`/api/v1/teams`; decision D5).
- **Existing features kept:** notes (stored as `case_comments`, still exposed at `/notes`), tasks,
  parties, full history, search.
- **Spec component names used:** `CaseController`, `CaseApplicationService`, `CaseDomainService`,
  `CaseRepository`, `CaseAssignmentService`, `CaseRoutingService`, `CaseWorkflowService`,
  `CaseHistoryService`, `CaseStatusTransitionService`.

### 3.2 SLA Management (`sla`)

- **Policies (`sla_policies`).** Match on case type, priority, category and severity; empty means
  "any", and the most specific match wins. Each policy has:
  - a response target (first move out of NEW/ASSIGNED into IN_PROGRESS) and a resolution target
  - the statuses that pause the clock (default PENDING)
  - an escalation ladder (`sla_escalation_levels`), for example level 1 at 80% (warning),
    level 2 at 100% (breach), level 3 at 150% (to a manager)
  - a business calendar

  A seed policy reproduces today's SLAs (24 h / 3 / 5 / 10 days).
- **Business calendars.** Working hours per weekday, a time zone, and holidays.
  `WorkingCalendar` adds working time only: for example, 8 working hours starting Friday
  16:00 ends Monday 16:00 with 09:00–17:00 office hours. Elapsed and remaining time are also counted in working time.
- **Tracking (`sla_tracking`).** One row per case and SLA kind (response, resolution) with start,
  deadline, paused-since, total paused time, met/breached time and current escalation level.
  Pause and resume shift the deadline by the paused working time.
- **Monitoring.**
  - `SlaScheduler` runs every N minutes (configurable), protected by **ShedLock** so only one
    instance runs it.
  - It finds trackings that crossed their next escalation threshold. It raises the level in the
    same transaction as it publishes the event, so each level is processed **exactly once**.
  - Each run is recorded in `sla_monitoring_runs`, and each breach and escalation in
    `sla_breach_history` and `sla_escalation_history`.
- **REST:** `/sla/policies` (CRUD, ADMIN), `/sla/cases/{caseId}`, `/sla/breaches`,
  `/sla/escalations`, `/sla/dashboard`.

### 3.3 Notification (`notification`)

- **Listeners** use Spring Modulith `@ApplicationModuleListener`, which means after commit, async
  and in a new transaction, on a **dedicated thread pool** (`notificationExecutor`, with configurable
  size and queue).
- **Templates (`notification_templates`):** one per event type, channel and language, with a subject
  and an HTML body using `{{variable}}` placeholders. Values are HTML-escaped. Seeded defaults are
  editable by an admin. *(Simple substitution instead of a template engine: enough for these
  messages, with no extra dependency.)*
- **Preferences (`notification_preferences`):** per user, event type and channel (in-app / email)
  on or off. Exposed at `GET` and `PUT /notifications/preferences`.
- **Delivery (`notification_delivery_history`):** each email attempt is recorded with its status
  (PENDING, SENT, FAILED, GAVE_UP), error and attempt number.
  - `NotificationRetryService` retries failures with exponential backoff, up to a configured maximum.
  - A unique key `(event_id, recipient, channel)` prevents duplicate delivery if an event is
    handled twice.
- **Triggers:** creation, assignment, reassignment, status change, escalation, SLA approaching and
  breach, document upload, resolution and closure, each with configurable recipients.
- **Boundaries:** the module only uses event payloads. It never reads case, SLA or document tables.

### 3.4 Document Management (`document`)

- **Storage interface `DocumentStorageService`, three implementations chosen by
  `app.storage.provider`:**
  - `LocalDocumentStorageService`
  - `S3DocumentStorageService` (AWS SDK v2)
  - `MinioDocumentStorageService`: the same S3 client with a custom endpoint and path-style access.
    MinIO is S3-compatible, so this needs no separate MinIO SDK.
- **Versions.** Uploading the same file name to the same case again creates a new version. Earlier
  versions stay downloadable (`GET /documents/{id}/versions`). Metadata includes ID, case ID,
  original and stored name, extension, MIME type, size, SHA-256, provider, object key, uploader,
  upload time, version and status (ACTIVE / ARCHIVED / DELETED).
- **Delete** is a soft delete (status DELETED, the object is kept for audit and can be purged later).
  **Archive** marks a document read-only.
- **Validation:** extension and MIME allowlist (configurable), size limit, and content sniffing of
  the first bytes so a renamed `.exe` is rejected.
- **Authorization:** every call checks `CaseAccessApi.canView` or `canModify` for the case.
- **Access history (`document_access_history`):** records each download and view with who and when.
- **Routes:** the spec's routes, with the current routes kept as aliases.

### 3.5 Case Administration and Reporting (`admin`)

- **Owns no business tables.** It calls `CaseReportingApi` and `SlaReportingApi`, which run
  optimised aggregate queries inside their own modules and return DTO records.
- **Endpoints:** `/admin/dashboard`, `/admin/cases/status-summary`, `/admin/cases/priority-summary`,
  `/admin/sla/summary`, `/admin/users/workload`, `/admin/reports/case-trends`,
  `/admin/reports/sla-breaches`.
- **Common filters:** date range, status, priority, category, assignee, team, type.
  Trends are bucketed by day, week or month.
- **Performance:** plain indexed aggregate queries. A materialized view is added only if
  measurements show it is needed (the spec says "only when justified").

### 3.6 Cross-cutting (in `application`)

- **Security, roles kept:**
  - New team-level and case-level rules (decision D6):
    - CASE_WORKER: cases assigned to them or to their teams
    - SUPERVISOR: their teams' cases
    - ADMIN: everything
    - VIEWER: read-only within their teams
  - Teams come from a Keycloak `groups` claim, or from the case module's team tables in local mode.
  - Admin APIs are restricted to ADMIN and SUPERVISOR.
- **Errors:** the same ProblemDetail format, plus storage errors (`503`) and data integrity errors (`409`).
- **Correlation id and metrics:** unchanged, plus per-module metrics, for example
  `sla_breaches_total` and `notifications_delivery_total{status}`.
- **Profiles:** `application.yml` plus `-local`, `-dev`, `-sit`, `-uat` and `-prod`. Secrets only
  come from environment variables.
- **Async executors:** named pools for notifications and for general async work. On Java 25
  they can use virtual threads.

---

## 4. Reliability of events

### 4.1 Publication registry (outbox) without a broker

Spring Modulith's **JPA event publication registry** stores each event in an `event_publication`
table **in the same transaction** as the business change.

- The listener marks it complete when it succeeds.
- Incomplete publications are retried on restart, and on a schedule.

This is the spec's Transactional Outbox, fully inside the application's own database. Modulith's
optional *externalization* to Kafka, AMQP or JMS will **not** be used.

### 4.2 Duplicate handling

Listeners use the `eventId` to detect duplicates: notification delivery has a unique key, and SLA
level updates are idempotent. The SLA scheduler is protected by ShedLock and by the "raise level
in the same transaction" rule.

### 4.3 Errors

An error in a listener never rolls back the business change, because it runs after commit.
It is logged with the correlation id and retried.

---

## 5. Phase 3: database design

### 5.1 Ownership

One PostgreSQL database. Each table belongs to exactly one module, and only that module's
repositories touch it.

| Module | Tables (new or **renamed**) |
|---|---|
| cases | `cases`, `case_relationships`, `case_comments` (**from** `case_notes`), `case_history`, `case_assignments`, `case_status_history`, `case_workflow` (per-type rules: completion rule, closure checks), `case_tasks`, `case_parties`, `case_categories`, `teams`, `team_members`, `routing_rules` |
| sla | `sla_policies`, `sla_escalation_levels`, `sla_tracking`, `sla_breach_history`, `sla_escalation_history`, `sla_monitoring_runs`, `business_calendars`, `business_hours`, `business_holidays`, `shedlock` |
| notification | `notifications`, `notification_templates`, `notification_preferences`, `notification_delivery_history` |
| document | `documents` (**from** `case_documents`), `document_versions`, `document_access_history` |
| platform | `event_publication` (Spring Modulith), `flyway_schema_history` |

### 5.2 Rules

- **Foreign keys only within a module.** Cross-module references such as `documents.case_id` and
  `sla_tracking.case_id` are plain indexed columns, checked through the owning module's API.
  This removes the existing FKs from `case_documents` and `notifications` to `cases`, and lets a
  module move to its own database later.
- Every table has `created_at`, `created_by`, `updated_at` and `updated_by`. Tables with concurrent
  updates (`cases`, `sla_tracking`, `documents`, `notification_delivery_history`) have a `version`
  column for optimistic locking.
- Unique constraints back the business rules: one SLA tracking per case and kind, one delivery per
  event/recipient/channel, one relationship per child.
- Indexes cover the search and report filters.

### 5.3 Migrations

- One Flyway history table. Each module ships its scripts in its own folder
  (`db/migration/cases`, `db/migration/sla`…), and Flyway is configured with all of them.
- New scripts use **timestamp versions** such as `V2026_12_18_1000__cases_add_category.sql`, so two
  modules can never clash on a version number.
- Existing `V1` and `V2` stay unchanged.

### 5.4 Moving existing data (forward-only)

| Change | How |
|---|---|
| `case_notes` → `case_comments` | rename table |
| `case_documents` → `documents` + `document_versions` | create, copy rows as version 1 / ACTIVE / provider LOCAL, drop old table |
| `cases.due_at`, `cases.escalated_at` → `sla_tracking` | create a resolution tracking row per open case from `created_at` and `due_at`, then drop the columns |
| `PENDING_INFO` → `PENDING` | `update cases set status = 'PENDING' where status = 'PENDING_INFO'` (if D3 approved) |
| Cross-module FKs | drop constraints, keep indexes |

---

## 6. REST API compatibility

All routes stay under the existing **`/api/v1`** prefix (decision D2). Existing routes keep working;
where the spec names a different route, both are served and the old one is marked deprecated in
Swagger.

| Spec route | Current route kept as alias |
|---|---|
| `POST /cases/{id}/assign`, `POST /cases/{id}/reassign` | `PATCH /cases/{id}/assignment` |
| `POST /cases/{id}/status` | `PATCH /cases/{id}/status` |
| `PUT /notifications/{id}/read`, `PUT /notifications/read-all` | `PATCH /notifications/{id}/read`, `POST /notifications/read-all` |
| `GET /documents/{documentId}`, `/download`, `DELETE /documents/{documentId}` | `/cases/{caseId}/documents/{docId}/content`, `DELETE /cases/{caseId}/documents/{docId}` |
| `/admin/...` | `/reports/summary`, `/reports/workload` |

New routes: `/cases/{id}/children`, `/cases/{id}/workflow`, `/sla/**`, `/notifications/{id}`,
`/notifications/preferences`, `/documents/{id}/versions`, `/teams/**`, and the new `/admin/**` routes.

Changes visible to clients:

- The case response's `dueAt`, `overdue` and `escalatedAt` come from the SLA module. The same
  fields stay, and a `sla` object is added with response and resolution deadlines and remaining
  time. `escalatedAt` keeps its name, but escalation now also changes the case's `status`.
- `PENDING_INFO` becomes `PENDING` (D3).

---

## 7. Testing plan

| Kind | Examples |
|---|---|
| Architecture | `ApplicationModules.verify()`: no cycles, only `api` packages used across modules; generated module documentation (C4/PlantUML) in `docs/` |
| Unit | state machine, cycle detection, routing choice, business-calendar arithmetic (weekends, holidays, time zones), pause/resume, template rendering, retry backoff, file-type sniffing |
| Module (`@ApplicationModuleTest`) | each module started alone with its dependencies mocked; Modulith `Scenario` to assert published and consumed events |
| Integration | existing MockMvc suites kept; new suites per module; scheduler/escalation (exactly-once); storage (local and MinIO via Testcontainers); security (team and case scope); dashboard aggregation |
| Concurrency | two simultaneous assignments of the same case: one wins, one gets 409 |
| PostgreSQL | Testcontainers suite in CI |

---

## 8. Migration plan (incremental)

Each step is one reviewable commit (or a few), and ends with: build on Java 25, all tests green,
module verification green, push.

| Step | Content | Behaviour change |
|---|---|---|
| **0** | Maven multi-module skeleton; move existing code into `application` + `shared-kernel`; add Spring Modulith and the verification test (no module rules enforced yet) | none: 62 tests stay green |
| **1** | **Case Management** module: move case code behind `api`; category, severity, parent–child, statuses, assign/reassign/routing, teams, workflow endpoint, assignment and status history | new features; aliases keep old routes |
| **2** | **SLA Management**: policies, calendars, response/resolution, pause/resume, tracking, multi-level escalation, ShedLock, monitoring history; migrate `due_at`/`escalated_at` | SLA now configurable |
| **3** | **Notification**: templates, preferences, delivery history, retries, de-duplication, executor, all triggers, event publication registry | richer notifications |
| **4** | **Document Management**: versions, archive, S3/MinIO/local, validation, access history, new routes | new routes, old kept |
| **5** | **Case Administration**: reporting APIs in cases and sla, admin endpoints, filters, trends | new routes, old kept |
| **6** | Security and reliability: team- and case-level permissions, final error handling, retries | access narrows (D6) |
| **7** | Profiles (local/dev/sit/uat/prod), docker-compose (+ MinIO), full module verification, generated module docs, update `APPROACH.md` and README | none |

---

## 9. Decisions needed before implementation

| # | Decision | Recommendation |
|---|---|---|
| D1 | Approve the module boundaries, dependency direction (Case → SLA via API, SLA → Case via events) and one-Maven-module-per-business-module approach | Approve |
| D2 | API prefix: keep `/api/v1/...` (current) or use the spec's `/api/...` | Keep `/api/v1`; old routes kept as deprecated aliases |
| D3 | Status names: rename `PENDING_INFO` → `PENDING` and add `ESCALATED` as a real status | Yes to both, with a data migration |
| D4 | Existing data: is this service deployed anywhere with data to preserve? | If not, the same forward-only migrations are still used, so nothing is lost either way |
| D5 | Where teams, members and skills come from: tables managed in the case module, with Keycloak groups only for login scope | Tables in the case module plus `/api/v1/teams` |
| D6 | Case-level access: should CASE_WORKER and VIEWER only see their own/team's cases? (Today they see all.) | Yes, for workers and viewers; supervisors see their teams; admin sees all |
| D7 | Lombok: the spec allows it "where appropriate" | Don't add it: records for DTOs and events, explicit JPA entities |
| D8 | Review cadence: stop for your review after each step in section 8, or run all steps and review at the end | Stop after steps 0, 1 and 2 (the biggest structural changes), then continue |

---

## Progress

| Step | Status | Notes |
|---|---|---|
| 0 | ✅ Done | Maven multi-module build. `shared-kernel` holds `AuditableEntity`, the `CurrentUser` interface (Spring Security implementation in `platform`), `BusinessRuleException` (now with title and details), `ResourceNotFoundException` and `PageResponse`. Cross-cutting code moved to `application/.../platform`. Business code still in the application's old packages, excluded from `ModularityTest` until moved. 65 tests pass (62 existing plus 3 boundary tests). |
| 1 | ✅ Done | `modules/case-management` (package `cases`) holds all case code in `api` / `application` / `domain` / `infrastructure` / `web`. Public API: enums, `CaseAccessApi`, `CaseSummary` and the sealed `CaseEvent` events. New: child cases with cycle and depth checks, categories, severity, `PENDING` and `ESCALATED` statuses (`PENDING_INFO` still accepted), per-type workflow rules, status and assignment history tables, teams with skills, routing rules with least-loaded assignment, `/assign` and `/reassign`. Old routes kept. Migration `db/migration/cases/V2026_12_17_1000__case_management_module.sql` renames `case_notes` to `case_comments`, renames the old status and backfills both history tables. Documents, notifications, escalation, metrics and reports still live in the application and use the case module directly until their steps; `ModularityTest` still excludes those packages. 94 tests pass (1 PostgreSQL test skipped without Docker). |
| 2 | ✅ Done | `modules/sla-management` (package `sla`). Public API: `SlaApi` (start, reclassify, status changed, read) and `SlaApproachingEvent` / `SlaBreachedEvent`; case attributes cross as plain names, so SLA never depends on Case Management. Policies with response and resolution targets, pausing statuses and an escalation ladder; business calendars (`WorkingCalendar` does the working-time arithmetic); one clock per case and kind; monitor with ShedLock, exactly-once levels and run history; breach and escalation history; `/sla/**` API. The case module escalates on `SlaBreachedEvent`; the old escalation job is gone. **Difference from the plan:** `cases.due_at` is kept as the case module's copy of the resolution deadline (for search, the overdue filter and reports), not dropped; it is empty while paused. `escalated_at` stays as the time the case moved to ESCALATED. Existing cases got a resolution clock from their `due_at` (no response clock; open `PENDING` cases start pausing at their next status change). 124 tests pass (1 PostgreSQL test skipped without Docker). |
| 3 | ✅ Done | `modules/notification` (package `notifications`); the application's old `notification` package is gone. Spring Modulith **JDBC event publication registry** (`event_publication`, created by Flyway; completion mode delete; externalization off) plus `EventPublicationResubmitter` (ShedLock) and the staleness check: a failed or interrupted listener gets its event again. Listeners run after commit on the `notificationExecutor` pool (Boot's default executor is kept with `spring.task.execution.mode=force`). Triggers with recipient rules, per-user preferences, templates per type/channel/language with HTML escaping, delivery history with the unique `(event, recipient, channel)` key, email retries with exponential backoff and GAVE_UP, admin retry. ShedLock's lock provider moved to `platform`. Uses the JDBC registry rather than JPA so Hibernate does not validate Modulith's table. The notification FK to `cases` is dropped on PostgreSQL. Document-upload notifications come with step 4. 142 tests pass (1 PostgreSQL test skipped without Docker). |
| 4 | ✅ Done | `modules/document-management` (package `documents`); the application's old `document` package is gone. `DocumentStorageService` with `LocalDocumentStorageService`, `S3DocumentStorageService` (AWS SDK v2) and `MinioDocumentStorageService` (same client, custom endpoint, path style), chosen by `app.storage.provider`. Versions (same file name = new version), archive (read-only), soft delete (files kept), extension and MIME allowlists, size limit (413), content sniffing (`FileContent`, `FileTypePolicy`: renamed programs and mismatched content refused), access history, new `/documents/**` routes with the old ones kept. `CaseAccessApi` gained `canView` / `canModify` (closed cases read-only; team rules in step 6) and the case module a `CaseActivityApi` for history entries. Events `DocumentUploadedEvent` / `DocumentDeletedEvent`; uploads notify the assignee. `case_documents` was renamed to `documents` (ids kept) and its file details moved to `document_versions` as version 1. MinIO round trip on Testcontainers in CI. 160 tests pass (PostgreSQL and MinIO tests skipped without Docker). |
| 5 | ✅ Done | `modules/case-admin` (package `admin`) owns no tables. `CaseReportingApi` (overview, counts by status/priority/severity/type/category, per-day counts, workload per user and team) and `SlaReportingApi` (per-kind compliance, time to meet, breaches, open clocks, per-day breaches, upcoming deadlines) run the aggregate queries in their modules. Common filters on all `/admin/**` routes; trends by DAY/WEEK/MONTH built from per-day counts. SLA clocks now keep the case's type, priority, severity and category so SLA figures can be filtered by them (backfilled once from `cases`); status/assignee/team filters do not apply to SLA figures. `/reports/summary` and `/reports/workload` kept with the same responses; the application's old `report` package is gone. `CaseMetrics` moved to `platform`, so `ModularityTest` now checks all code with no exclusions. 167 tests pass (PostgreSQL and MinIO tests skipped without Docker). |
| 6 | ✅ Done | Case-level access (D6) in the case module's `CaseAccessPolicy`: admin all; supervisor their teams, the no-team intake queue, and cases they are assigned to or opened; worker assigned, opened, team, or task assignee; viewer their teams, read-only. Enforced on every case lookup (404 outside the scope), searches, child lists, and through `CaseAccessApi.canView/canModify` (now for the current user) for documents. Teams from team membership plus the JWT `groups` claim (or `groups` of basic-mode users); the Keycloak realm got `Claims`/`Complaints` groups and a groups mapper. Supervisors see the intake queue, which the plan did not say: otherwise only admins could route new cases. `/sla/cases/{id}` is now for supervisors and admins (cases show their SLA to anyone who may see them). Errors: storage outages 503 with `Retry-After`, unhandled integrity violations 409 without database details. The SLA breach listener now lets failures through, so the event publication registry retries the escalation. Tests: visibility per role, groups claim, documents, concurrent assignments (one 200, one 409), storage outage. 178 tests pass (PostgreSQL and MinIO tests skipped without Docker). |
| 7 | ✅ Done | Profiles: `application.yml` plus `application-{local,dev,sit,uat,prod}.yml`; secrets only from environment variables (database credentials lost their defaults), all listed in `.env.example`; `EnvironmentSafetyCheck` refuses to start sit/uat/prod with the `local` profile, Basic demo users or an in-memory database. docker-compose runs the `dev` profile with MinIO for documents (bucket created at start-up). Generated module docs committed in `docs/modules` (refresh with `UPDATE_MODULE_DOCS=true`) and published by CI. `ModularityTest` checks all code. APPROACH.md and README rewritten for the modular structure; the README quick start was run against the app. 181 tests pass (PostgreSQL and MinIO tests skipped without Docker; they run in CI). |
