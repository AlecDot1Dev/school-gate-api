# School Gate API

[![CI](https://github.com/AlecDot1Dev/school-gate-api/actions/workflows/ci.yml/badge.svg)](https://github.com/AlecDot1Dev/school-gate-api/actions/workflows/ci.yml)

A **Java 25 / Spring Boot 4** REST backend for school attendance. A guard scans a student's QR ID card at the gate; the API decides whether the student is **on time, late, leaving, or scanning twice**, records it, and produces the **daily attendance report**.

It is a rebuild of the backend of **School Gate**, an attendance app I built myself (Next.js + Supabase), running on a demo school with made-up data. In the original, the attendance rules lived in a PostgreSQL stored procedure. Here they live in a **layered, unit-tested Java service**, with a transactional write path, an AOP audit log, JWT security, a Spring Batch CSV import, an integration with an outside school information system, and integration tests against a real PostgreSQL.

**Tech:** Java 25 · Spring Boot 4.2 (Spring Framework 7) · Spring Web MVC · Spring Data JPA / Hibernate · Spring Security (JWT) · Spring Batch · RestClient + `@Retryable` · PostgreSQL 17 · Flyway · Bean Validation · Spring AOP · JUnit 5 · Mockito · Spock (Groovy) · Testcontainers · Gradle (Groovy DSL) · Docker Compose · GitHub Actions

---

## What it does

| Endpoint | Who | Purpose |
|---|---|---|
| `POST /api/auth/token` | anyone with an account | Username + password (HTTP Basic) → a signed JWT, valid 1 hour |
| `GET /api/students?schoolId=` | admin | List a school's students |
| `GET /api/students/{id}` | admin | One student |
| `POST /api/students` | admin | Create a student (validated; a random QR token is issued) → `201 Created` + `Location` |
| `PUT /api/students/{id}` | admin | Update a student (optimistic locking against lost updates) |
| `DELETE /api/students/{id}` | admin | Deactivate (history is kept) → `204 No Content` |
| `POST /api/check-ins` | guard, admin | Record a scan → `201`, or `200` if the device re-sent the same scan |
| `GET /api/attendance?schoolId=&date=` | admin | Daily report: every active student as `PRESENT`, `LATE` or `ABSENT`, with totals |
| `POST /api/students/import?schoolId=` | admin | **Spring Batch** CSV import: valid rows imported, bad rows skipped with a reason |
| `POST /api/schools/{id}/sis-sync` | admin | Pull the student list from the outside **school information system** and apply the changes |

Every endpoint except login and the health check needs `Authorization: Bearer <token>`. Errors use one format everywhere, [RFC 9457 problem details](https://www.rfc-editor.org/rfc/rfc9457):

```json
{ "status": 400, "title": "Invalid request", "detail": "One or more fields are invalid.",
  "errors": { "lastName": "must not be blank", "studentNumber": "must not be blank" } }
```

### The check-in rules

1. Unknown or inactive card → `404`, nothing saved.
2. Same `clientId` as an earlier scan → the earlier answer is returned (**idempotent**, safe to retry after a dropped connection).
3. Within the school's repeat window (default 3 min) of the last scan → `REPEAT` (doesn't count twice).
4. Outside the morning arrival window → `OUT` (records when the student left).
5. After the late mark (default 07:45, school's time zone) → `LATE`, otherwise `ON_TIME`.

---

## Architecture

```mermaid
flowchart LR
    Gate["Gate device<br/>(guard)"] -- "JWT · POST /api/check-ins" --> SEC
    Admin["Admin / dashboard"] -- "JWT · students, attendance,<br/>CSV import, SIS sync" --> SEC

    subgraph API["Spring Boot application"]
        direction LR
        SEC{{"Spring Security<br/>JWT + roles"}}
        subgraph Web["Web layer"]
            CC[CheckInController]
            SC[StudentController]
            AC[AttendanceController]
            IC[ImportController]
            YC[SisSyncController]
            EH[GlobalExceptionHandler<br/>RFC 9457 errors]
        end
        subgraph Service["Service layer · @Transactional"]
            CS[CheckInService]
            SS[StudentService]
            AS[AttendanceService]
            R[CheckInRules<br/>pure logic]
            JOB[["Spring Batch job<br/>read → process → write"]]
            SYNC[SisSyncService]
            SISC["SisClient<br/>timeouts + @Retryable"]
            AU[[AuditAspect<br/>@Audited, AOP]]
        end
        subgraph Data["Data layer · Spring Data JPA"]
            Repos[(Repositories)]
        end
        SEC --> CC & SC & AC & IC & YC
        CC --> CS
        SC --> SS
        AC --> AS
        IC --> JOB
        YC --> SYNC --> SISC
        CS --> R
        CS & SS & AS & JOB & SYNC --> Repos
        AU -. "around @Audited methods,<br/>inside the transaction" .-> CS & SS
    end

    Repos --> PG[(PostgreSQL 17<br/>schema by Flyway)]
    SISC -- "REST" --> SIS[("Outside school<br/>information system")]
```

**One check-in = one transaction.** `CheckInService.checkIn` writes the scan, creates or updates the student's attendance record for the day, and the audit aspect writes the audit row. All three commit together or roll back together. The transaction proxy is deliberately ordered **outside** the audit aspect ([`TransactionConfig`](src/main/java/dev/alecescasa/schoolgate/config/TransactionConfig.java)), and [`CheckInRollbackIntegrationTest`](src/test/java/dev/alecescasa/schoolgate/CheckInRollbackIntegrationTest.java) proves it: when the audit write fails, the check-in and attendance rows are gone too. Flip the order and that test fails.

**Security.** Staff accounts live in `app_users` with BCrypt-hashed passwords. `POST /api/auth/token` checks the password and returns an HS256-signed JWT whose `roles` claim drives access: a **guard** can only record check-ins, an **admin** can do everything, and any path not listed is denied by default. The API is stateless (no sessions or cookies), so CSRF protection is off on purpose ([`SecurityConfig`](src/main/java/dev/alecescasa/schoolgate/auth/SecurityConfig.java)).

**Batch import.** [`StudentImportJobConfig`](src/main/java/dev/alecescasa/schoolgate/student/importer/StudentImportJobConfig.java) is a chunk-oriented Spring Batch job: a `FlatFileItemReader` maps CSV lines to a record, a processor validates and normalizes each row and filters out duplicates, and a writer saves 100 students per transaction. Spring Batch's metadata tables (created by Flyway) record every run.

**Outside system.** [`SisClient`](src/main/java/dev/alecescasa/schoolgate/sis/SisClient.java) calls the school information system with connect/read timeouts and Spring Framework 7's `@Retryable` (5xx and timeouts are retried with backoff; 4xx is not). The network call happens **before** any database transaction opens; the changes are then applied in one transaction by a separate bean ([`StudentSyncWriter`](src/main/java/dev/alecescasa/schoolgate/sis/StudentSyncWriter.java)), which also avoids Spring's self-invocation trap. In the demo, a built-in fake SIS stands in for the real one.

**Concurrency.** The student's row is locked (`SELECT … FOR UPDATE`) during a check-in, so two gates scanning the same card at the same moment can't both count an arrival. Student and attendance rows carry a `@Version` column for optimistic locking.

### Project layout (package by feature)

```
src/main/java/dev/alecescasa/schoolgate/
├── auth/         Spring Security config, JWT login, staff accounts
├── student/      Student entity, repository, service, controller, DTOs, QR token generator
│   └── importer/ Spring Batch CSV import job
├── checkin/      CheckIn entity, CheckInRules (pure logic), CheckInService (@Transactional), controller
├── attendance/   AttendanceRecord entity, daily report service and controller
├── school/       School (with attendance settings) and Gate entities
├── sis/          School information system client (RestClient, @Retryable) and sync
├── audit/        @Audited annotation, AuditAspect, audit log entity
├── common/       Exceptions and the global error handler
└── config/       Transaction ordering, injectable Clock
src/main/resources/db/migration/   Flyway SQL migrations (V1–V5)
src/test/groovy/                   Spock specifications
```

---

## Run it

**Requirements:** Docker. (To run the tests or the app outside Docker: Java 25.)

```bash
docker compose up --build
```

This starts PostgreSQL and the API on **http://localhost:8080** with the `demo` profile, which loads a sample school, gate and five students, two logins (`admin` / `admin-demo-pass` and `guard` / `guard-demo-pass`, local demo only) and a fake school information system. Then try the requests in [`demo.http`](demo.http) (IntelliJ HTTP Client or VS Code REST Client), or:

```bash
# Log in (HTTP Basic) and keep the tokens
ADMIN=$(curl -s -u admin:admin-demo-pass -X POST localhost:8080/api/auth/token | jq -r .accessToken)
GUARD=$(curl -s -u guard:guard-demo-pass -X POST localhost:8080/api/auth/token | jq -r .accessToken)

# The guard scans a student in at 07:30 Manila time
curl -X POST localhost:8080/api/check-ins -H "Authorization: Bearer $GUARD" -H "Content-Type: application/json" -d '{
  "clientId": "aaaaaaaa-0000-0000-0000-000000000001",
  "gateId": "22222222-2222-2222-2222-222222222222",
  "token": "SG000000000000000000000001",
  "scannedAt": "2026-11-22T23:30:00Z" }'

# That day's attendance
curl -H "Authorization: Bearer $ADMIN" "localhost:8080/api/attendance?schoolId=11111111-1111-1111-1111-111111111111&date=2026-11-23"

# Import students from CSV with Spring Batch, then sync from the (fake) school information system
curl -H "Authorization: Bearer $ADMIN" -F "file=@samples/students.csv" "localhost:8080/api/students/import?schoolId=11111111-1111-1111-1111-111111111111"
curl -X POST -H "Authorization: Bearer $ADMIN" "localhost:8080/api/schools/11111111-1111-1111-1111-111111111111/sis-sync"
```

### Tests

```bash
./gradlew test     # 56 tests; needs Docker running (integration tests start PostgreSQL with Testcontainers)
```

| Test | Kind | What it proves |
|---|---|---|
| [`CheckInRulesTest`](src/test/java/dev/alecescasa/schoolgate/checkin/CheckInRulesTest.java) | Unit, parameterized | On time / late / out / repeat, minute rounding, time zones |
| [`CheckInServiceTest`](src/test/java/dev/alecescasa/schoolgate/checkin/CheckInServiceTest.java) | Unit, Mockito + fixed `Clock` | Idempotent replays, unknown cards, attendance record creation |
| [`StudentServiceTest`](src/test/java/dev/alecescasa/schoolgate/student/StudentServiceTest.java) | Unit, Mockito | Duplicate numbers, normalization, not found |
| [`StudentControllerTest`](src/test/java/dev/alecescasa/schoolgate/student/StudentControllerTest.java) | `@WebMvcTest` slice | Validation errors and problem-details responses |
| [`CheckInFlowIntegrationTest`](src/test/java/dev/alecescasa/schoolgate/CheckInFlowIntegrationTest.java) | Testcontainers, full stack | Create → scan in → re-send → repeat → scan out → report → audit row |
| [`CheckInRollbackIntegrationTest`](src/test/java/dev/alecescasa/schoolgate/CheckInRollbackIntegrationTest.java) | Testcontainers | A failure at the last step rolls back the whole check-in |
| [`AuthIntegrationTest`](src/test/java/dev/alecescasa/schoolgate/AuthIntegrationTest.java) | Testcontainers | Login → JWT → API call; wrong password, missing or forged token, guard vs admin |
| [`StudentImportIntegrationTest`](src/test/java/dev/alecescasa/schoolgate/StudentImportIntegrationTest.java) | Testcontainers, Spring Batch | Mixed valid/invalid CSV, duplicates, a broken line, guards forbidden |
| [`SisClientTest`](src/test/java/dev/alecescasa/schoolgate/sis/SisClientTest.java) | `MockRestServiceServer` | Retries a 503 then succeeds, gives up after 3 tries, never retries a 404 |
| [`SisSyncIntegrationTest`](src/test/java/dev/alecescasa/schoolgate/SisSyncIntegrationTest.java) | Testcontainers | Creates, updates and reports students from the SIS; a down SIS gives 503 and changes nothing |
| [`CheckInRulesSpec`](src/test/groovy/dev/alecescasa/schoolgate/checkin/CheckInRulesSpec.groovy), [`StudentServiceSpec`](src/test/groovy/dev/alecescasa/schoolgate/student/StudentServiceSpec.groovy) | **Spock** (Groovy) | The rules as `where:` data tables; Spock mocks and interaction counts |

CI ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) runs the full build and every test on each push and pull request, then checks that the Docker image builds.

---

## Backend skills → where to find them

| Skill | Where |
|---|---|
| **Java & OOP** | Encapsulated entities that change only through methods ([`Student`](src/main/java/dev/alecescasa/schoolgate/student/Student.java), [`AttendanceRecord`](src/main/java/dev/alecescasa/schoolgate/attendance/AttendanceRecord.java)); records for DTOs and value objects; enums; interfaces ([`AuditDescribable`](src/main/java/dev/alecescasa/schoolgate/audit/AuditDescribable.java)) |
| **Spring Boot / Spring Framework** | Auto-configuration, Spring MVC, Spring Data, profiles (`demo`), configuration from environment variables with defaults ([`application.properties`](src/main/resources/application.properties)), Actuator |
| **Dependency injection & IoC** | Constructor injection in every controller and service; tests construct services with mocks and no container ([`CheckInServiceTest`](src/test/java/dev/alecescasa/schoolgate/checkin/CheckInServiceTest.java)); an injected `Clock` bean ([`ClockConfig`](src/main/java/dev/alecescasa/schoolgate/config/ClockConfig.java)) |
| **RESTful APIs** | Resource URLs, correct verbs and status codes (`201` + `Location`, `204`, `400`, `404`, `409`), idempotent `POST` via a client key, RFC 9457 errors ([`GlobalExceptionHandler`](src/main/java/dev/alecescasa/schoolgate/common/GlobalExceptionHandler.java)) |
| **Transaction management** | [`CheckInService`](src/main/java/dev/alecescasa/schoolgate/checkin/CheckInService.java) (`@Transactional`, all-or-nothing), read-only transactions for queries, pessimistic and optimistic locking, proxy ordering ([`TransactionConfig`](src/main/java/dev/alecescasa/schoolgate/config/TransactionConfig.java)) |
| **Aspect-oriented programming** | [`@Audited`](src/main/java/dev/alecescasa/schoolgate/audit/Audited.java) + [`AuditAspect`](src/main/java/dev/alecescasa/schoolgate/audit/AuditAspect.java) (`@AfterReturning` pointcut on an annotation) |
| **Functional programming** | Streams, collectors (`groupingBy`, `toMap`), `Optional` chains and method references in [`AttendanceService`](src/main/java/dev/alecescasa/schoolgate/attendance/AttendanceService.java) and [`CheckInService`](src/main/java/dev/alecescasa/schoolgate/checkin/CheckInService.java) |
| **Test-driven development** | Pure rules class designed to be tested first ([`CheckInRules`](src/main/java/dev/alecescasa/schoolgate/checkin/CheckInRules.java) ↔ [`CheckInRulesTest`](src/test/java/dev/alecescasa/schoolgate/checkin/CheckInRulesTest.java)); JUnit 5, Mockito, Testcontainers |
| **Data access frameworks / SQL** | Spring Data JPA (derived queries, JPQL, `@Lock`), Hibernate schema validation, PostgreSQL constraints and indexes in [Flyway migrations](src/main/resources/db/migration), avoiding N+1 in the report |
| **Security** | Spring Security with two filter chains, BCrypt, JWT issue and validation, role-based URL rules ([`auth/`](src/main/java/dev/alecescasa/schoolgate/auth)) |
| **Batch processing** | Spring Batch chunk-oriented job with step-scoped reader and processor, filtering and run metadata ([`student/importer/`](src/main/java/dev/alecescasa/schoolgate/student/importer)) |
| **Integrating enterprise systems** | REST client with timeouts, retry with backoff, error mapping to `503`/`502`, transaction boundary kept off the network call ([`sis/`](src/main/java/dev/alecescasa/schoolgate/sis)) |
| **DevOps tools** | [Dockerfile](Dockerfile) (multi-stage, non-root), [Docker Compose](compose.yaml), [GitHub Actions CI](.github/workflows/ci.yml), Actuator health endpoint |
| **Groovy** | Gradle build in Groovy DSL ([`build.gradle`](build.gradle)); Spock specifications ([`src/test/groovy`](src/test/groovy)) |

## Roadmap

- Scope each account to its own school (a `schoolId` claim in the JWT, checked in the services)
- A nightly attendance report as a scheduled Spring Batch job
- Publish a `CheckInRecorded` event to a message broker (e.g. RabbitMQ) for guardian notifications
- Pagination on the student list; no-class days and holidays in the rules

---

Built by **Alec Escasa**.
