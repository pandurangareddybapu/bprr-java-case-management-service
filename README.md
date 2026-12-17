# BPRR Case Management Service

A Spring Boot service for managing cases (complaints, claims, investigations, service requests)
through their lifecycle: open → assign → work → resolve → close. It includes:

- child cases, categories, severity, teams and rule-based routing
- response and resolution SLAs in business hours, with escalation
- tasks, parties, versioned documents (local disk, S3 or MinIO) and comments
- in-app and email notifications with templates and preferences, and a full audit trail
- role- and team-based access to cases, dashboards, workload and trends

**Stack:** Java 25, Spring Boot 4.2, Spring Modulith 2.2, Spring Security (OAuth2/JWT, Keycloak),
Spring Data JPA, Flyway, PostgreSQL / H2, AWS SDK v2 (S3 / MinIO), ShedLock, Micrometer + Prometheus,
springdoc-openapi.

**Docs:** design and features in [docs/APPROACH.md](docs/APPROACH.md); the modular-monolith plan and
how each step was done in [docs/MODULAR_MONOLITH_PROPOSAL.md](docs/MODULAR_MONOLITH_PROPOSAL.md);
generated module diagrams in [docs/modules](docs/modules/).

Other systems integrate with this service only through its REST API: there is no message broker.

## Project layout

A **modular monolith**: a Maven multi-module build producing **one** executable Spring Boot JAR.

| Maven module | Contents |
|---|---|
| `modules/shared-kernel` | Small set of shared types (`CaseId`, `CurrentUser`, audit base class, shared exceptions, paging) |
| `modules/case-management` | Cases, child cases, categories, workflow, tasks, parties, comments, history, teams, routing |
| `modules/sla-management` | SLA policies, business calendars, SLA clocks, monitor and escalation |
| `modules/notification` | In-app and email notifications, templates, triggers, preferences, delivery history |
| `modules/document-management` | Documents, versions, validation, storage (local / S3 / MinIO), access history |
| `modules/case-admin` | Dashboards, summaries, workload and trends (owns no tables) |
| `application` | The Spring Boot application: security, error handling, outbox, configuration profiles |

Modules only use each other's `api` package. `ModularityTest` (Spring Modulith) fails the build if a
module uses another module's internals or if modules depend on each other in a cycle.

## Getting started

Requires **JDK 25**. Maven does not need to be installed, because the `./mvnw` wrapper is included.

### 1. Quick start: in-memory database, simple login (no Docker)

```bash
./mvnw -pl application -am spring-boot:run -Dspring-boot.run.profiles=local
```

Log in with HTTP Basic. Each password equals the username:

| User | Role | Groups (team names) |
|---|---|---|
| `alice` | CASE_WORKER | Claims |
| `bob` | CASE_WORKER | Complaints |
| `sam` | SUPERVISOR | Claims, Complaints |
| `admin` | ADMIN | |
| `victor` | VIEWER | Claims |

Users see the cases of their teams; groups count as teams when a team has the same name. Create the
two teams once:

```bash
curl -u admin:admin -X POST localhost:8080/api/v1/teams -H 'Content-Type: application/json' -d '{"name":"Claims"}'
```

```bash
curl -u admin:admin -X POST localhost:8080/api/v1/teams -H 'Content-Type: application/json' -d '{"name":"Complaints"}'
```

Then try it:

```bash
curl -u alice:alice -X POST localhost:8080/api/v1/cases -H 'Content-Type: application/json' \
  -d '{"title":"Charged twice","type":"COMPLAINT","priority":"HIGH","teamId":1}'
```

```bash
curl -u sam:sam -X POST localhost:8080/api/v1/cases/1/assign -H 'Content-Type: application/json' \
  -d '{"assignee":"alice"}'
```

```bash
curl -u alice:alice -F file=@invoice.pdf localhost:8080/api/v1/cases/1/documents
```

```bash
curl -u alice:alice localhost:8080/api/v1/notifications
```

```bash
curl -u sam:sam localhost:8080/api/v1/admin/dashboard
```

### 2. Full stack: PostgreSQL, Keycloak, MinIO, Mailpit, Prometheus

```bash
docker compose up --build
```

The app runs with the `dev` profile and keeps documents in MinIO.

| URL | What |
|---|---|
| http://localhost:8080/swagger-ui.html | API documentation |
| http://localhost:8180 | Keycloak (admin / admin) |
| http://localhost:9001 | MinIO console (minioadmin / minioadmin) |
| http://localhost:8025 | Mailpit: emails sent by the app |
| http://localhost:9090 | Prometheus |

Keycloak users (password = username): `alice` (CASE_WORKER, group Claims), `bob` (CASE_WORKER,
Complaints), `sam` (SUPERVISOR, both), `ada` (ADMIN), `victor` (VIEWER, Claims). Create the
`Claims` and `Complaints` teams as above (as `ada`) so the groups take effect. Get a token and call
the API:

```bash
TOKEN=$(curl -s -d grant_type=password -d client_id=case-management-cli -d username=alice -d password=alice \
  http://localhost:8180/realms/case-management/protocol/openid-connect/token | jq -r .access_token)
```

```bash
curl -H "Authorization: Bearer $TOKEN" localhost:8080/api/v1/cases
```

The demo users and passwords are for local use only.

### 3. Other environments

Set `SPRING_PROFILES_ACTIVE` to `dev`, `sit`, `uat` or `prod`, and pass the settings as environment
variables: [`.env.example`](.env.example) lists them all. Secrets only come from environment
variables. The app refuses to start in sit, uat or prod with the demo logins or an in-memory database.
See [Configuration](docs/APPROACH.md#12-configuration).

### Useful URLs

| URL | What |
|---|---|
| `/swagger-ui.html` | Interactive API documentation (off in `prod`) |
| `/actuator/health` | Health (`/liveness`, `/readiness` for Kubernetes) |
| `/actuator/prometheus` | Metrics |
| `/h2-console` | H2 console (`local` profile only; JDBC URL `jdbc:h2:mem:casemanagement`) |

### Run the tests

```bash
./mvnw verify
```

The PostgreSQL and MinIO tests use Testcontainers and run when Docker is available. They always run
in CI (GitHub Actions).

### Refresh the module documentation

```bash
UPDATE_MODULE_DOCS=true ./mvnw -pl application -am verify -Dtest=ModularityTest -Dsurefire.failIfNoSpecifiedTests=false
```

### Build the executable JAR

```bash
./mvnw package -DskipTests
```

```bash
java -jar application/target/case-management-service-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
```
