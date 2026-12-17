# BPRR Case Management Service

A Spring Boot service for managing cases (complaints, claims, investigations, service requests)
through their lifecycle: open → assign → work → resolve → close. It includes:

- SLA deadlines and automatic escalation
- tasks, parties and documents
- notifications and a full audit trail
- role-based security and reports

**Stack:** Java 25, Spring Boot 4.2, Spring Security (OAuth2/JWT, Keycloak), Spring Data JPA, Flyway,
PostgreSQL / H2, Micrometer + Prometheus, springdoc-openapi.

Design, features and roadmap: [docs/APPROACH.md](docs/APPROACH.md)

## Getting started

Requires **JDK 25**. Maven does not need to be installed, because the `./mvnw` wrapper is included.

### 1. Quick start: in-memory database, simple login (no Docker)

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Log in with HTTP Basic. Each password equals the username:

| User | Role |
|---|---|
| `alice`, `bob` | CASE_WORKER |
| `sam` | SUPERVISOR |
| `admin` | ADMIN |
| `victor` | VIEWER |

```bash
curl -u alice:alice -X POST localhost:8080/api/v1/cases -H 'Content-Type: application/json' \
  -d '{"title":"Charged twice","type":"COMPLAINT","priority":"HIGH"}'

curl -u sam:sam -X PATCH localhost:8080/api/v1/cases/1/assignment -H 'Content-Type: application/json' \
  -d '{"assignee":"bob"}'

curl -u bob:bob localhost:8080/api/v1/notifications

curl -u alice:alice -F file=@invoice.pdf localhost:8080/api/v1/cases/1/documents

curl -u sam:sam localhost:8080/api/v1/reports/summary
```

### 2. Full stack: PostgreSQL, Keycloak, Mailpit, Prometheus

```bash
docker compose up --build
```

| URL | What |
|---|---|
| http://localhost:8080/swagger-ui.html | API documentation |
| http://localhost:8180 | Keycloak (admin / admin) |
| http://localhost:8025 | Mailpit: emails sent by the app |
| http://localhost:9090 | Prometheus |

Keycloak users (password = username): `alice`, `bob` (CASE_WORKER), `sam` (SUPERVISOR),
`ada` (ADMIN), `victor` (VIEWER). Get a token and call the API:

```bash
TOKEN=$(curl -s -d grant_type=password -d client_id=case-management-cli -d username=alice -d password=alice \
  http://localhost:8180/realms/case-management/protocol/openid-connect/token | jq -r .access_token)
```

```bash
curl -H "Authorization: Bearer $TOKEN" localhost:8080/api/v1/cases
```

The demo users and passwords are for local use only.

### Useful URLs

| URL | What |
|---|---|
| `/swagger-ui.html` | Interactive API documentation |
| `/actuator/health` | Health (`/liveness`, `/readiness` for Kubernetes) |
| `/actuator/prometheus` | Metrics |
| `/h2-console` | H2 console (`local` profile only; JDBC URL `jdbc:h2:mem:casemanagement`) |

### Run the tests

```bash
./mvnw verify
```

The PostgreSQL test uses Testcontainers and runs when Docker is available. It always runs in CI (GitHub Actions).
