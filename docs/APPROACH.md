# Case Management Service: Approach

This document explains how the case management application is designed and built:
the technology choices, the modular architecture, every feature area, and how it is configured,
tested and run. How the service got here, step by step, is in
[MODULAR_MONOLITH_PROPOSAL.md](MODULAR_MONOLITH_PROPOSAL.md).

## 1. Goal

A backend service that lets an organisation **open, assign, work, resolve and close cases**
(complaints, claims, investigations, service requests). Each case has:

- response and resolution deadlines (SLAs) counted in business hours, with escalation
- child cases, tasks, people involved, versioned documents and comments
- a full audit trail

Cases are routed to teams and people by rules. Users log in and see only the cases their role and
teams allow. People are notified when something needs their attention, and supervisors get
dashboards, workload figures and trends.

## 2. Technology choices

| Area | Choice | Why |
|---|---|---|
| Language | **Java 25** (LTS) | Latest long-term-support release: records, sealed interfaces, pattern-matching `switch`, virtual threads |
| Framework | **Spring Boot 4.2** | Current Spring Boot generation (Spring Framework 7, Spring Security 7, Jakarta EE 11) |
| Build | Maven multi-module, with the `./mvnw` wrapper | One Maven module per business module; nothing to install except a JDK |
| Architecture | **Modular monolith** with **Spring Modulith 2.2** | One deployable, clear module boundaries checked by a test, in-process events with an outbox |
| Database | **PostgreSQL** (production); **H2** in PostgreSQL mode (local runs and fast tests) | Postgres is a reliable default; H2 means the app runs with no setup |
| Schema | **Flyway** migrations, Hibernate `ddl-auto: validate` | Schema is versioned in Git; Hibernate never changes it silently |
| Persistence | Spring Data JPA (Hibernate 7), JPA Specifications | Plain CRUD from repositories; dynamic search without hand-written SQL |
| Security | **Spring Security**, OAuth2 resource server (JWT) with **Keycloak**; HTTP Basic for local runs | Standard token login with central user management; no passwords stored in the app |
| Documents | `DocumentStorageService`: local disk, **S3** or **MinIO** (AWS SDK v2) | Bytes kept out of the database; shared storage for several instances |
| Notifications | In-app notifications, optional HTML email (Spring Mail), templates and preferences | Works with no mail server; email is switched on by configuration |
| Events | Spring application events + Modulith **event publication registry** (JDBC) | Transactional outbox in our own database: no broker, failed listeners are retried |
| Scheduling | `@Scheduled` jobs with **ShedLock** | SLA monitor, email retries and event resubmission run on one instance at a time |
| API docs | springdoc-openapi 3 (Swagger UI) | API is browsable and testable at `/swagger-ui.html` |
| Errors | RFC 9457 `ProblemDetail` | One JSON error format for every client |
| Monitoring | Actuator, Micrometer, **Prometheus** | Health probes, JVM/HTTP metrics and business metrics |
| Logging | Correlation id per request; optional JSON (ECS) logs | Every log line of a request can be found from one id |
| Concurrency | Virtual threads | High concurrency for requests, `@Async` and `@Scheduled`, without reactive code |
| Testing | JUnit 5, MockMvc, Spring Security Test, **Testcontainers** | Fast H2 tests everywhere; real PostgreSQL in CI |
| Delivery | Docker multi-stage image, docker-compose stack, **GitHub Actions** CI | Same image locally and in production; every push is built and tested |

**Deliberate simplifications.** Request and response bodies are Java **records**, mapped by small
hand-written mappers, so there is no Lombok or MapStruct (decision D7).

## 3. Architecture

A **modular monolith**: one Spring Boot application, built from one Maven module per business
module. Each module owns its tables and exposes only an `api` package (interfaces, records and
events); everything else is internal. `ModularityTest` (Spring Modulith) fails the build if a module
uses another module's internals or if modules depend on each other in a cycle.

```mermaid
flowchart LR
    cases[Case Management] -->|SlaApi| sla[SLA Management]
    sla -. SlaBreachedEvent .-> cases
    documents[Document Management] -->|CaseAccessApi, CaseActivityApi| cases
    notifications[Notification] -. case, SLA and document events .-> cases
    notifications -. events .-> sla
    notifications -. events .-> documents
    notifications -->|CaseAccessApi| cases
    admin[Administration and Reporting] -->|CaseReportingApi| cases
    admin -->|SlaReportingApi| sla
```

Solid arrows are synchronous calls of the other module's API; dotted arrows are events. Every module
also uses the small **shared kernel** (`CaseId`, `CurrentUser`, audit base class, shared exceptions,
paging). The generated diagrams and module descriptions are in [docs/modules](modules/).

| Module | Maven module / package | Owns | Public API |
|---|---|---|---|
| Case Management | `modules/case-management` / `cases` | cases, child cases, categories, workflow rules, comments, tasks, parties, history, teams, routing | `CaseAccessApi`, `CaseActivityApi`, `CaseReportingApi`, `CaseEvent`s |
| SLA Management | `modules/sla-management` / `sla` | policies, business calendars, SLA clocks, breach and escalation history, monitor runs | `SlaApi`, `SlaReportingApi`, `SlaApproachingEvent`, `SlaBreachedEvent` |
| Document Management | `modules/document-management` / `documents` | documents, versions, access history | `DocumentApi`, `DocumentUploadedEvent`, `DocumentDeletedEvent` |
| Notification | `modules/notification` / `notifications` | notifications, templates, triggers, preferences, delivery history | none (only listens) |
| Administration and Reporting | `modules/case-admin` / `admin` | nothing | none (REST only) |
| Shared kernel | `modules/shared-kernel` / `shared` | nothing | shared types |
| Application | `application` / `platform` | event outbox and scheduler-lock tables | security, error handling, correlation id, metrics, configuration |

