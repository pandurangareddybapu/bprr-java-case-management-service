# Case Management Service: Approach

This document explains how the case management application is designed and built,
what is already implemented, and how the remaining parts will be added.

## 1. Goal

A backend service that lets an organisation **open, assign, work, resolve and close cases**
(complaints, claims, investigations, service requests). Every change is recorded in an audit trail,
and every case has a deadline (SLA).

## 2. Technology choices

| Area | Choice | Why |
|---|---|---|
| Language | **Java 25** (LTS) | Latest long-term-support release: records, pattern-matching `switch`, virtual threads |
| Framework | **Spring Boot 4.2** | Current Spring Boot generation, built on Spring Framework 7 and Jakarta EE 11, supports Java 25 |
| Build | Maven (with `./mvnw` wrapper) | No local Maven install needed; widely used in Java teams |
| Database | **PostgreSQL** (production), **H2** in PostgreSQL mode (local runs and tests) | Postgres is a reliable default; H2 means the app runs with no setup |
| Schema | **Flyway** migrations, Hibernate `ddl-auto: validate` | The schema is versioned in Git; Hibernate never changes it silently |
| Persistence | Spring Data JPA (Hibernate 7) + JPA Specifications | Plain CRUD from repositories; dynamic search without hand-written SQL |
| API docs | springdoc-openapi 3 (Swagger UI) | API is browsable and testable at `/swagger-ui.html` |
| Errors | RFC 9457 `ProblemDetail` | One standard JSON error format for every client |
| Operations | Spring Boot Actuator | Health, info and metrics endpoints for monitoring |
| Concurrency | Virtual threads (`spring.threads.virtual.enabled`) | High request concurrency without a reactive programming model |
| Packaging | Docker multi-stage build + docker-compose | Same artifact runs locally and in any container platform |

**Deliberate simplifications.** DTOs are Java **records**, and entities are mapped to them in a small
hand-written `CaseMapper`. This avoids Lombok and MapStruct. Both can be added later if the model grows.

## 3. Architecture

A layered architecture. Each layer depends only on the layer below it:

```
HTTP ─► Controller ─► Service ─► Repository ─► Database
          │  DTOs        │  workflow rules, SLA, audit
          ▼              ▼
   GlobalExceptionHandler  CaseWorkflow (state machine)
```

```
src/main/java/com/bprr/casemanagement
├── CaseManagementApplication.java
├── config/       JpaConfig (auditing, Clock), OpenApiConfig
├── controller/   CaseController: REST endpoints under /api/v1/cases
├── domain/       JPA entities (CaseFile, CaseNote, CaseHistory) and enums
├── dto/          Request/response records (entities never leave the service layer)
├── exception/    Custom exceptions and GlobalExceptionHandler (ProblemDetail)
├── mapper/       CaseMapper: entity → DTO
├── repository/   Spring Data repositories and CaseSpecifications (search)
├── service/      CaseService: business rules and transactions
└── workflow/     CaseWorkflow: allowed status transitions
src/main/resources
├── application.yml                     config (PostgreSQL by default, `local` profile = H2)
└── db/migration/V1__create_case_tables.sql
```

**Design rules**

1. **Controllers are thin.** They validate input (`@Valid`) and delegate to the service.
2. **The service owns business rules and transactions.** All writes go through `CaseService`.
3. **Entities are never returned by the API.** Responses are records, so the API contract
   can change independently of the database model.
4. **Every state change writes history.** The service records a `CaseHistory` row for each change,
   in the same transaction as the change itself.
5. **Time comes from an injected `Clock`.** This keeps SLA and overdue logic testable.

## 4. Domain model

| Entity | Table | Purpose |
|---|---|---|
| `CaseFile` | `cases` | The case itself: number, title, type, status, priority, assignee, due date |
| `CaseNote` | `case_notes` | Notes on a case, either internal (staff-only) or external |
| `CaseHistory` | `case_history` | Append-only audit trail: event type, old and new value, comment |

All entities extend `AuditableEntity`, which fills `createdAt/By` and `updatedAt/By` automatically.
`CaseFile` has a `@Version` column for **optimistic locking**: if two users save the same case at
once, the second save gets `409 Conflict` instead of silently overwriting the first.

> The entity is called `CaseFile`, not `Case`, because `CASE` is a reserved word in SQL and JPQL.

**Case number.** Cases get a human-readable number such as `CASE-2026-000001`. It is built from
a database sequence, so numbers stay unique even when several instances of the service run.

**Enums**

- `CaseType`: COMPLAINT, CLAIM, INVESTIGATION, SERVICE_REQUEST
- `CasePriority` carries the SLA: CRITICAL 24 h, HIGH 3 days, MEDIUM 5 days, LOW 10 days
- `CaseStatus`: NEW, ASSIGNED, IN_PROGRESS, PENDING_INFO, RESOLVED, CLOSED, REOPENED

