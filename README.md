# PollPulse

**A secure campus election system** built for the *CSE 3220 Software Engineering Lab*.

Admins and commissioners create elections with positions, candidates apply and get approved, eligible voters cast one **anonymous** vote per position, and results stay hidden until the election is closed and published. Integrity is protected by role-based access control, BCrypt password hashing, one-time hashed ballot tokens, and hash-chained vote and audit logs.

[![CI](https://github.com/Sumaiya-Afrin-Eva/SoftwareProject_PollPulse/actions/workflows/ci.yml/badge.svg)](https://github.com/Sumaiya-Afrin-Eva/SoftwareProject_PollPulse/actions/workflows/ci.yml)
[![Deploy](https://github.com/Sumaiya-Afrin-Eva/SoftwareProject_PollPulse/actions/workflows/deploy.yml/badge.svg)](https://github.com/Sumaiya-Afrin-Eva/SoftwareProject_PollPulse/actions/workflows/deploy.yml)

| | |
|---|---|
| **Live app (Railway)** | https://`<your-service>`.up.railway.app *(replace with the real URL)* |
| **Repository** | https://github.com/Sumaiya-Afrin-Eva/SoftwareProject_PollPulse |
| **Health check** | `<live-url>/actuator/health` |

---

## Table of Contents

1. [Features by Role](#1-features-by-role)
2. [Tech Stack](#2-tech-stack)
3. [Architecture](#3-architecture)
4. [ER Diagram and Database Design](#4-er-diagram-and-database-design)
5. [API Endpoints](#5-api-endpoints)
6. [Security](#6-security)
7. [Design Patterns and Justification](#7-design-patterns-and-justification)
8. [Error Handling](#8-error-handling)
9. [Getting Started (Setup)](#9-getting-started-setup)
10. [Environment Variables](#10-environment-variables)
11. [Testing](#11-testing)
12. [Docker](#12-docker)
13. [CI/CD Pipeline](#13-cicd-pipeline)
14. [Deployment on Railway](#14-deployment-on-railway)
15. [Monitoring (Actuator, Prometheus, Grafana)](#15-monitoring-actuator-prometheus-grafana)
16. [Branching Strategy and Git Workflow](#16-branching-strategy-and-git-workflow)
17. [CI Failure and Fix Demo](#17-ci-failure-and-fix-demo)
18. [Team and Contributions](#18-team-and-contributions)
19. [Guideline Compliance Checklist](#19-guideline-compliance-checklist)

---

## 1. Features by Role

| Role | What they can do |
|---|---|
| **Public** | Register, log in, view the landing page |
| **VOTER** | View elections, request a one-time ballot token, cast one anonymous vote per position, receive a receipt code, view published results, read notifications |
| **CANDIDATE** | Apply for a position with a manifesto, edit or withdraw their own application, track the review status |
| **COMMISSIONER** | Create and manage elections and positions, move an election through its lifecycle, approve or reject candidates with remarks, view voter lists, live turnout and the vote-chain verification |
| **ADMIN** | Everything a commissioner can do, plus user management (CRUD, role assignment, enable/disable), voter registry import (CSV) and auto-registration, audit log and audit-chain verification |

Highlights:

- Election lifecycle: `DRAFT → SCHEDULED → OPEN → CLOSED → PUBLISHED` (invalid transitions are rejected)
- Eligibility rules per election (department, batch, hall)
- One-time hashed ballot token with expiry; the raw token is never stored
- Anonymous votes (no `user_id` on the `votes` table) with a confirmation receipt code
- Tally with tie detection and turnout statistics
- Hash-chained audit log and vote chain with integrity verification endpoints
- In-app notifications for election open/close, nomination status, vote receipts and published results
- Login lockout after repeated failed attempts
- Scheduled job that opens and closes elections automatically
- Server-rendered Thymeleaf UI on top of the REST API, with a dashboard per role

---

## 2. Tech Stack

| Area | Technology |
|---|---|
| Language / Framework | Java 17, Spring Boot 3.4.1 |
| Web | Spring Web (REST), Thymeleaf, Thymeleaf Spring Security extras |
| Persistence | Spring Data JPA (Hibernate), PostgreSQL 16 |
| Security | Spring Security 6 (session-based auth, CSRF, method security), BCrypt |
| Validation | Spring Boot Starter Validation |
| Testing | JUnit 5, Mockito, `@SpringBootTest`, MockMvc, Spring Security Test, H2 (in-memory, PostgreSQL mode) |
| Monitoring | Spring Boot Actuator, Micrometer, Prometheus, Grafana |
| DevOps | Docker (multi-stage), Docker Compose, GitHub Actions, Railway |

---

## 3. Architecture

Layered architecture: **Controller → Service → Repository → Entity**, with DTOs (request/response records) between the controller and service layers. Code is organised by feature module.

```mermaid
flowchart LR
    Browser["Browser (Thymeleaf pages + JS)"] --> Sec["Spring Security filter chain<br/>(session, CSRF, roles)"]
    Client["REST client"] --> Sec
    Sec --> Ctl["Controllers<br/>(REST + page controllers)"]
    Ctl --> Svc["Services<br/>(business rules, patterns)"]
    Svc --> Repo["Spring Data JPA repositories"]
    Repo --> DB[("PostgreSQL")]
    Svc -. "Spring events" .-> Obs["Notification listeners (Observer)"]
    Svc --> Audit["AuditService<br/>(hash chain)"]
    Audit --> Repo
    Prom["Prometheus"] -->|"scrapes /actuator/prometheus"| Sec
    Graf["Grafana"] --> Prom
```

### Project structure

```
src/main/java/com/pollpulse/
├── PollpulseApplication.java
├── config/         SecurityConfig, ActuatorSecurityConfig, DataInitializer, access/entry-point handlers
├── exception/      GlobalExceptionHandler, ApiError, custom exceptions
├── auth/           registration, login, logout, login lockout
├── user/           User, Role, admin user management, profile
├── election/       Election, Position, lifecycle, eligibility, scheduler
│   └── state/      State pattern (Draft/Scheduled/Open/Closed/Published)
├── candidate/      nomination, review (approve/reject)
├── notification/   events, listeners, NotificationSender adapters
├── voting/         voter registry, ballot token, vote facade, hash chain
│   └── validation/ Chain of Responsibility validators
├── tally/          TallyStrategy, results, turnout
├── audit/          hash-chained audit log, verification
└── web/            Thymeleaf page controllers
src/main/resources/
├── templates/      Thymeleaf pages and dashboards
├── static/         CSS and JavaScript
└── application.properties
```

---

## 4. ER Diagram and Database Design

**9 tables.** Relationships: 1:M, M:1 and M:M are all covered (`users` ↔ `roles` is M:M through `user_roles`).

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : assigned
    USERS ||--o{ ELECTIONS : creates
    ELECTIONS ||--o{ POSITIONS : contains
    POSITIONS ||--o{ CANDIDATES : has
    USERS ||--o{ CANDIDATES : applies
    USERS ||--o{ NOTIFICATIONS : receives
    ELECTIONS ||--o{ VOTER_REGISTRY : registers
    USERS ||--o{ VOTER_REGISTRY : "is eligible"
    ELECTIONS ||--o{ VOTES : receives
    POSITIONS ||--o{ VOTES : for
    CANDIDATES ||--o{ VOTES : "chosen in"
    USERS ||--o{ AUDIT_LOGS : performs

    USERS {
        bigint id PK
        string name
        string email UK
        string password_hash
        string department
        string batch
        string hall
        boolean enabled
    }
    ROLES {
        bigint id PK
        string name
    }
    ELECTIONS {
        bigint id PK
        string title
        text description
        datetime start_time
        datetime end_time
        string status
        string ballot_type
        string eligible_department
        string eligible_batch
        string eligible_hall
        bigint created_by FK
    }
    POSITIONS {
        bigint id PK
        bigint election_id FK
        string title
        int max_winners
    }
    CANDIDATES {
        bigint id PK
        bigint user_id FK
        bigint position_id FK
        text manifesto
        string status
        string remarks
    }
    NOTIFICATIONS {
        bigint id PK
        bigint user_id FK
        string type
        string message
        boolean is_read
        datetime created_at
    }
    VOTER_REGISTRY {
        bigint id PK
        bigint election_id FK
        bigint user_id FK
        string token_hash
        datetime token_expiry
        boolean has_voted
        string receipt_code
    }
    VOTES {
        bigint id PK
        bigint election_id FK
        bigint position_id FK
        bigint candidate_id FK
        string vote_hash UK
        string previous_hash
        datetime cast_at
    }
    AUDIT_LOGS {
        bigint id PK
        bigint actor_id FK
        string action
        string entity_type
        bigint entity_id
        text details
        string log_hash
        string previous_hash
        datetime created_at
    }
```

### Table summary

| Table | Purpose | Relationships |
|---|---|---|
| `users` | Accounts | M:M with `roles` |
| `roles` | `ROLE_ADMIN`, `ROLE_COMMISSIONER`, `ROLE_CANDIDATE`, `ROLE_VOTER` | M:M with `users` via `user_roles` |
| `elections` | Election definition, lifecycle status, eligibility rules | 1:M `positions`; M:1 `users` (creator) |
| `positions` | Posts to be contested | M:1 `elections`; 1:M `candidates` |
| `candidates` | Applications (`PENDING`, `APPROVED`, `REJECTED`) | M:1 `users`; M:1 `positions` |
| `notifications` | In-app notifications | M:1 `users` |
| `voter_registry` | Eligible voters per election, hashed token, `has_voted` | M:1 `elections`; M:1 `users`; unique `(election, user)` |
| `votes` | Anonymous ballots with hash chain | M:1 `elections`, `positions`, `candidates`; **no user reference** |
| `audit_logs` | Hash-chained audit trail | M:1 `users` (actor) |

> **Anonymity by design:** the `votes` table has no `user_id`. *Who* voted is stored only in `voter_registry.has_voted`, and *what* was chosen is stored only in `votes`. Identity and choice are never linked.

---

## 5. API Endpoints

All `/api/**` endpoints return JSON. Unauthenticated calls return `401`, wrong-role calls return `403`.

### Auth (`AuthApiController`)

| Method | Endpoint | Access |
|---|---|---|
| GET | `/api/auth/csrf` | Public |
| POST | `/api/auth/register` | Public |
| POST | `/api/auth/login` | Public |
| POST | `/api/auth/logout` | Authenticated |

### Users (`UserController`)

| Method | Endpoint | Access |
|---|---|---|
| GET | `/api/users` | ADMIN |
| GET, PUT, DELETE | `/api/users/{id}` | ADMIN |
| PATCH | `/api/users/{id}/roles` | ADMIN |
| PATCH | `/api/users/{id}/enabled` | ADMIN |
| GET, PUT | `/api/users/me` | Authenticated |
| PUT | `/api/users/me/password` | Authenticated |

### Elections and Positions (`ElectionController`, `PositionController`)

| Method | Endpoint | Access |
|---|---|---|
| POST | `/api/elections` | ADMIN, COMMISSIONER |
| GET | `/api/elections`, `/api/elections/{id}` | Authenticated |
| PUT, DELETE | `/api/elections/{id}` | ADMIN, COMMISSIONER |
| PATCH | `/api/elections/{id}/status` | ADMIN, COMMISSIONER |
| POST | `/api/elections/{electionId}/positions` | ADMIN, COMMISSIONER |
| GET | `/api/elections/{electionId}/positions` | Authenticated |
| PUT, DELETE | `/api/positions/{id}` | ADMIN, COMMISSIONER |

### Candidates (`CandidateController`)

| Method | Endpoint | Access |
|---|---|---|
| POST | `/api/candidates` | Authenticated (apply) |
| PUT, DELETE | `/api/candidates/{id}` | Owner only |
| GET | `/api/candidates/me` | Authenticated |
| GET | `/api/positions/{positionId}/candidates` | Authenticated |
| GET | `/api/elections/{electionId}/candidates` | ADMIN, COMMISSIONER |
| PATCH | `/api/candidates/{id}/review` | COMMISSIONER |

### Voter registry, ballot and voting (`VoterRegistryController`, `BallotController`, `VotingController`)

| Method | Endpoint | Access |
|---|---|---|
| POST | `/api/elections/{electionId}/voters/import` (CSV, multipart) | ADMIN |
| POST | `/api/elections/{electionId}/voters/auto-register` | ADMIN |
| GET | `/api/elections/{electionId}/voters` | ADMIN, COMMISSIONER |
| GET | `/api/elections/{electionId}/voters/me` | Authenticated |
| POST | `/api/elections/{electionId}/ballot-token` | VOTER (eligible only) |
| GET | `/api/elections/{electionId}/ballot` | VOTER |
| POST | `/api/elections/{electionId}/vote` | VOTER with valid token |
| GET | `/api/elections/{electionId}/votes/verify` | ADMIN, COMMISSIONER |

### Results and turnout (`ResultController`)

| Method | Endpoint | Access |
|---|---|---|
| GET | `/api/elections/{electionId}/results` | Authenticated (published results; hidden before publish) |
| GET | `/api/elections/{electionId}/turnout` | ADMIN, COMMISSIONER |

### Notifications (`NotificationController`)

| Method | Endpoint | Access |
|---|---|---|
| GET | `/api/notifications` | Owner only |
| GET | `/api/notifications/unread-count` | Owner only |
| PATCH | `/api/notifications/{id}/read` | Owner only |
| PATCH | `/api/notifications/read-all` | Owner only |

### Audit (`AuditController`)

| Method | Endpoint | Access |
|---|---|---|
| GET | `/api/audit` | ADMIN |
| GET | `/api/audit/verify` | ADMIN |

### Web pages (Thymeleaf)

`/`, `/login`, `/register`, `/dashboard`, `/profile`, `/notifications`, `/elections`, `/elections/{id}`, `/elections/{id}/apply`, `/elections/{id}/vote`, `/elections/{id}/results`, `/my-candidacies`, `/admin/users`, `/admin/elections`, `/admin/elections/{id}`, `/admin/elections/{id}/voters`, `/admin/elections/{id}/turnout`, `/admin/audit`

### Monitoring endpoints

`/actuator/health` (public), `/actuator/info`, `/actuator/metrics`, `/actuator/prometheus` (protected with HTTP Basic, see [Monitoring](#15-monitoring-actuator-prometheus-grafana)).

---

## 6. Security

- **Authentication:** Spring Security form/session login for the web UI and a JSON login endpoint for the API; CSRF protection is enabled (`/api/auth/csrf` returns the token for API clients).
- **Password hashing:** `BCryptPasswordEncoder`; plain-text passwords are never stored. Password rules are enforced on registration.
- **Roles:** `ROLE_ADMIN`, `ROLE_COMMISSIONER`, `ROLE_CANDIDATE`, `ROLE_VOTER`.
- **Authorisation:** method-level `@PreAuthorize` on every controller method (a test, `ControllerSecurityAnnotationTest`, fails if a controller method is missing one) plus ownership checks for profiles, candidate applications and notifications.
- **Login rate limiting:** accounts are temporarily locked after repeated failed logins (`app.login.max-attempts`, default 5).
- **Anonymous voting:** the vote table holds no voter reference; ballot tokens are stored only as SHA-256 hashes with an expiry; one registry row per voter per election.
- **Tamper evidence:** each vote and each audit record stores the hash of the previous record. `/api/elections/{id}/votes/verify` and `/api/audit/verify` recompute the chain and report the first broken link.
- **Results protection:** results are hidden until the election is `PUBLISHED`.
- **Secrets:** read from environment variables only; `.env` is git-ignored and `.env.example` is committed.
- **Container:** the Docker image runs as a non-root user.
- **Error responses:** consistent JSON; no stack traces are exposed.

---

## 7. Design Patterns and Justification

| Pattern | Where | Why it is used |
|---|---|---|
| **State** | `election/state/` (`DraftState`, `ScheduledState`, `OpenState`, `ClosedState`, `PublishedState`, `ElectionStateFactory`) | The election lifecycle must follow `DRAFT → SCHEDULED → OPEN → CLOSED → PUBLISHED`. Each state decides which transitions are legal, so invalid moves (for example publishing before closing) are rejected without `if/else` chains. |
| **Observer** | `ElectionStatusChangedEvent`, `CandidateReviewedEvent`, `VoteCastEvent`, `ResultsPublishedEvent` and the listeners in `notification/` (Spring application events) | Election and voting code only publishes events. Notifications react without the election logic knowing about them, which keeps the modules decoupled. |
| **Adapter** | `NotificationSender` with `InAppNotificationSender` and `LoggingEmailNotificationSender` | Hides the delivery channel behind one interface; new channels can be added and tests can use a mock sender. |
| **Chain of Responsibility** | `voting/validation/` (`ElectionOpenHandler`, `VoterRegisteredHandler`, `TokenValidHandler`, `AlreadyVotedHandler`, `BallotContentHandler`, `VoteValidationChain`) | A vote must pass several independent checks. Each handler does one check and is unit-tested alone; rules can be added or reordered without touching the voting service. |
| **Strategy** | `tally/` (`TallyStrategy`, `FirstPastThePostStrategy`, `TallyStrategyFactory`) | The counting method can be switched (for example ranked choice later) without changing `ResultService`. |
| **Factory** | `BallotFactory`, `TallyStrategyFactory`, `ElectionStateFactory` | Creates the correct ballot, tally strategy or state object from the election type or status, so callers never use `new` on concrete classes. |
| **Facade** | `VotingService.castVote()` | The controller calls one method; the facade hides locking, validation, ballot construction, hash chain, registry update, audit and event publishing. This is what guarantees "one voter, one anonymous ballot". |

---

## 8. Error Handling

`GlobalExceptionHandler` (`@RestControllerAdvice`) maps exceptions to a consistent JSON body (`ApiError`) with the right HTTP status.

| Status | When |
|---|---|
| `400 Bad Request` | Validation errors, bad input, invalid election state transition |
| `401 Unauthorized` | Not logged in (`ApiAuthenticationEntryPoint`) |
| `403 Forbidden` | Wrong role or not the owner (`ApiAccessDeniedHandler`) |
| `404 Not Found` | Resource does not exist (`ResourceNotFoundException`) |
| `409 Conflict` | Duplicate email, double vote, duplicate registration (`ConflictException`) |

Custom exceptions: `BadRequestException`, `ConflictException`, `ForbiddenOperationException`, `InvalidStateTransitionException`, `ResourceNotFoundException`.

---

## 9. Getting Started (Setup)

### Prerequisites

- Git
- Docker and Docker Compose (recommended path)
- Java 17 and Maven (only if you run without Docker; the Maven wrapper `./mvnw` is included)

### Option A: Run everything with Docker Compose

```bash
git clone https://github.com/Sumaiya-Afrin-Eva/SoftwareProject_PollPulse.git
cd SoftwareProject_PollPulse

cp .env.example .env
# edit .env and replace every change-me value

docker compose up --build
```

Open:

| Service | URL |
|---|---|
| PollPulse | http://localhost:8080 |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 (user `admin`, password from `GRAFANA_ADMIN_PASSWORD`) |

Stop with `docker compose down` (add `-v` only if you also want to delete the database volume).

### Option B: Run the app locally, database in Docker

```bash
cp .env.example .env            # then edit values
docker compose up -d db

export DB_URL='jdbc:postgresql://localhost:5432/<POSTGRES_DB>'
export DB_USERNAME='<POSTGRES_USER>'
export DB_PASSWORD='<POSTGRES_PASSWORD>'
export SPRING_PROFILES_ACTIVE='prod'
export SEED_DEMO_USERS='true'
export SEED_PASSWORD='<SEED_PASSWORD>'
export MONITOR_USER='monitor'
export MONITOR_PASSWORD='<MONITOR_PASSWORD>'

./mvnw spring-boot:run
```

### Demo accounts

When `SEED_DEMO_USERS=true`, the app creates one account per role on first start. All use the password you set in `SEED_PASSWORD`.

| Role | Email |
|---|---|
| Admin | `admin@pollpulse.test` |
| Commissioner | `commissioner@pollpulse.test` |
| Candidate | `candidate@pollpulse.test` |
| Voter | `voter@pollpulse.test` |

Set `SEED_DEMO_USERS=false` in production after the first successful start.

### Quick demo flow

1. Log in as **admin** and create an election with a position, then move it to `SCHEDULED`.
2. Log in as **candidate** and apply for the position.
3. Log in as **commissioner** and approve the candidate.
4. As **admin**, open the election's voter page and import a CSV or auto-register eligible voters.
5. Open the election (`OPEN`), log in as **voter**, request a ballot token and cast the vote. Voting again returns `409`.
6. Close the election, publish the results, and check `/api/audit/verify` as admin.

---

## 10. Environment Variables

No credential is hardcoded. Copy `.env.example` to `.env` (git-ignored).

| Variable | Used by | Description |
|---|---|---|
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | Docker Compose (`db`) | PostgreSQL database name and credentials |
| `DB_URL` | App | JDBC URL, for example `jdbc:postgresql://db:5432/pollpulse` |
| `DB_USERNAME`, `DB_PASSWORD` | App | Database credentials |
| `SPRING_PROFILES_ACTIVE` | App | `prod` for Compose and Railway |
| `SEED_DEMO_USERS` | App | `true` creates the four demo accounts on startup |
| `SEED_PASSWORD` | App | Password for demo accounts (required when seeding is on) |
| `MONITOR_USER`, `MONITOR_PASSWORD` | App, Prometheus | HTTP Basic credentials for `/actuator/prometheus` |
| `GRAFANA_ADMIN_PASSWORD` | Grafana | Admin password |
| `PORT` | Railway | Provided by Railway; the app reads it automatically (default `8080`) |
| `JAVA_TOOL_OPTIONS` | Railway | JVM tuning for the small free plan |
| `app.login.max-attempts` | App (optional) | Failed logins before lockout (default `5`) |

---

## 11. Testing

Tools: JUnit 5, Mockito, `@SpringBootTest` with MockMvc, Spring Security Test, H2 in PostgreSQL mode for the test profile.

The suite contains **126 test methods**, well above the required 20 unit and 10 integration tests. The split is roughly **72 unit/slice tests** (services, validators, strategies, state, factory, repositories) and **54 integration tests** (controllers and pages with MockMvc and security).

```bash
./mvnw clean verify      # compile, run all tests
./mvnw test              # tests only
```

Coverage by module:

| Module | Unit tests | Integration tests |
|---|---|---|
| Auth and security | `AuthServiceTest`, `CustomUserDetailsServiceTest`, `LoginAttemptServiceTest` | `RegisterIntegrationTest`, `LoginIntegrationTest`, `ApiAuthIntegrationTest`, `LoginLockoutIntegrationTest`, `SecurityAccessIntegrationTest`, `ActuatorSecurityIntegrationTest` |
| Users | `UserServiceTest`, `UserAdminServiceTest` | `UserAdminIntegrationTest`, `ProfileIntegrationTest` |
| Exceptions | `GlobalExceptionHandlerTest` | `GlobalExceptionHandlerIntegrationTest` |
| Elections | `ElectionServiceTest`, `PositionServiceTest`, `ElectionLifecycleServiceTest`, `ElectionStateTest`, `EligibilityServiceTest` | `ElectionIntegrationTest`, `PositionIntegrationTest`, `ElectionLifecycleIntegrationTest`, `ElectionAuditIntegrationTest` |
| Candidates | `CandidateServiceTest`, `CandidateReviewTest` | `CandidateIntegrationTest`, `CandidateReviewIntegrationTest` |
| Notifications | `NotificationServiceTest` | `NotificationIntegrationTest` |
| Voting | `VoteValidationChainTest`, `VotingServiceTest`, `BallotTokenServiceTest`, `TokenServiceTest`, `BallotFactoryTest`, `VoterRegistryServiceTest` | `VotingIntegrationTest`, `BallotTokenIntegrationTest`, `VoterRegistryIntegrationTest` |
| Tally | `TallyStrategyTest`, `ResultServiceTest` | `ResultsIntegrationTest` |
| Audit | `AuditServiceTest` | `AuditIntegrationTest` |
| Web pages | | `ElectionPagesIntegrationTest`, `AdminElectionPagesIntegrationTest`, `VotingPagesIntegrationTest`, `VotingAdminPagesIntegrationTest` |

Required scenarios covered: unauthorized (401), forbidden (403), validation error (400), not found (404), duplicate registration or double vote (409), results hidden before publish, tampered audit chain detected.

Rule: no pull request is merged without tests for the new code; CI runs every test on every PR.

---

## 12. Docker

- **`Dockerfile`**: multi-stage build. Stage 1 (`maven:3.9-eclipse-temurin-17`) builds the JAR; stage 2 (`eclipse-temurin:17-jre`) runs it as a **non-root user** (`appuser`).
- **`docker-compose.yml`** services:
  - `db`: PostgreSQL 16 with a healthcheck (`pg_isready`) and a named volume `pgdata`
  - `app`: PollPulse, starts only after the database is healthy
  - `prometheus` and `grafana`: monitoring, with provisioned data source and dashboard
- All credentials come from `.env`; `.env` is in `.gitignore` and `.env.example` is committed.

```bash
docker compose up --build        # start everything
docker compose up -d db          # only the database
docker compose logs -f app       # follow app logs
docker compose down              # stop
```

---

## 13. CI/CD Pipeline

Workflows live in `.github/workflows/`.

### Pull request pipeline: `ci.yml`

Trigger: `pull_request` to `develop` and `main` (and manual run).

1. Checkout code
2. Set up JDK 17 (Temurin) with Maven cache
3. `mvn -B clean verify` (compile, unit tests, integration tests)
4. Upload test reports if the build fails
5. Build the Docker image to prove the `Dockerfile` works

The job is named `build-and-test` and is a **required status check** in branch protection, so a red build blocks the merge.

### Deploy pipeline: `deploy.yml`

Trigger: `push` to `main` (and manual run).

1. **verify** job: checkout, JDK 17, `mvn -B clean verify`
2. **deploy** job (only if verify passes):
   - checks that all required GitHub secrets exist
   - installs the Railway CLI (pinned version `5.2.0`)
   - runs `railway up` for the production environment
   - smoke test: polls `<APP_URL>/actuator/health` until it returns HTTP 200 (30 attempts, 15 s apart)

Secrets live only in GitHub Actions secrets and Railway variables, never in the repository.

---

## 14. Deployment on Railway

PollPulse is deployed on **Railway** as a Docker service with a managed PostgreSQL database. Deployment is automated by GitHub Actions on every push to `main`.

Live URL: **https://`<your-service>`.up.railway.app**

### 14.1 Railway configuration file (`railway.json`)

```json
{
  "build": {
    "builder": "DOCKERFILE",
    "dockerfilePath": "Dockerfile"
  },
  "deploy": {
    "healthcheckPath": "/actuator/health",
    "healthcheckTimeout": 300
  }
}
```

Railway builds the image from the root `Dockerfile` and only marks a deployment healthy when `/actuator/health` responds. The generous 300 s timeout covers slow Spring Boot cold starts.

### 14.2 Step-by-step setup

1. **Create a Railway project** at https://railway.app.
2. **Add a PostgreSQL service** to the project (New → Database → PostgreSQL).
3. **Add an empty service** for the app. Do *not* connect it to the GitHub repo; GitHub Actions deploys it through the Railway CLI.
4. **Set the app service variables** (Variables tab):

   | Variable | Value |
   |---|---|
   | `DB_URL` | `jdbc:postgresql://${{Postgres.PGHOST}}:${{Postgres.PGPORT}}/${{Postgres.PGDATABASE}}` |
   | `DB_USERNAME` | `${{Postgres.PGUSER}}` |
   | `DB_PASSWORD` | `${{Postgres.PGPASSWORD}}` |
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `MONITOR_USER` | `monitor` |
   | `MONITOR_PASSWORD` | a strong, unique password |
   | `SEED_DEMO_USERS` | `true` for the **first deployment only** |
   | `SEED_PASSWORD` | a strong password for the demo accounts |
   | `JAVA_TOOL_OPTIONS` | `-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k` |

   `Postgres` must match the exact name of your database service. `DB_URL` must be a **JDBC** URL (not `postgres://`). Do **not** set `PORT`; Railway injects it and the app reads it (`server.port=${PORT:8080}`).

5. **Generate a public domain**: app service → Settings → Networking → Generate Domain.
6. **Create a project token**: project Settings → Tokens, for the **production** environment.
7. **Add GitHub Actions secrets** (repository → Settings → Secrets and variables → Actions):

   | Secret | Value |
   |---|---|
   | `RAILWAY_TOKEN` | the production project token |
   | `RAILWAY_PROJECT_ID` | the Railway project ID |
   | `RAILWAY_SERVICE_ID` | the ID of the *app* service (not PostgreSQL) |
   | `APP_URL` | the public domain, including `https://` |

8. **Deploy**: merge `develop` into `main`. The *Deploy* workflow runs the tests, deploys with the Railway CLI and smoke-tests `/actuator/health`. You can also trigger it from the Actions tab (**Run workflow**).
9. After the first successful start, set `SEED_DEMO_USERS=false` and remove or rotate `SEED_PASSWORD`.

### 14.3 Manual deployment (optional, for testing)

```bash
npm install -g @railway/cli@5.2.0
railway login
railway link        # choose project, production environment, app service
railway up
```

### 14.4 Notes and troubleshooting

- The free plan has a small monthly credit and limited RAM; watch the project **Usage** page.
- Idle services can sleep, so the first request after a pause can be slow.
- Sessions and the login lockout counter live in memory and reset on restart. The scheduled election job does not run while the service sleeps.
- If the deployment never turns healthy, check that `DB_URL` is a JDBC URL with the right host and database name, and that the variable references match the database service's **Variables** tab.
- Read **Build Logs** and **Deploy Logs** in the Railway dashboard for failures.
- Prometheus and Grafana run locally through Docker Compose only; they are not deployed on Railway.

---

## 15. Monitoring (Actuator, Prometheus, Grafana)

- **Actuator** exposes `health`, `info`, `metrics` and `prometheus`. `/actuator/health` is public (no details); the other endpoints require HTTP Basic with `MONITOR_USER` / `MONITOR_PASSWORD`.
- **Prometheus** scrapes `/actuator/prometheus` every 15 s (`monitoring/prometheus.yml`).
- **Grafana** is provisioned automatically with a Prometheus data source and the `PollPulse` dashboard (requests, latency, JVM metrics, login failures, registrations).
- Custom metrics: `pollpulse_login_failures_total`, `pollpulse_registrations_total`.

```bash
docker compose up --build
# Prometheus: http://localhost:9090
# Grafana:    http://localhost:3000   (admin / GRAFANA_ADMIN_PASSWORD)
# Metrics:    http://localhost:8080/actuator/prometheus  (HTTP Basic)
```

![Grafana dashboard](docs/images/grafana-dashboard.png)

---

## 16. Branching Strategy and Git Workflow

| Branch | Purpose | Rules |
|---|---|---|
| `main` | Production; auto-deploys to Railway | Protected; no direct push; merged from `develop` via PR |
| `develop` | Integration branch | Protected; merged from feature branches via PR |
| `feature/<module>-<task>` | One branch per task | Created from `develop`, deleted after merge |
| `hotfix/*` | Urgent production fix | From `main`, merged to `main` and back to `develop` |

**Branch protection** (on `main` and `develop`): pull request required, at least 1 approving review, `build-and-test` status check must pass, branch must be up to date, force pushes and deletion blocked, rules apply to administrators too.

**Commit convention:** `type(scope): short imperative summary` (under 72 characters).

| Type | Use for |
|---|---|
| `feat` | New feature |
| `fix` | Bug fix |
| `test` | Adding or fixing tests |
| `refactor` | Code change without behaviour change |
| `docs` | README or documentation |
| `chore` | Build, config, dependencies |
| `ci` | GitHub Actions changes |

Examples: `feat(auth): add BCrypt password encoder`, `test(election): add invalid state transition tests`, `fix(voting): reject expired ballot token`.

**Pull request rules:** title follows the commit format; description says what changed, how it was tested and links the issue (`Closes #12`); small PRs (under ~400 changed lines); at least one teammate reviews; CI must be green; squash-and-merge into `develop`, regular merge commit from `develop` into `main`.

**Standard cycle:**

```bash
git checkout develop && git pull origin develop
git checkout -b feature/election-state-pattern
git add . && git commit -m "feat(election): add ElectionState interface"
git fetch origin && git rebase origin/develop
git push -u origin feature/election-state-pattern
# open a PR into develop, get a review, wait for green CI, merge
git checkout develop && git pull origin develop
git branch -d feature/election-state-pattern
```

Issues and a project board (To Do, In Progress, In Review, Done) track the work; labels such as `module:auth`, `module:election`, `module:voting`, `type:feature`, `type:bug`, `type:test` are used.

---

## 17. CI Failure and Fix Demo

Required by the lab, kept in the Git history:

1. Branch `feature/ci-failure-demo` created from `develop`.
2. A test assertion was changed on purpose (`test: intentionally break tally test for CI demo`) and pushed in a pull request.
3. GitHub Actions showed a **red check** and the merge button was blocked.
4. The test was fixed (`fix: restore correct tally assertion`) and pushed again.
5. CI turned **green**, the reviewer approved, and the PR was merged.

**Red check (CI failed):**

![CI failed](docs/images/ci-failed.png)

**Green check (CI passed):**

![CI passed](docs/images/ci-passed.png)

---

## 18. Team and Contributions

| Member | Role | Modules | Also responsible for |
|---|---|---|---|
| Member 1 *(name, ID)* | Team Lead | Security and User | Repo setup, branch protection, Docker, CI/CD, Railway deployment, monitoring, global exception handler |
| Member 2 *(name, ID)* | Developer | Election, Position, Candidate, Notification | State and Observer patterns, nomination workflow |
| Member 3 *(name, ID)* | Developer | Voting, Tally, Audit | Chain of Responsibility, Strategy, Factory, Facade patterns, hash chain |

Each member wrote code, tests and documentation for their own module. Individual contributions are visible in the commit history, issues and pull requests.

*(Replace the placeholders with real names and student IDs.)*

---

## 19. Guideline Compliance Checklist

| Requirement | Status | Where |
|---|---|---|
| Spring Security, registration, login/logout, BCrypt, roles | Done | [Security](#6-security) |
| Role-based access (`@PreAuthorize`) and ownership checks | Done | [Security](#6-security), [API](#5-api-endpoints) |
| REST API with status codes and global exception handling | Done | [API](#5-api-endpoints), [Error Handling](#8-error-handling) |
| 5+ controllers; CRUD for 3+ entities | Done | 11 REST controllers; CRUD for User, Election, Position, Candidate |
| PostgreSQL with 6+ tables (1:M, M:1, M:M) | Done (9 tables) | [ER Diagram](#4-er-diagram-and-database-design) |
| Design patterns with justification | Done (State, Observer, Adapter, Chain of Responsibility, Strategy, Factory, Facade) | [Design Patterns](#7-design-patterns-and-justification) |
| 20+ unit tests and 10+ integration tests | Done (126 tests) | [Testing](#11-testing) |
| Dockerfile, docker-compose, environment variables | Done | [Docker](#12-docker), [Env Vars](#10-environment-variables) |
| Branches: `main` (protected), `develop`, `feature/*` | Done | [Branching](#16-branching-strategy-and-git-workflow) |
| GitHub Actions: build, test, deploy | Done | [CI/CD](#13-cicd-pipeline) |
| Public deployment | Done (Railway) | [Deployment](#14-deployment-on-railway) |
| README with architecture, ER diagram, API list, run steps, CI/CD explanation | Done | this file |
| CI failure and fix demonstration | Done | [CI Failure Demo](#17-ci-failure-and-fix-demo) |
| Bonus: Actuator, Prometheus, Grafana | Done | [Monitoring](#15-monitoring-actuator-prometheus-grafana) |
| Bonus: second deployment platform | Railway | [Deployment](#14-deployment-on-railway) |

---

*PollPulse, CSE 3220 Software Engineering Lab.*