Inside a module the packages are layered: `api` (public), `application` (services, transactions),
`domain` (entities and rules), `infrastructure` (repositories, storage, mail) and `web` (REST).

```
modules/<module>/src/main/
├── java/com/bprr/casemanagement/<package>/{api,application,domain,infrastructure,web}
└── resources/db/migration/<package>/     the module's own Flyway scripts (timestamp versions)
application/src/main/
├── java/com/bprr/casemanagement/platform/{config,security,web,observability}
└── resources/
    ├── application.yml                   shared settings
    ├── application-{local,dev,sit,uat,prod}.yml
    └── db/migration/                     V1, V2 (before the modules existed)
ops/
├── keycloak/case-management-realm.json   realm, roles, groups and demo users for docker-compose
└── prometheus/prometheus.yml             scrape config
docs/modules/                             generated module diagrams (PlantUML / C4) and descriptions
.github/workflows/ci.yml                  build + all tests (PostgreSQL and MinIO via Testcontainers) + Docker build
```

**Design rules**

1. **Modules only meet through their `api`.** Synchronous calls go one way (no cycles); the other way
   is an event. No module reads another module's tables.
2. **Controllers are thin.** They validate input (`@Valid`) and delegate to a service.
3. **Services own business rules and transactions.** All writes go through a service.
4. **Entities are never returned by the API.** Responses are records, so the API contract and
   the database can change independently.
5. **Every change writes history**, in the same transaction as the change.
6. **Side effects happen after commit, reliably.** Events are stored in the outbox with the change;
   listeners run after commit and are retried until they succeed, so they are written to be idempotent.
7. **Time comes from an injected `Clock`**, so SLA logic is testable.
8. **Other systems integrate only through the REST API.** There is no message broker
   (no Kafka, RabbitMQ, JMS or similar). See [Integration with other systems](#integration-with-other-systems).
9. **The user comes from the security context.** `createdBy`/`updatedBy` and history are filled
   automatically with the logged-in username (`"system"` for scheduled jobs).

### Integration with other systems

The service talks to other systems **only through REST APIs**:

- **Inbound:** other services call this service's REST API (`/api/v1/...`), with an OAuth2 token
  like any other client. A service account in Keycloak with the right role is enough.
- **Outbound:** if this service ever needs data from, or needs to tell something to, another system,
  it calls that system's REST API (for example with Spring's `RestClient`).
- **No messaging:** events are **not** published to Kafka, RabbitMQ, JMS or any other broker.
  They are in-process Spring application events, stored in the service's own database
  (`event_publication`) until handled. Spring Modulith's externalization is switched off.
- A system that needs to know about changes polls the REST API, for example
  `GET /api/v1/cases?sort=updatedAt,desc` or `GET /api/v1/cases/{id}/history`.

## 4. Domain model

| Entity | Table | Purpose |
|---|---|---|
| `CaseFile` | `cases` | The case: number, title, type, category, status, priority, severity, assignee, team, due date, resolved/closed/escalated times |
| `CaseRelationship` | `case_relationships` | Parent/child link; a case has at most one parent |
| `CaseCategory` | `case_categories` | Configurable categories (code, name, active) |
| `CaseWorkflowRule` | `case_workflow` | Per case type: whether open children or tasks block resolving, whether a resolution comment is required |
| `CaseStatusHistory` | `case_status_history` | Every status change: from, to, comment, who, when |
| `CaseAssignment` | `case_assignments` | Every assignment: from, to, team, MANUAL / AUTOMATIC / REASSIGNMENT, reason |
| `Team`, `TeamMember` | `teams`, `team_members`, `team_member_skills` | Teams, their members, skills and availability |
| `RoutingRule` | `routing_rules` | Which team new cases go to, by type, category, severity, priority, with an optional required skill |
| `CaseTask` | `case_tasks` | Work items inside a case, with assignee, due date and status |
| `CaseParty` | `case_parties` | People and organisations involved: claimant, respondent, witness, representative |
| `Document` | `documents` | A case's document: name, status (ACTIVE / ARCHIVED / DELETED), current version |
| `DocumentVersion` | `document_versions` | One uploaded file: names, extension, MIME type, size, SHA-256, provider, object key |
| `DocumentAccess` | `document_access_history` | Who viewed or downloaded which version, when |
| `CaseComment` | `case_comments` | Comments (notes), either internal (staff-only) or external |
| `CaseHistory` | `case_history` | Append-only audit trail: event type, old and new value, comment, who, when |
| `Notification` | `notifications` | In-app message for one user, read or unread |

All entities extend `AuditableEntity` (`createdAt/By`, `updatedAt/By`). `CaseFile` and `CaseTask`
have a `@Version` column for **optimistic locking**: if two users save the same case at once,
the second save gets `409 Conflict` instead of silently overwriting the first.

> The entity is called `CaseFile`, not `Case`, because `CASE` is a reserved word in SQL and JPQL.