## 5. Case lifecycle (workflow)

```mermaid
stateDiagram-v2
    [*] --> NEW
    NEW --> ASSIGNED
    NEW --> RESOLVED
    NEW --> CLOSED : duplicate / invalid
    ASSIGNED --> IN_PROGRESS
    ASSIGNED --> RESOLVED
    IN_PROGRESS --> PENDING_INFO
    PENDING_INFO --> IN_PROGRESS
    IN_PROGRESS --> RESOLVED
    PENDING_INFO --> RESOLVED
    RESOLVED --> CLOSED
    RESOLVED --> REOPENED
    CLOSED --> REOPENED
    REOPENED --> ASSIGNED
    REOPENED --> IN_PROGRESS
    REOPENED --> RESOLVED
```

- The allowed transitions are kept in one place, `CaseWorkflow`, as an `EnumMap`.
  A disallowed move returns **409 Conflict**. The response lists the statuses that are allowed.
- Each case response includes `allowedNextStatuses`, so a UI can show only valid actions.
- **Assigning** a `NEW` or `REOPENED` case moves it to `ASSIGNED` automatically.
- Moving to `RESOLVED` or `CLOSED` sets `resolvedAt` or `closedAt`. `REOPENED` clears both.
- Closed and resolved cases cannot be assigned; they must be reopened first.

A plain `EnumMap` is enough for this lifecycle. Spring State Machine is worth adopting only if
workflows become configurable per case type.

## 6. SLA and overdue cases

- `dueAt = createdAt + priority.sla()`, calculated when the case is created.
- When the priority changes, `dueAt` is recalculated from the original creation time.
- A case is **overdue** when it is still open and `dueAt` is in the past. This shows in each
  response (`overdue: true`) and can be used as a search filter (`?overdue=true`).

## 7. REST API

Base path: `/api/v1/cases`. Full interactive documentation is at `/swagger-ui.html`.

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/cases` | Open a case (optionally already assigned) |
| GET | `/api/v1/cases` | Search: `status`, `priority`, `type`, `assignee`, `q` (text), `overdue`, `page`, `size`, `sort` |
| GET | `/api/v1/cases/{id}` | Case details |
| GET | `/api/v1/cases/by-number/{caseNumber}` | Look up by case number |
| PUT | `/api/v1/cases/{id}` | Update title, description, type, priority |
| PATCH | `/api/v1/cases/{id}/status` | Change status (checked against the workflow) |
| PATCH | `/api/v1/cases/{id}/assignment` | Assign to a user |
| POST | `/api/v1/cases/{id}/notes` | Add a note |
| GET | `/api/v1/cases/{id}/notes` | List notes |
| GET | `/api/v1/cases/{id}/history` | Audit trail |

**Error format.** All errors use `application/problem+json`:

| Situation | Status |
|---|---|
| Invalid request body | 400, with an `errors` map of field → message |
| Case not found | 404 |
| Disallowed status transition | 409, with `currentStatus`, `requestedStatus`, `allowedStatuses` |
| Business rule broken (e.g. assigning a closed case) | 409 |
| Concurrent update (optimistic lock) | 409 |

## 8. Testing strategy

| Level | Tool | What it covers |
|---|---|---|
| Unit | JUnit 5 + AssertJ (`CaseWorkflowTest`) | Every allowed and disallowed status transition |
| Integration | `@SpringBootTest` + MockMvc on H2 (`CaseControllerIntegrationTest`) | Full stack from HTTP to database, including Flyway migrations, validation, errors, search, history |
| Next | Testcontainers with PostgreSQL | Run the same integration tests against real PostgreSQL in CI |

Run with `./mvnw verify`.

## 9. Roadmap

| Phase | Scope | Status |
|---|---|---|
| 1 | Project skeleton, Java 25, Spring Boot 4.2, Flyway, Docker | ✅ Done |
| 2 | Case CRUD, case numbers, SLA, search with paging | ✅ Done |
| 3 | Status workflow, assignment, notes, audit history, error handling | ✅ Done |
| 4 | **Security**: Spring Security + OAuth2/JWT (e.g. Keycloak), roles `ADMIN`, `SUPERVISOR`, `CASE_WORKER`, `VIEWER`; replace the `"system"` auditor with the logged-in user | Planned |
| 5 | **Tasks** within a case, **parties/contacts**, **document attachments** (S3/MinIO; metadata in DB) | Planned |
| 6 | **Notifications and escalation**: domain events (`CaseAssigned`, `StatusChanged`), `@Scheduled` job for SLA breaches, email via Spring Mail | Planned |
| 7 | **Reporting**: dashboard endpoint (counts by status, SLA breaches, workload per user) | Planned |
| 8 | **Production readiness**: Testcontainers, CI pipeline (GitHub Actions), Prometheus metrics, structured logging with correlation IDs | Planned |

## 10. Running it

See the [README](../README.md#getting-started).
