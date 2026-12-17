# BPRR Case Management Service

A Spring Boot service for managing cases (complaints, claims, investigations, service requests)
through their lifecycle: open → assign → work → resolve → close, with SLA deadlines and a full audit trail.

- **Java 25**, **Spring Boot 4.2**, Spring Data JPA, Flyway, PostgreSQL / H2, springdoc-openapi
- Design and roadmap: [docs/APPROACH.md](docs/APPROACH.md)

## Getting started

Requires **JDK 25**. Maven does not need to be installed, because the `./mvnw` wrapper is included.

### Run with an in-memory database (no setup)

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

### Run with PostgreSQL

```bash
docker compose up --build
```

Or start only PostgreSQL with `docker compose up postgres`, then run `./mvnw spring-boot:run`.
The connection is set with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. The defaults match `docker-compose.yml`.

### Useful URLs

| URL | What |
|---|---|
| http://localhost:8080/swagger-ui.html | Interactive API documentation |
| http://localhost:8080/actuator/health | Health check |
| http://localhost:8080/h2-console | H2 console (`local` profile only; JDBC URL `jdbc:h2:mem:casemanagement`) |

### Run the tests

```bash
./mvnw verify
```

## Example

```bash
curl -X POST localhost:8080/api/v1/cases -H 'Content-Type: application/json' \
  -d '{"title":"Charged twice","type":"COMPLAINT","priority":"HIGH","assignee":"alice"}'

curl -X PATCH localhost:8080/api/v1/cases/1/status -H 'Content-Type: application/json' \
  -d '{"status":"IN_PROGRESS","comment":"Looking into it"}'

curl localhost:8080/api/v1/cases/1/history
```