**Case number.** Cases get a human-readable number such as `CASE-2026-000001`, built from a
database sequence, so numbers stay unique across several running instances.

**Enums**

- `CaseType`: COMPLAINT, CLAIM, INVESTIGATION, SERVICE_REQUEST
- `CasePriority`: CRITICAL, HIGH, MEDIUM, LOW. SLA targets are configured in the SLA module
  (section 8a); the default policies keep CRITICAL 24 h, HIGH 3 days, MEDIUM 5 days, LOW 10 days
- `CaseSeverity`: LOW, MEDIUM, HIGH, CRITICAL (how bad it is; priority says how urgent)
- `CaseStatus`: NEW, ASSIGNED, IN_PROGRESS, PENDING, ESCALATED, RESOLVED, CLOSED, REOPENED.
  `PENDING` was called `PENDING_INFO`; the old name is still accepted in requests.
- `TaskStatus`: OPEN, IN_PROGRESS, DONE, CANCELLED
- `PartyRole`: CLAIMANT, RESPONDENT, WITNESS, REPRESENTATIVE, OTHER
- `CaseEventType` (history): CREATED, UPDATED, STATUS_CHANGED, ASSIGNED, REASSIGNED, NOTE_ADDED, ESCALATED,
  TASK_ADDED, TASK_UPDATED, PARTY_ADDED, PARTY_REMOVED, DOCUMENT_ADDED, DOCUMENT_REMOVED,
  PARENT_CHANGED, CHILD_ADDED, CHILD_REMOVED, TEAM_CHANGED

## 5. Case lifecycle (workflow)

```mermaid
stateDiagram-v2
    [*] --> NEW
    NEW --> ASSIGNED
    NEW --> ESCALATED
    NEW --> RESOLVED
    NEW --> CLOSED : duplicate / invalid
    ASSIGNED --> IN_PROGRESS
    ASSIGNED --> PENDING
    ASSIGNED --> ESCALATED
    ASSIGNED --> RESOLVED
    IN_PROGRESS --> PENDING
    IN_PROGRESS --> ESCALATED
    IN_PROGRESS --> RESOLVED
    PENDING --> IN_PROGRESS
    PENDING --> ESCALATED
    PENDING --> RESOLVED
    ESCALATED --> ASSIGNED
    ESCALATED --> IN_PROGRESS
    ESCALATED --> RESOLVED
    RESOLVED --> CLOSED
    RESOLVED --> REOPENED
    CLOSED --> REOPENED
    REOPENED --> ASSIGNED
    REOPENED --> IN_PROGRESS
    REOPENED --> ESCALATED
    REOPENED --> RESOLVED
```

- The allowed transitions live in one place, `CaseStatusTransitions` in the case module's domain.
  A disallowed move returns **409 Conflict**, and the response lists the statuses that are allowed.
- Each case response includes `allowedNextStatuses`, and `GET /cases/{id}/workflow` also shows
  the case type's rules and what blocks resolving (open tasks, unfinished child cases).
- **Assigning** a `NEW` or `REOPENED` case moves it to `ASSIGNED` automatically.
- **Escalating** by hand is for supervisors and admins; overdue cases are escalated automatically.
  An escalated case goes back to work through `ASSIGNED` or `IN_PROGRESS`.
- By default a case **cannot be resolved or closed while it has open tasks or unfinished child cases**.
  Both rules, and an optional "resolution comment required", are set per case type at
  `/case-workflows/{caseType}`.
- Moving to `RESOLVED` or `CLOSED` sets `resolvedAt` or `closedAt`. `REOPENED` clears both.
- Closed and resolved cases cannot be assigned or get new tasks; they must be reopened first.

**Child cases.** A case can have child cases (`POST /cases/{id}/children`, or link an existing case
with `PUT /cases/{id}/parent`). Cycles are refused, and hierarchies are at most
`app.cases.max-hierarchy-depth` levels deep (default 5).

**Teams and routing.** When a case is created without an assignee it is routed: the first
active routing rule that matches its type, category, severity and priority picks a team, and
within the team the available member with the required skill and the fewest open cases gets it
(ties go alphabetically). Giving a `teamId` instead routes within that team. If nothing matches,
the case stays unassigned. Every assignment is stored in `case_assignments`; reassigning needs a reason.

## 6. Security

**Login.** The service is an OAuth2 **resource server**: clients send an access token
(`Authorization: Bearer …`) issued by an identity provider. **Keycloak** is used locally
(docker-compose imports the realm), but any OIDC provider works. The app validates the token
signature, expiry and issuer, and stores no passwords.

- Roles are read from Keycloak's `realm_access.roles` claim, or from a plain `roles` claim
  (`app.security.roles-claim`) for other providers. The username is `preferred_username`,
  falling back to `sub` (`JwtRoleConverter`).
- For running without Keycloak, `app.security.mode=basic` switches to HTTP Basic with users from
  configuration. The `local` profile does this, with demo users alice/bob (CASE_WORKER),
  sam (SUPERVISOR), admin (ADMIN) and victor (VIEWER); each password equals the username.
  **Never use basic mode in production.**
- The API is stateless (no session), so CSRF protection is not needed and is disabled.

**Who may do what**

| Action | VIEWER | CASE_WORKER | SUPERVISOR | ADMIN |
|---|:-:|:-:|:-:|:-:|
| Read cases, tasks, parties, documents, notes, history | ✅ | ✅ | ✅ | ✅ |
| Create/update cases, change status, add notes, tasks, parties, documents | | ✅ | ✅ | ✅ |
| Assign or reassign a case, escalate by hand | | | ✅ | ✅ |
| Manage teams and their members | | | ✅ | ✅ |
| Manage categories, workflow rules and routing rules | | | | ✅ |
| A case's SLA (shown in the case itself) | ✅ | ✅ | ✅ | ✅ |
| `GET /sla/cases/{id}` | | | ✅ | ✅ |
| SLA policies, calendars, breaches, dashboard (read) | | | ✅ | ✅ |
| Change SLA policies and calendars, run the monitor | | | | ✅ |
| Delete parties and documents | | | ✅ | ✅ |
| Document access history | | | ✅ | ✅ |
| Reports and administration dashboards (`/reports`, `/admin`) | | | ✅ | ✅ |
| Own notifications and notification preferences | ✅ | ✅ | ✅ | ✅ |
| Notification templates, triggers, delivery history (read) | | | ✅ | ✅ |
| Change notification templates and triggers, retry emails | | | | ✅ |

Health, info, Prometheus metrics and Swagger are public. In production, keep `/actuator/prometheus`
reachable only from the internal network (for example with an ingress rule).

**Which cases each user sees** (decision D6; roles add up when a user has several):

| Role | Cases visible |
|---|---|
| ADMIN | every case |
| SUPERVISOR | their teams' cases, cases with no team yet (the intake queue), cases they are assigned to or opened |
| CASE_WORKER | cases assigned to them, opened by them, of their teams, or with a task assigned to them |
| VIEWER | their teams' cases, read-only |

- A user's **teams** are the active teams they are a member of (`/teams/{id}/members`), plus active
  teams named like one of their **groups**: the JWT `groups` claim (Keycloak group membership, full
  paths such as `/Claims` are reduced to `Claims`), or `groups` of a basic-mode user in
  `app.security.users`. The provided Keycloak realm has groups `Claims` and `Complaints`; create teams
  with those names to use them.
- A case outside the user's scope answers **404**, as if it did not exist; searches and child lists
  leave it out. Documents, history, tasks, parties and comments follow the case.
- Scheduled jobs and other work without a logged-in user see every case.
- Administration dashboards and reports are for supervisors and admins and cover all cases.

**Audit.** `createdBy`, `updatedBy` and every history entry record the logged-in username.

## 7. Tasks, parties and documents

- **Tasks** belong to a case, can be assigned to anyone, and have an optional due date.
  `PATCH /tasks/{id}` changes status and/or assignee. `DONE` and `CANCELLED` are final.
  `GET /api/v1/tasks/mine` lists the caller's open tasks, soonest due first.
- **Parties** record who is involved in a case (name, role, organisation, email, phone).
- **Documents** live in the Document Management module (`modules/document-management`, package
  `documents`). It asks the case module, through `CaseAccessApi`, whether the user may see or change
  the case, and records `DOCUMENT_ADDED` / `REMOVED` / `ARCHIVED` in the case history through
  `CaseActivityApi`.
  - **Upload** with `multipart/form-data` (field `file`). Uploading a file name the case already has
    (ignoring upper/lower case) adds a **version**; every version stays downloadable
    (`GET /documents/{id}/versions`, `GET /documents/{id}/download?version=n`).
  - **Validation:** the extension must be allowed (`app.documents.allowed-extensions`: pdf, images,
    txt/csv/eml, rtf, Office and OpenDocument formats by default), so must its MIME type, the file must
    not be empty or over `app.documents.max-size` (413), and its **first bytes must match the
    extension**: a renamed `.exe` or a script is refused. The stored MIME type comes from the extension,
    never from the browser.
  - **Archive** makes a document read-only (no new versions, still downloadable). **Delete** is a soft
    delete: the document disappears from lists and downloads, its files are kept for audit.
  - **Closed cases** are read-only: reopen the case to change its documents.
  - **Access history:** every view and download is recorded (`GET /documents/{id}/access-history`).
  - Metadata per version: original and stored name, extension, MIME type, size, SHA-256, storage
    provider, object key, uploader and time.
  - Downloads are always sent as attachments with `X-Content-Type-Options: nosniff`, so an uploaded
    file cannot run in a browser. File names are cleaned of path parts and unsafe characters.
  - If saving the metadata fails, the stored file is removed.
  - **Storage** (`app.storage.provider`): `local` (default, under `STORAGE_DIR`), `s3` (AWS SDK v2;
    credentials from the default chain unless keys are set) or `minio` (the same S3 client with
    `STORAGE_ENDPOINT` and path-style access). Use S3 or MinIO when running several instances.
  - Uploads notify the case assignee (`DOCUMENT_UPLOADED`).

## 8. Notifications and escalation

The Notification module (`modules/notification`, package `notifications`) only listens to the case
and SLA modules' events; it never reads their tables.

**Events and the outbox.** Modules publish in-process events (`CaseCreatedEvent`, `CaseAssignedEvent`,
`CaseReassignedEvent`, `CaseStatusChangedEvent`, `CaseEscalatedEvent`, `CaseResolvedEvent`,
`CaseClosedEvent`, `TaskAssignedEvent`, `SlaApproachingEvent`, `SlaBreachedEvent`). Spring Modulith's
**event publication registry** stores each event for a transactional listener in `event_publication`,
in the same transaction as the change, and deletes it when the listener succeeds: a transactional
outbox in our own database, with **no broker**. A listener that fails leaves its event there; after
5 minutes `EventPublicationResubmitter` (ShedLock) hands it to the listener again, and Modulith's
staleness check also recovers events whose listener never finished (for example after a crash).

**Listeners** run after commit, in their own transaction, on the module's own thread pool
(`notificationExecutor`, `app.notifications.executor.*`), so a slow mail server never holds up
requests or other background work.

**Who is notified** is set per notification type by an administrator (`/notification-triggers`):
on or off, recipient rules (`ASSIGNEE`, `PREVIOUS_ASSIGNEE`, `ESCALATION_CONTACTS` =
`app.escalation.notify-users`, `LEVEL_USERS` = users named on the SLA escalation level) and named
users. Defaults:

| Type | Default recipients |
|---|---|
| `CASE_CREATED` | off |
| `CASE_ASSIGNED`, `TASK_ASSIGNED` | the new assignee |
| `CASE_REASSIGNED` | the new and the previous assignee |
| `STATUS_CHANGED` | the case assignee (moves to ASSIGNED, ESCALATED, RESOLVED and CLOSED have their own types) |
| `CASE_ESCALATED` | the assignee and the escalation contacts |
| `CASE_RESOLVED`, `CASE_CLOSED` | the assignee |
| `SLA_APPROACHING` | the assignee and the level's users |
| `SLA_BREACHED` | the level's users, plus the assignee when the case is not escalated |

Nobody is notified about their own action.

- **Preferences:** each user can turn any type off per channel (`GET`/`PUT /notifications/preferences`).
  Everything is on by default.
- **Templates** (`/notification-templates`): per type, channel and language, with `{{placeholders}}`
  such as `{{caseNumber}}`, `{{actor}}`, `{{assignee}}`, `{{reason}}`, `{{caseUrl}}`. Email bodies
  are HTML and every value is escaped. Defaults in English are seeded; admins can change them.
- **In-app:** saved in `notifications`. Users only ever see their own.
- **Email (optional):** set `EMAIL_NOTIFICATIONS=true` and `SPRING_MAIL_HOST`. A username without `@`
  is mailed at `username@MAIL_USER_DOMAIN`. docker-compose includes **Mailpit** to see the emails.
- **Delivery history** (`notification_delivery_history`, `/notification-deliveries`): one row per
  event, recipient and channel, with status `PENDING`, `SENT`, `FAILED` or `GAVE_UP`, attempts and the
  last error. The unique key `(event, recipient, channel)` means an event handled twice is delivered
  once. Emails are sent right after the commit; a failure is retried with exponential backoff
  (1 min, 2, 4… at most 1 h, 5 attempts in all, `app.notifications.retry.*`) and an admin can retry by hand.

**Escalation** is driven by the SLA module (next section): when a resolution deadline is missed,
the case moves to `ESCALATED` and `CaseEscalatedEvent` notifies the people above.
Overdue cases can be listed with `GET /api/v1/cases?overdue=true`.

## 8a. SLA management

The SLA module (`modules/sla-management`, package `sla`) owns time. The case module calls its
`SlaApi` when a case is created, reclassified or changes status; the SLA module never calls the
case module back. It publishes `SlaApproachingEvent` and `SlaBreachedEvent`, and the case module
escalates the case when the escalation level asks for it.

- **Policies** (`/sla/policies`) match on case type, priority, category and severity; an empty
  criterion matches anything. The policy with the most criteria wins; on a tie the oldest one.
  Each policy has a **resolution** target, an optional **response** target (until someone starts
  working the case), the case statuses that **pause** the clocks (default `PENDING`), a business
  calendar and an **escalation ladder**.
- **Default policies** (one per priority, 24×7): resolution CRITICAL 24 h, HIGH 3 days, MEDIUM
  5 days, LOW 10 days (as before); response 1 h, 4 h, 8 h, 24 h. Ladder: resolution level 1 at 80%
  (warning), level 2 at 100% (breach, escalate the case); response level 1 at 100% (breach, no
  escalation).
- **Business calendars** (`/sla/calendars`): working hours per weekday, a time zone and holidays.
  SLA time is counted in working time only. For example, with 09:00–17:00 office hours, 8 working
  hours from Friday 16:00 end on Monday 16:00. A sample "Business hours (UTC)" calendar is included.
- **Clocks** (`sla_tracking`): one per case and kind. Moving the case to `IN_PROGRESS` or `PENDING`
  meets the response SLA; `RESOLVED` or `CLOSED` stops both; `REOPENED` starts the resolution clock
  again. While paused, the working time left is kept and the deadline moves on resume. Changing the
  case's type, priority, severity or category picks the policy again and recomputes the deadlines
  from the case's start.
- **Monitor:** `SlaMonitorJob` runs every 5 minutes (`app.sla.monitor.cron`; every minute in the
  `local` profile). **ShedLock** makes sure only one instance runs it. For each running clock it
  raises every level whose threshold has been crossed. The level, the history row and the event
  commit together per clock, so each level fires **exactly once**. Every run is recorded in
  `sla_monitoring_runs`; breaches and escalations in `sla_breach_history` and
  `sla_escalation_history`.
- **Case view:** cases now include an `sla` object with both clocks (state, deadline, remaining
  working time, level). `dueAt` stays and is empty while the clock is paused.
- **No policy matches** (for example all are deactivated): the case gets no SLA and no `dueAt`.

## 9. Administration and reporting

The Case Administration module (`modules/case-admin`, package `admin`) owns **no tables**. It calls
`CaseReportingApi` (case module) and `SlaReportingApi` (SLA module); each runs plain aggregate queries
on its own tables and returns records. Supervisors and admins only.

**Filters** (all optional, on every `/admin` endpoint): `from`, `to` (ISO instants: the period cases
were opened in, or the trend period), `status`, `priority`, `severity`, `type`, `category`,
`assignee`, `teamId`, `openOnly`. SLA figures honour the period, `type`, `priority`, `severity` and
`category`: each SLA clock keeps a copy of those case attributes. Status, assignee and team do not
apply to SLA figures, because the SLA module does not know them.

| Endpoint | What it returns |
|---|---|
| `GET /admin/dashboard` | case overview, cases by status, open cases by priority, SLA summary, deadlines in the next 24 h, busiest users, team workload |
| `GET /admin/cases/status-summary` | cases per status |
| `GET /admin/cases/priority-summary` | cases per priority (all and open) and per severity |
| `GET /admin/cases/breakdown` | cases per type and per category |
| `GET /admin/sla/summary` | per SLA kind: met, met on time, compliance %, average hours to meet (minus pauses), breaches in the period; running, paused, breached and approaching clocks now; upcoming deadlines |
| `GET /admin/users/workload` | per user: open, overdue and escalated cases, open tasks; unassigned open cases |
| `GET /admin/teams/workload` | per team: open, unassigned, overdue and escalated cases |
| `GET /admin/reports/case-trends?interval=DAY\|WEEK\|MONTH` | cases opened, resolved and closed per period (default: last 30 days; at most 3 years) |
| `GET /admin/reports/sla-breaches?interval=…` | missed deadlines per period, response and resolution |

Trends: the modules return per-day counts (UTC days, grouped in the database), and the admin module
groups them into weeks (Monday to Sunday) or months and fills periods without data with zeros.
Averages (resolution time, time to meet an SLA) are computed in Java, because date arithmetic is not
portable in JPQL; for very large volumes, move them to native queries or a reporting table.

The original `GET /reports/summary` and `GET /reports/workload` are kept with the same response,
now built on the same APIs.

## 10. Observability and production readiness

- **Health:** `/actuator/health`, plus Kubernetes probes `/actuator/health/liveness` and `/readiness`.
  The Docker image has a `HEALTHCHECK` on readiness.
- **Metrics:** `/actuator/prometheus` exports JVM, HTTP, database pool metrics and business counters:
  - `cases_opened_total{priority}`
  - `cases_status_changes_total{to}`
  - `cases_escalated_total`
  - `sla_breaches_total{kind}`
  - `notifications_delivery_total{channel,status}`

  (The first is named *opened*, not *created*, because Prometheus reserves the `_created` suffix.)
  docker-compose includes **Prometheus** scraping the app.
- **Correlation id:** every request gets an `X-Correlation-Id`, taken from the caller if well-formed
  or generated otherwise. It is returned in the response and added to every log line of that
  request, as `[id]` in plain logs and a field in JSON logs.
- **Structured logs:** set `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` for JSON logs (on in docker-compose).
- **Graceful shutdown:** in-flight requests finish before the app stops.
- **CI:** `.github/workflows/ci.yml` runs on every push to `main` and every pull request.
  - It builds with JDK 25 and runs all tests, including the PostgreSQL Testcontainers test.
  - It checks that the Docker image builds.
- **Container:** multi-stage build on Eclipse Temurin 25. It runs as a non-root user and uses
  `MaxRAMPercentage=75`; with local document storage, documents live in a volume.
- **Several instances:** scheduled jobs use ShedLock, events use the database outbox, and documents
  go to S3 or MinIO, so the service can run behind a load balancer.

## 11. REST API

Base path `/api/v1`. Full interactive documentation is at `/swagger-ui.html`.

| Method | Path | Description |
|---|---|---|
| POST | `/cases` | Open a case: assigned directly, routed within a `teamId`, or routed by the rules |
| GET | `/cases` | Search: `status`, `priority`, `severity`, `type`, `category`, `teamId`, `assignee`, `q` (text), `overdue`, `page`, `size`, `sort` |
| GET | `/cases/{id}` | Case details |
| GET | `/cases/by-number/{caseNumber}` | Look up by case number |
| PUT | `/cases/{id}` | Update title, description, type, priority, severity, category |
| POST (or PATCH) | `/cases/{id}/status` | Change status (checked against the workflow) |
| GET | `/cases/{id}/workflow` | Allowed next statuses, the type's rules, open tasks and child cases, status history |
| GET | `/cases/{id}/status-history` | Every status change |
| POST | `/cases/{id}/assign` | Assign to a user, or route (no assignee) |
| POST | `/cases/{id}/reassign` | Give to someone else; `reason` required |
| PATCH | `/cases/{id}/assignment` | Assign or reassign (kept for existing clients) |
| GET | `/cases/{id}/assignments` | Every assignment |
| POST, GET | `/cases/{id}/children` | Open a child case / list the children |
| PUT, DELETE | `/cases/{id}/parent` | Link to a parent / detach |
| POST, GET | `/cases/{id}/comments` (or `/notes`) | Add / list comments |
| GET | `/cases/{id}/history` | Audit trail |
| POST, GET | `/cases/{id}/tasks` | Add / list tasks |
| PATCH | `/cases/{id}/tasks/{taskId}` | Change task status and/or assignee |
| GET | `/tasks/mine` | My open tasks |
| POST, GET | `/cases/{id}/parties` | Add / list parties |
| DELETE | `/cases/{id}/parties/{partyId}` | Remove a party |
| POST, GET | `/cases/{id}/documents` | Upload (multipart `file`; same name = new version) / list documents |
| GET | `/documents/{id}` | Document details (recorded as a view) |
| GET | `/documents/{id}/download` | Download the current version, or `?version=n` |
| GET, POST | `/documents/{id}/versions` | List versions / upload a new version |
| POST | `/documents/{id}/archive` | Make read-only |
| DELETE | `/documents/{id}` | Soft delete |
| GET | `/documents/{id}/access-history` | Views and downloads |
| GET, DELETE | `/cases/{id}/documents/{docId}/content`, `/cases/{id}/documents/{docId}` | Old download and delete routes (kept) |
| GET | `/notifications` | My notifications (`unreadOnly`, paging) |
| GET | `/notifications/{id}` | One of my notifications |
| GET | `/notifications/unread-count` | My unread count |
| PUT (or PATCH) | `/notifications/{id}/read` | Mark one as read |
| PUT (or POST) | `/notifications/read-all` | Mark all as read |
| GET, PUT | `/notifications/preferences` | Which types I receive per channel |
| GET, PUT | `/notification-templates`, `/notification-templates/{type}/{channel}/{language}` | Templates |
| GET, PUT | `/notification-triggers`, `/notification-triggers/{type}` | On/off and recipients per type |
| GET, POST | `/notification-deliveries`, `/notification-deliveries/{id}/retry` | Delivery history / retry an email |
| GET | `/admin/dashboard`, `/admin/cases/status-summary`, `/admin/cases/priority-summary`, `/admin/cases/breakdown` | Dashboard and case summaries (common filters, section 9) |
| GET | `/admin/sla/summary`, `/admin/users/workload`, `/admin/teams/workload` | SLA figures and workload |
| GET | `/admin/reports/case-trends`, `/admin/reports/sla-breaches` | Trends per day, week or month |
| GET | `/reports/summary`, `/reports/workload` | Original dashboard summary and workload (kept) |
| GET, POST, PUT | `/case-categories`, `/case-categories/{code}` | Categories |
| GET, PUT | `/case-workflows`, `/case-workflows/{caseType}` | Workflow rules per case type |
| GET, POST, PUT | `/teams`, `/teams/{id}` | Teams |
| PUT, DELETE | `/teams/{id}/members/{username}` | Add or change a member (skills, availability) / remove |
| GET, POST, PUT, DELETE | `/routing-rules`, `/routing-rules/{id}` | Routing rules |
| GET | `/sla/cases/{caseId}` | A case's response and resolution SLA (supervisors and admins; others see it in the case) |
| GET, POST, PUT, DELETE | `/sla/policies`, `/sla/policies/{id}` | SLA policies (delete only when unused) |
| GET, POST, PUT | `/sla/calendars`, `/sla/calendars/{id}` | Business calendars |
| GET | `/sla/breaches`, `/sla/escalations` | Missed deadlines and levels reached (`caseId`, `from`, `to`, paging) |
| GET | `/sla/dashboard?days=30` | Running, paused, approaching, breached clocks; compliance |
| GET, POST | `/sla/monitoring-runs` | Recent monitor runs / run it now (admin) |

**Error format.** All errors use `application/problem+json`:

| Situation | Status |
|---|---|
| Not logged in / invalid token | 401 |
| Role not allowed (including manual escalation by a case worker) | 403 |
| Invalid request body | 400, with an `errors` map of field → message |
| Not found (or not yours, for notifications) | 404 |
| Disallowed status transition | 409, with `currentStatus`, `requestedStatus`, `allowedStatuses` |
| Business rule broken (open tasks or child cases, cycle, unknown category, closed case, empty file…) | 409 |
| Concurrent update (optimistic lock), e.g. two simultaneous assignments: one wins | 409 |
| Database rule broken that the services did not catch (e.g. a duplicate) | 409 "Data conflict", without database details |
| Case not visible to the user | 404 |
| Document storage (disk, S3, MinIO) unavailable | 503 with `Retry-After: 30` |
| Upload too large | 413 |

## 12. Configuration

**Profiles.** `application.yml` holds the shared settings; each environment adds a file:

| Profile | For | What it changes |
|---|---|---|
| `local` | a developer machine | in-memory H2, HTTP Basic demo users (with groups), SLA check every minute, H2 console |
| `dev` | the shared development environment and docker-compose | debug logging for the service, SLA check every minute |
| `sit` | system integration testing | JSON logs, health details for authorised users, MinIO storage by default |
| `uat` | user acceptance testing | like sit, S3 storage by default |
| `prod` | production | JSON logs, no API docs, no error details, bigger connection pool, forwarded headers, S3 storage by default |

- **Secrets only come from environment variables** (database password, storage keys, mail password);
  no configuration file holds one, and the database credentials have no defaults. Every variable is
  listed, without values, in [`.env.example`](../.env.example).
- **Safety check:** the app refuses to start in sit, uat or prod with the `local` profile, the Basic
  demo users or an in-memory database, and warns when documents are kept on local disk there.

**Settings**

| Setting | Default | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | none | `local`, `dev`, `sit`, `uat` or `prod` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_POOL_SIZE` | local PostgreSQL URL; no user or password | Database |
| `OAUTH2_ISSUER_URI` | `http://localhost:8180/realms/case-management` | Token issuer (Keycloak realm) |
| `app.security.mode` | `jwt` | `jwt` or `basic` (local only) |
| `STORAGE_PROVIDER` | `local` | `local`, `s3` or `minio` |
| `STORAGE_DIR` | `./data/documents` | Folder for the local provider |
| `STORAGE_BUCKET`, `STORAGE_REGION`, `STORAGE_ENDPOINT`, `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY`, `STORAGE_PATH_STYLE`, `STORAGE_CREATE_BUCKET` | bucket `case-documents`, `us-east-1` | S3 / MinIO settings |
| `MAX_UPLOAD_SIZE` | `20MB` | Upload limit (multipart and `app.documents.max-size`) |
| `app.documents.allowed-extensions`, `allowed-content-types` | common office, image and text formats | What may be uploaded |
| `EMAIL_NOTIFICATIONS`, `SPRING_MAIL_HOST`, `MAIL_FROM`, `MAIL_USER_DOMAIN` | off | Email notifications |
| `APP_BASE_URL` | `http://localhost:8080` | Base of the case links in emails |
| `app.notifications.executor.*` | 2–8 threads, queue 500 | The notification thread pool |
| `app.notifications.retry.*` | 5 attempts, 1 min doubling to 1 h | Email retries |
| `spring.modulith.events.*` | delete on completion, no externalization | Event publication registry (outbox) |
| `app.sla.monitor.enabled`, `app.sla.monitor.cron` | on, every 5 min | SLA monitor schedule |
| `app.events.resubmit.*` | on, every 5 min | Resubmission of failed event publications |
| `ESCALATION_NOTIFY_USERS` | none | Comma-separated users told about every case escalation |
| `LOGGING_STRUCTURED_FORMAT_CONSOLE` | plain text | `ecs` for JSON logs |

## 13. Testing strategy

| Level | Tests | What they cover |
|---|---|---|
| Module boundaries | `ModularityTest` | No cycles, no use of another module's internals; writes the module documentation |
| Unit | `CaseStatusTransitionsTest`, `CaseDomainServiceTest`, `WorkingCalendarTest`, `SlaTrackingTest`, `SlaPolicyTest`, `TemplateRendererTest`, `NotificationDeliveryTest`, `FileTypePolicyTest`, `FileNamesTest`, `StorageServicesTest`, `TrendIntervalTest`, `JwtRoleConverterTest`, `GroupsClaimTest`, `CaseMetricsTest`, `EnvironmentSafetyCheckTest`, `GlobalExceptionHandlerTest` | State machine, cycle and depth rules, routing choice, business-hour arithmetic (weekends, holidays, daylight saving), pause/resume, policy matching, template escaping, retry backoff, content sniffing, storage clients, trend buckets, token roles and groups, start-up safety |
| Integration (H2, shared context) | `CaseControllerIntegrationTest`, `CaseManagementModuleIntegrationTest`, `CaseTaskIntegrationTest`, `SlaIntegrationTest`, `NotificationAndEscalationIntegrationTest`, `NotificationModuleIntegrationTest`, `CaseDocumentIntegrationTest`, `DocumentModuleIntegrationTest`, `AdminReportingIntegrationTest`, `ReportIntegrationTest`, `SecurityIntegrationTest`, `CaseAccessIntegrationTest` | Full stack from HTTP to database: workflow, hierarchy, routing, SLA clocks and escalation (exactly once), outbox recovery after a failed listener, de-duplication, uploads and validation, reports, roles and case visibility, two simultaneous assignments (one 409) |
| Integration (own context) | `EmailDeliveryIntegrationTest`, `DocumentSizeLimitIntegrationTest`, `StorageOutageIntegrationTest` | Email sending, retries and give-up with a fake mail server; upload size limit; 503 on storage outage |
| Integration (Docker) | `PostgresIntegrationTest`, `MinioStorageIntegrationTest` (Testcontainers) | Migrations on real PostgreSQL; documents in real MinIO. Skipped without Docker; always run in CI |

Run everything with `./mvnw verify`.

## 14. Roadmap

| Phase | Scope | Status |
|---|---|---|
| 1–3 | Skeleton (Java 25, Spring Boot 4.2, Flyway, Docker), cases, SLA, workflow, assignment, notes, history | ✅ Done |
| 4–8 | Security (OAuth2/JWT, roles), tasks, parties, documents, notifications, escalation, reports, CI, metrics | ✅ Done |
| Refactoring 0–7 | Modular monolith: case, SLA, notification, document and administration modules; outbox; case-level access; profiles; MinIO | ✅ Done (see the [proposal](MODULAR_MONOLITH_PROPOSAL.md#progress)) |

**Possible next steps**

- Purge job for soft-deleted documents after a retention period, and virus scanning of uploads
- Supervisor dashboards scoped to the supervisor's teams
- Full-text search (PostgreSQL `tsvector` or Elasticsearch)
- Distributed tracing (Micrometer Tracing + OpenTelemetry)
- Templates in more languages, chosen per user

## 15. Running it

See the [README](../README.md#getting-started).
