# TribunalTrack

TribunalTrack is a desktop case-management application for Motor Accident Claims
Tribunals (MACT) in India. It follows a claim from registration through statutory
forms, hearings, compensation and award, and the post-award MACAD lifecycle. The
system pairs a JavaFX desktop client with a Spring Boot REST API and a PostgreSQL
database.

## Table of Contents

- [Project Overview](#project-overview)
- [Application Screenshots](#application-screenshots)
- [Features](#features)
- [System Architecture](#system-architecture)
- [Technology Stack](#technology-stack)
- [Project Structure](#project-structure)
- [Database Design](#database-design)
- [API Documentation](#api-documentation)
- [Application Workflow](#application-workflow)
- [Download and Installation](#download-and-installation)
- [Local Development Setup](#local-development-setup)
- [Deployment Architecture](#deployment-architecture)
- [Engineering Decisions](#engineering-decisions)
- [Contributors](#contributors)
- [Project Status and Limitations](#project-status-and-limitations)
- [License](#license)

## Project Overview

### The problem

Motor Accident Claims Tribunals hear claims for injury, death and property damage
arising from road accidents. A single claim produces a large and interlocking set
of records: claim petitions, FIR and investigation papers, medical and mechanical
evidence, statutory forms, notices, hearing minutes, awards, deposits and MACAD
instruments. In many registries these records are tracked across paper files,
spreadsheets and separate registers.

That way of working creates familiar problems:

- Case status is scattered, so staff cannot quickly answer "what is due next?".
- Statutory deadlines and form-routing obligations are easy to miss.
- Compensation and award figures are recomputed by hand and are hard to audit.
- Post-award obligations and MACAD payments are tracked outside the case file.
- Access to sensitive personal and medical data is difficult to scope and audit.

### What TribunalTrack does

TribunalTrack keeps the operational record of a claim in one place. It provides:

- A case registry with parties, vehicles, insurance policies and participants.
- Investigation, medical and mechanical evidence capture.
- Statutory form submission, locking, projection and route-to-copy handling.
- Hearing, notice, order and deadline management with procedural workflow.
- Structured compensation computation, awards, deposits and disbursements.
- Post-award obligation and MACAD instrument tracking.
- Document storage, malware-scan verdicts and versioning.
- Role- and case-scoped authorization with an append-only audit trail.

The desktop client is the primary user interface. A shared backend instance lets
several tribunal users work against one database, while the API remains usable by
other clients where needed.

### Intended users

- Tribunal registrars, clerks and administrative staff.
- Presiding officers and support staff who review case progress.
- Claimants and owners who need access to their own case and statutory copies.
- Insurers and other parties with policy-scoped or case-scoped access.
- System administrators who manage users, roles and reference data.

### Scope

TribunalTrack is an academic final-year engineering project. It models the MACT
process in software and is deployed as a small hosted pilot. It is not an official
government system and does not replace statutory records or legal advice. See
[Project Status and Limitations](#project-status-and-limitations).

## Application Screenshots

These screenshots are taken from the running JavaFX desktop client. The desktop
application connects to the hosted REST API; screenshots were captured during a
local review session.

| Sign in and server selection | Case registry |
| --- | --- |
| ![Sign in screen](docs/screenshots/login.png) | ![Case registry](docs/screenshots/case-registry.png) |
| Sign in, activate a stakeholder account, or change the server address. | Search, filter and open cases from the registry. |

| My work | Workflow and deadlines |
| --- | --- |
| ![My work](docs/screenshots/my-work.png) | ![Workflow and deadlines](docs/screenshots/workflow-deadlines.png) |
| A role-aware work queue for the signed-in user. | Case workflow state, statutory deadlines and extensions. |

| Compensation and awards | Case control tower |
| --- | --- |
| ![Compensation and awards](docs/screenshots/compensation-awards.png) | ![Case control tower](docs/screenshots/case-control-tower.png) |
| Compensation computation, award review and financial controls. | A consolidated view of case activity and pending work. |

## Features

### Case registry and parties

- Register cases with case number, FIR details, accident details and status.
- Record persons, stakeholders, vehicles and insurance policies.
- Assign case participants and bind a participant to a pre-registered person.
- Search and filter the registry, and open a case dashboard.
- Scope registry and case access to the signed-in user's role and assignments.

### Investigation and evidence

- Accident details, site plans and vehicle particulars.
- Mechanical inspection and treatment records.
- Verification reports and evidence records.
- Injury natures and investigation findings used by downstream forms.

### Forms and documentation

- Statutory form submission with validation and submission policy.
- Form locks and projected fields so downstream forms receive consistent data.
- Form copies routed to the responsible party, with idempotent routing.
- Form eligibility checks for claimant- and owner-facing copies.
- PDF rendering of statutory forms with Devanagari font support.
- Received-copy and delivery tracking.

### Hearings and procedural workflow

- Hearing scheduling and examination records.
- Notices, reasoned orders and direction catalogue.
- Workflow transitions, closures and extensions.
- Statutory deadline tracking and extension requests.
- Case closure and revival.

### Compensation and awards

- Structured compensation computation and award drafting.
- Award review, award workspace history and register entries.
- Award deposits, deposit entries and claimant allocations.
- Disbursement payments and payment evidence.
- Finance controls in the award workspace.

### Post-award tracking

- Post-award obligations and compliance logs.
- Appeals, stay management, remand, withdrawal and disposal.
- MACAD schemes, instruments, instrument terms, payments and settlements.

### Documents

- Document upload and version metadata.
- Malware-scan verdicts with a fail-closed policy when a scan is unavailable.
- Visibility controls and document checklist items.
- Storage abstraction with filesystem and PostgreSQL-backed document storage.

### Audit, security and administration

- RS256 access tokens and hashed refresh tokens.
- Role and permission administration.
- Stakeholder account activation with single-use, expiring codes.
- Hash-chained append-only audit log.
- AES-256-GCM encryption of selected stakeholder PII at rest.
- Retention and legal-hold architecture (disabled by default).
- Reference-data administration and health/metrics endpoints.

### Desktop and distribution

- JavaFX client with role-aware navigation and server-address configuration.
- Self-contained Windows and macOS installers built with `jpackage`.
- Tag-driven desktop packaging workflow and a controlled release workflow.
- Shared hosted API with automatic Flyway migration on startup.

## System Architecture

TribunalTrack is a modular monolith. One Spring Boot process exposes a versioned
REST API, and the JavaFX client is a separate process that talks to it over HTTPS.
The backend is the only component that connects to PostgreSQL.

```mermaid
flowchart LR
    subgraph Client[Tribunal user machine]
        UI[JavaFX desktop client]
    end

    subgraph Render[Render Docker runtime]
        API[Spring Boot REST API]
        SEC[Spring Security / JWT]
        JOBS[Scheduled deadline scans]
    end

    subgraph Neon[Neon PostgreSQL 16]
        DB[(Relational schema)]
        DOCS[(Document objects)]
    end

    UI -- HTTPS / JSON --> API
    UI -- Bearer access token --> API
    API --- SEC
    API --- JOBS
    API -- JDBC over TLS --> DB
    API -- JDBC over TLS --> DOCS
```

### Request flow

1. The desktop client sends an HTTPS request with a Bearer access token.
2. Spring Security validates the RS256 token and resolves the caller's authorities.
3. The controller validates the request and delegates to an application service.
4. The service applies domain rules and calls a persistence adapter.
5. The adapter reads or writes PostgreSQL through JPA or JDBC.
6. The response is serialized as JSON; validation and domain failures are returned
   as RFC 7807 problem details.

### Authentication and authorization

- Login returns a short-lived RS256 access token and a refresh token.
- Refresh tokens are opaque, high-entropy values stored only as SHA-256 hashes.
- Authorities are embedded in the access token and checked per endpoint.
- Case-scoped participants can see only the cases assigned to them.
- Stakeholder accounts activate with a single-use, expiring code.
- Production keys are mounted as files and never baked into the image.

### Persistence

- Flyway owns the schema; Hibernate runs with `ddl-auto: validate`.
- Migrations `V1`–`V35` are applied at startup.
- Documents can be stored in memory (default for local tests), on a filesystem
  volume, or in PostgreSQL; the hosted deployment uses PostgreSQL-backed document
  storage.
- The audit log is hash-chained and append-only.

### Deployment

- The backend is packaged as a multi-stage Docker image and deployed on Render.
- PostgreSQL is hosted on Neon.
- The desktop installers bundle a Java runtime and default to the hosted API.

## Technology Stack

| Layer | Technology | Notes |
| --- | --- | --- |
| Desktop UI | JavaFX 17.0.19 (controls, graphics, FXML) | Separate Gradle build under `frontend/` |
| Desktop language | Java 17 | `jpackage` bundles a trimmed runtime |
| Desktop HTTP/JSON | JDK `HttpClient`, Jackson 2.17.2 | No third-party HTTP client |
| Backend | Spring Boot 4.1.0, Java 17 | REST, validation, security, Actuator |
| Persistence | Spring Data JPA, Hibernate, HikariCP | `ddl-auto: validate` |
| Database | PostgreSQL 16, Flyway `V1`–`V35` | Direct connection on Neon |
| Security | Spring Security, JJWT 0.12.6 | RS256 access tokens, hashed refresh tokens |
| Mapping | MapStruct 1.6.3, Lombok | DTO/entity mapping |
| PDF/forms | Apache PDFBox 3.0.5 | Statutory form rendering |
| Scheduling | ShedLock 6.10.0 | Multi-instance-safe deadline scans |
| Observability | Actuator, Micrometer, Prometheus registry | Health, metrics, business counters |
| Build | Gradle wrapper | Backend and frontend builds are independent |
| Containerization | Docker multi-stage build | Non-root runtime user |
| Cloud | Render (API), Neon (PostgreSQL) | Free-tier pilot configuration |
| CI/CD | GitHub Actions | CI, tag packaging, manual release publish |
| Packaging | JDK `jpackage` | Windows `.exe`, macOS `.dmg` |
| Testing | JUnit 5, Spring Boot Test, Testcontainers | PostgreSQL integration tests |

### Why these choices

- **Spring Boot** provides the web, security, validation and persistence stack in
  one runtime and keeps the deployment to a single container.
- **PostgreSQL** handles relational case data and, in the hosted deployment, document
  bytes, which simplifies the free-tier topology.
- **Flyway** gives an explicit, reviewable schema history instead of runtime DDL.
- **JavaFX** produces a native desktop application that works offline from the
  browser and can be packaged as a normal installer.
- **`jpackage`** lets the installers ship their own Java runtime, so users do not
  need a separate JDK.
- **Render and Neon** provide a low-cost hosted pilot without managing servers.

## Project Structure

```text
tribunal-track-server/
├── build.gradle                 # Spring Boot build
├── Dockerfile                   # Multi-stage backend image
├── render.yaml                  # Render service definition
├── src/
│   ├── main/java/com/tribunaltrack/
│   │   ├── appeal/              # Appeals and stay management
│   │   ├── audit/               # Hash-chained audit log
│   │   ├── caseregistry/        # Cases, persons, parties, vehicles, policies
│   │   ├── compensation/        # Compensation and awards
│   │   ├── documents/           # Document storage and scanning
│   │   ├── forms/               # Statutory forms, copies and projection
│   │   ├── identity/            # Users, roles, authentication
│   │   ├── investigation/       # Investigation and evidence
│   │   ├── notification/        # Durable notification outbox
│   │   ├── postaward/           # Post-award obligations
│   │   ├── procedural/          # Hearings, notices, orders
│   │   ├── reference/           # Reference master data
│   │   ├── retention/           # Retention and legal holds
│   │   ├── shared/              # Config, security, errors, observability
│   │   ├── workbench/           # Work queues and dashboard
│   │   └── workflow/            # Workflow, deadlines, closures
│   ├── main/resources/
│   │   ├── db/migration/        # Flyway migrations V1–V35
│   │   └── application.yml
│   └── test/                    # Backend unit and integration tests
├── frontend/
│   ├── build.gradle             # JavaFX build and jpackage tasks
│   └── src/main/java/com/tribunaltrack/desktop/
│       ├── api/                 # Typed API clients
│       ├── auth/                # Token and capability handling
│       ├── config/              # Server-address configuration
│       └── ui/                  # Screens and controllers
├── docs/                        # Architecture, API, DB, deployment, operations
├── scripts/                     # Local run, backup, restore, secret scan
└── .github/workflows/           # CI and desktop release automation
```

Each backend bounded context follows the same internal layering:

- `api` — REST controllers and request/response DTOs.
- `app` — application services and transaction boundaries.
- `domain` — entities, value objects and domain rules.
- `infra` — JPA/JDBC adapters, repositories and external integrations.

## Database Design

PostgreSQL 16 is the system of record. Flyway migrations define the schema and
Hibernate only validates it. The full schema, including all 60 tables and their
constraints, is documented in [docs/DATABASE.md](docs/DATABASE.md) and
[docs/DATA_DICTIONARY.md](docs/DATA_DICTIONARY.md).

The diagram below shows the main operational relationships. Audit, notification,
ShedLock and reference-data tables are omitted for readability.

```mermaid
erDiagram
    ROLES ||--o{ USERS : assigns
    ROLES ||--o{ ROLE_PERMISSIONS : grants
    PERMISSIONS ||--o{ ROLE_PERMISSIONS : contains
    USERS ||--o{ REFRESH_TOKENS : owns
    USERS ||--o{ CASE_PARTICIPANTS : assigned
    CASES ||--o{ CASE_PARTICIPANTS : scopes
    CASES ||--o{ PERSONS : records
    PERSONS ||--o{ CASE_STAKEHOLDERS : participates
    CASES ||--o{ CASE_STAKEHOLDERS : links
    CASES ||--o{ VEHICLES : involves
    CASES ||--o{ INSURANCE_POLICIES : covers
    CASES ||--o{ ACCIDENT_DETAILS : has
    CASES ||--o{ FORM_SUBMISSIONS : files
    FORM_SUBMISSIONS ||--o{ FORM_COPIES : routes
    CASES ||--o{ STATUTORY_DEADLINES : tracks
    STATUTORY_DEADLINES ||--o{ EXTENSION_REQUESTS : extends
    CASES ||--o{ HEARINGS : schedules
    CASES ||--o{ COMPENSATION_COMPUTATIONS : computes
    COMPENSATION_COMPUTATIONS ||--o{ AWARDS : supports
    AWARDS ||--o{ AWARD_DEPOSITS : receives
    AWARDS ||--o{ CLAIMANT_ALLOCATIONS : allocates
    AWARDS ||--o{ MACAD_SCHEMES : protects
    AWARDS ||--o{ MACAD_INSTRUMENTS : schedules
    MACAD_INSTRUMENTS ||--o{ MACAD_PAYMENTS : receives
```

Key design points:

- Cases are the aggregate root for parties, evidence, forms, workflow and financial
  records.
- Participant and stakeholder tables connect a person to a case with an explicit
  role and access scope.
- Award records reference compensation computations so the financial trail remains
  traceable.
- Money is stored with explicit numeric precision; monetary columns are never
  represented as floating point.
- PII columns use application-level AES-256-GCM conversion with domain-separated
  associated data.
- The audit table is append-only and hash-chained.

## API Documentation

The API is versioned under `/api/v1` and returns JSON. The complete endpoint
reference — 178 endpoints across 29 controllers, with methods, paths, required
authorities and handler names — is in [docs/API.md](docs/API.md).

### Authentication

```http
Authorization: Bearer <access-token>
Content-Type: application/json
```

Public endpoints:

- `POST /api/v1/auth/login`
- `POST /api/v1/auth/refresh`
- `POST /api/v1/stakeholder-activations/activate`
- `/actuator/health`

Every other endpoint requires a Bearer access token. A missing or invalid token
returns `401`; an authenticated caller without the required authority returns
`403`.

### Endpoint groups

| Domain | Representative endpoints |
| --- | --- |
| Auth | `POST /api/v1/auth/login`, `POST /api/v1/auth/refresh` |
| Cases | `GET/POST /api/v1/cases`, `GET /api/v1/cases/{id}/dashboard` |
| Participants | `GET/POST /api/v1/cases/{caseId}/participants` |
| Vehicles and policies | `GET/POST /api/v1/cases/{caseId}/vehicles`, `.../insurance-policies` |
| Forms | `POST /api/v1/cases/{caseId}/forms/{formCode}/submit`, `GET .../pdf` |
| Workflow | `PATCH /api/v1/cases/{caseId}/workflow/transition`, `.../close` |
| Hearings | `GET/POST /api/v1/cases/{caseId}/hearings` |
| Compensation | `POST /api/v1/cases/{caseId}/compensation/compute` |
| Awards | `POST /api/v1/cases/{caseId}/awards`, `.../deposits` |
| Documents | `POST /api/v1/cases/{caseId}/documents`, `GET .../content` |
| Appeals | `POST /api/v1/cases/{caseId}/appeals`, `PATCH /api/v1/appeals/{id}/stay` |
| Audit | `GET /api/v1/audit` |
| Administration | `GET/POST /api/v1/admin/users`, `.../roles`, `.../retention/legal-holds` |

### Representative request

```http
POST /api/v1/cases
Authorization: Bearer <access-token>
Content-Type: application/json

{
  "caseNumber": "MACT/2026/0142",
  "firNumber": "FIR-0142/2026",
  "accidentDate": "2026-09-18",
  "status": "REGISTERED"
}
```

### Error handling

Errors follow RFC 7807 problem details:

```json
{
  "type": "about:blank",
  "title": "Validation failed",
  "status": 400,
  "detail": "Case number is required",
  "instance": "/api/v1/cases"
}
```

| Status | Meaning |
| --- | --- |
| `400` | Validation or malformed request |
| `401` | Missing or invalid access token |
| `403` | Authenticated but not authorized |
| `404` | Resource not found |
| `409` | Conflict, such as a duplicate case number |
| `422` | Domain rule violation |
| `500` | Unexpected server error |

Swagger UI is available at `/swagger-ui.html` when
`SPRINGDOC_SWAGGER_UI_ENABLED=true`. It is disabled in the hosted production
configuration.

## Application Workflow

A claim moves through the following operational stages. Not every case uses every
stage, and transitions are guarded by role and case access.

```mermaid
flowchart LR
    A[Register case] --> B[Record parties and policies]
    B --> C[Capture investigation and evidence]
    C --> D[File statutory forms]
    D --> E[Track deadlines and hearings]
    E --> F[Compute compensation]
    F --> G[Review and publish award]
    G --> H[Record deposits and allocations]
    H --> I[Track post-award obligations]
    I --> J[MACAD instruments and payments]
    G --> K[Appeal or stay]
    K --> G
```

### Frontend and backend interaction

```mermaid
sequenceDiagram
    participant User
    participant Desktop as JavaFX client
    participant API as Spring Boot API
    participant DB as PostgreSQL

    User->>Desktop: Open case
    Desktop->>API: GET /api/v1/cases/{id}
    API->>API: Validate token and authority
    API->>DB: Load case aggregate
    DB-->>API: Case data
    API-->>Desktop: JSON response
    Desktop-->>User: Render workspace

    User->>Desktop: Submit form
    Desktop->>API: POST /api/v1/cases/{id}/forms/{code}/submit
    API->>API: Validate form and routing rules
    API->>DB: Save submission, locks and copies
    API->>DB: Append audit entry
    API-->>Desktop: Submission result
    Desktop-->>User: Show confirmation and copies
```

### Case lifecycle

1. **Registration** — create the case, FIR details and accident details.
2. **Party setup** — record persons, stakeholders, vehicles and insurance policies.
3. **Investigation** — add site plans, inspections, treatment records and reports.
4. **Forms** — file and route statutory forms; lock form data where required.
5. **Procedural** — schedule hearings, issue notices, record orders and track
   statutory deadlines and extensions.
6. **Compensation** — compute compensation and build the award record.
7. **Award** — review the award, record deposits and allocate to claimants.
8. **Post-award** — track obligations, compliance and MACAD instruments/payments.
9. **Appeal** — record appeals, stays, remands and disposal where applicable.

## Download and Installation

Official desktop installers are attached to the
[TribunalTrack Desktop 1.0.0 release](https://github.com/kapil3771/tribunaltrack/releases/tag/desktop-v1.0.0).
Each installer bundles a Java runtime and connects to the hosted API at
`https://tribunaltrack-api.onrender.com`.

| Platform | Asset | SHA-256 |
| --- | --- | --- |
| Windows x64 | [TribunalTrack-1.0.0-windows-x64.exe](https://github.com/kapil3771/tribunaltrack/releases/download/desktop-v1.0.0/TribunalTrack-1.0.0-windows-x64.exe) | `55b014f5f61beb5386cf0fbb2e9873930b09870be2e71ef69b68feba4a8ba4b8` |
| macOS Apple Silicon | [TribunalTrack-1.0.0-macos-arm64.dmg](https://github.com/kapil3771/tribunaltrack/releases/download/desktop-v1.0.0/TribunalTrack-1.0.0-macos-arm64.dmg) | `c5f14fa21ea8fb9c1ec23daae12759faaf267075ba84195e29b5dc64e69c3e8e` |
| macOS Intel | [TribunalTrack-1.0.0-macos-x64.dmg](https://github.com/kapil3771/tribunaltrack/releases/download/desktop-v1.0.0/TribunalTrack-1.0.0-macos-x64.dmg) | `2ff7c8be861f90f93032fbca113c4244474311096290a08d85eb67c8ec35c0cf` |

Verify an asset before installing:

```sh
shasum -a 256 TribunalTrack-1.0.0-macos-arm64.dmg
# Windows PowerShell
Get-FileHash .\TribunalTrack-1.0.0-windows-x64.exe -Algorithm SHA256
```

### Windows

1. Download the `.exe` installer.
2. Run it and follow the installer prompts. The installer is a per-user install
   and creates a Start-menu shortcut.
3. Launch TribunalTrack and sign in with an account issued by the deployment
   administrator.

### macOS (Apple Silicon and Intel)

1. Download the `.dmg` matching the machine's architecture.
2. Open the disk image and drag TribunalTrack into Applications.
3. On first launch, macOS may ask you to confirm opening an application from an
   unidentified developer. Use **System Settings → Privacy & Security** to allow
   it if your organization permits.
4. Launch TribunalTrack and sign in.

### First sign-in

Use **Server settings…** on the sign-in screen to confirm the API address. For the
hosted deployment, use `https://tribunaltrack-api.onrender.com`. If you received a
one-time activation code, choose **Activate account…** first. See the
[desktop workflow guide](docs/desktop-workflow.md) for a walkthrough.

> The hosted API runs on a free Render instance. It sleeps after a period without
> traffic, so the first request after idle time can take longer than usual. The
> [health endpoint](https://tribunaltrack-api.onrender.com/actuator/health) reports
> `UP` once the service is awake.

## Local Development Setup

### Prerequisites

- JDK 17 (Temurin or equivalent) with `jpackage` for installer builds.
- Docker Desktop or another Docker engine for Testcontainers integration tests.
- PostgreSQL 16, or Docker Compose for a local database.
- Gradle is not required; use the checked-in wrapper.

### Clone

```sh
git clone https://github.com/kapil3771/tribunaltrack.git
cd tribunaltrack
```

### Environment variables

Copy `.env.example` to `.env` and replace every placeholder. `.env` is ignored by
Git and must never be committed.

```sh
cp .env.example .env
```

Required backend configuration:

| Variable | Purpose |
| --- | --- |
| `DB_URL` | JDBC URL, e.g. `jdbc:postgresql://localhost:5432/tribunaltrack` |
| `DB_USERNAME` | Database user |
| `DB_PASSWORD` | Database password |
| `PII_ENCRYPTION_KEY` | Base64 of exactly 32 random bytes |
| `JWT_PRIVATE_KEY_LOCATION` | PKCS#8 PEM private key resource |
| `JWT_PUBLIC_KEY_LOCATION` | X.509 PEM public key resource |

Generate a local PII key and key pair:

```sh
openssl rand -base64 32
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out .local-keys/jwt-private.pem
openssl rsa -pubout -in .local-keys/jwt-private.pem -out .local-keys/jwt-public.pem
```

`.local-keys/` and `secrets/` are git-ignored.

### Database

Start a local PostgreSQL 16 instance with Docker Compose:

```sh
docker compose up -d postgres
```

Flyway runs automatically when the backend starts. Hibernate validates the schema
but does not create it.

### Backend

```sh
./gradlew bootRun
```

The default port is `8080`. To use `8081` and provision a demo administrator:

```sh
SERVER_PORT=8081 ./scripts/run-local.sh
```

Health and API documentation:

```sh
curl http://localhost:8081/actuator/health
open http://localhost:8081/swagger-ui/index.html
```

### Frontend

The desktop client has its own Gradle build and wrapper:

```sh
cd frontend
./gradlew run          # macOS / Linux
gradlew.bat run        # Windows
```

The development client defaults to `http://localhost:8081`. Change the address
with **Server settings…**, `TRIBUNALTRACK_API_BASE_URL`, or
`-Dtribunaltrack.api.baseUrl=...`.

### Build and test

```sh
# Backend
./gradlew clean build

# Frontend
cd frontend && ./gradlew clean build
```

The backend test suite includes PostgreSQL Testcontainers integration tests, so a
running Docker engine is required. The suite covers unit, controller, security,
repository, migration and audit behaviour. The frontend suite covers API clients,
token/capability handling and UI presentation helpers.

### Docker

Build and run the backend image:

```sh
docker build -t tribunaltrack:local .
docker run --rm -p 8080:8080 \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5432/tribunaltrack \
  -e DB_USERNAME=tribunaltrack \
  -e DB_PASSWORD=change-me \
  -e PII_ENCRYPTION_KEY="$(openssl rand -base64 32)" \
  -e JWT_PRIVATE_KEY_LOCATION=file:/run/secrets/jwt-private.pem \
  -e JWT_PUBLIC_KEY_LOCATION=file:/run/secrets/jwt-public.pem \
  tribunaltrack:local
```

### Troubleshooting

| Symptom | Likely cause |
| --- | --- |
| `Schema-validation: missing table` | Flyway did not run, or the database is empty and unreachable |
| `PII_ENCRYPTION_KEY must be 32 bytes` | The key is not Base64 of exactly 32 bytes |
| Tests fail to start containers | Docker is not running, or the socket path is wrong |
| Desktop cannot reach the API | Server address is wrong, or the free Render instance is asleep |
| `401` on every request | Access token expired; sign in again or refresh |
| `403` on a case | The account lacks the authority or is not assigned to the case |

## Deployment Architecture

### Backend container

The root `Dockerfile` is a multi-stage build:

- A pinned Temurin 17 JDK stage builds the executable Spring Boot jar.
- A pinned Temurin 17 JRE stage runs as the unprivileged user `10001`.
- Runtime configuration is supplied through environment variables and mounted
  secret files; no secrets are baked into the image.
- A `full` target also includes the JavaFX client and a browser viewer for demo
  use; the default target is the server image used by Render.

### Render

`render.yaml` defines a Docker service named `tribunaltrack-api` in Singapore on
the free plan. It uses `/actuator/health` as the health check and reads database,
PII and key configuration from environment variables and mounted secret files.
Render can redeploy automatically when `main` receives a new push.

### Neon

Neon hosts the PostgreSQL 16 database. The API connects with a direct JDBC URL and
uses HikariCP for pooling. Flyway applies migrations on startup. Database
credentials live only in Render's environment configuration and must never be
committed.

### Desktop connection

The JavaFX client stores the server address per operating-system user. Packaged
installers default to `https://tribunaltrack-api.onrender.com`; the address can be
overridden at build time or at runtime with environment variables or JVM
properties.

### GitHub Actions and releases

| Workflow | Trigger | Purpose |
| --- | --- | --- |
| `ci.yml` | Push or pull request to `main` | Secret scan, compile, test, verify Flyway migrations |
| `desktop-packages.yml` | Push of a `desktop-v*` tag, or manual | Build Windows, macOS ARM64 and macOS x64 installers |
| `publish-desktop-release.yml` | Manual, with a build run ID | Verify tagged artifacts and publish the GitHub release |

The release workflow validates the tagged build and the installers before creating
a release. It does not delete or overwrite existing releases.

### Secrets

Never commit:

- database URLs, usernames or passwords;
- JWT private keys or PII encryption keys;
- `.env`, `.local-keys/`, `secrets/` or uploaded document data;
- raw QA evidence or local database dumps.

Run the repository secret scan before pushing:

```sh
bash scripts/secret-scan.sh
```

## Engineering Decisions

- **Modular monolith with bounded contexts.** Packages are split by business
  domain (`caseregistry`, `forms`, `workflow`, `compensation`, ...), each with
  `api`, `app`, `domain` and `infra` layers. This keeps boundaries explicit while
  deploying as one process.
- **Flyway-owned schema.** Migrations are reviewed as code and Hibernate only
  validates the result. This avoids accidental schema drift between environments.
- **DTOs at the API boundary.** Controllers accept and return DTOs; entities are
  not serialized directly. MapStruct keeps mapping code explicit.
- **Problem-detail errors.** Validation and domain failures use RFC 7807 so clients
  get consistent, machine-readable errors without stack traces.
- **Token-based, stateless security.** Access tokens carry authorities; refresh
  tokens are hashed at rest. This avoids server-side sessions.
- **PII encryption at rest.** Selected personal fields are encrypted with
  AES-256-GCM and domain-separated associated data, so ciphertext cannot be moved
  between fields.
- **Append-only audit.** Audit entries are hash-chained, and retention actions are
  themselves audited.
- **Fail-closed document scanning.** Uploads are rejected when the configured
  scanner reports infection or is unavailable.
- **Storage-agnostic documents.** A storage abstraction supports filesystem and
  PostgreSQL backends, which lets a small deployment run without object storage.
- **ShedLock for scheduled work.** Deadline scans and notification relays use
  database locks so multiple instances do not duplicate work.
- **Independent frontend build.** The JavaFX client has its own Gradle project, so
  desktop packaging does not pull in backend dependencies.

Trade-offs are deliberate: the single-process design keeps operations simple for a
small pilot, but it is not a horizontally scaled multi-service architecture.
PostgreSQL-backed document storage reduces infrastructure but shares database
capacity with operational data. The free hosted tier is suitable for synthetic
pilot data, not for a large production registry.

## Contributors

| Contributor | GitHub | Responsibility |
| --- | --- | --- |
| Kapil Pravin Marathe | [@kapil3771](https://github.com/kapil3771) | Spring Boot backend, domain model, database, security and deployment |
| Rohita Oswal | [@rohitaoswal](https://github.com/rohitaoswal) | JavaFX desktop frontend, screens and API integration |
| Mahima Patle | [@Mahima1485](https://github.com/Mahima1485) | Desktop packaging, installers and release build work |

Attribution follows the project's Git authorship and documented responsibilities.
Reconstructed historical commits are recorded in
[GIT_HISTORY_RECOVERY_REPORT.md](GIT_HISTORY_RECOVERY_REPORT.md).

## Project Status and Limitations

### Status

- The backend implements the core MACT lifecycle: registration, parties,
  investigation, forms, workflow, hearings, compensation, awards, post-award,
  appeals, documents, audit and administration.
- The JavaFX client covers the main operational screens and connects to the hosted
  API.
- Windows and macOS installers are published for version 1.0.0.
- Backend and frontend test suites are included in the repository.
- The hosted deployment uses Render and Neon free tiers.

### Known limitations

- **Not an official system.** TribunalTrack is an academic project and does not
  replace statutory records, court processes or legal advice.
- **Reference data and statutory formulas are not independently verified.** Form
  field sets, legal formulas and reference values are implemented from the project
  documents and have not been certified for statutory correctness.
- **Free-tier hosting.** The Render service sleeps when idle, and Neon has storage
  and compute limits. This configuration is intended for a small synthetic-data
  pilot.
- **Default document storage is in-memory.** Select `filesystem` with a persistent
  root, or `postgresql`, to keep uploads across restarts.
- **Retention is disabled by default.** The retention and legal-hold architecture
  exists, but no retention period has been approved and no destructive retention
  runs unless explicitly enabled.
- **Notification delivery is local.** The outbox is durable and replayable, but the
  external STOMP/RabbitMQ relay is not implemented and there is no live broker
  integration test.
- **External integrations are adapter boundaries only.** VAHAN/Registering-Authority
  verification, production bank/payment rails, MinIO and a production antivirus
  scanner are not wired to live services. The application records evidence supplied
  by an authorised actor.
- **Some MACAD sub-workflows are not modelled.** Court-authorised premature
  closure/partial release, nominee/death handling, and TDS/Form 15G–15H tracking are
  not implemented. Scheduled payments, reconciliation and maturity/settlement are
  implemented.
- **Award register and award-computation forms are incomplete.** Form XVIII stores
  five fields, and Forms XV/XVI/XVII are not generated from award data yet.
- **Per-form statutory validation is partial.** Forms enforce structure and
  prerequisites, but not the full per-field statutory schema.
- **Some legal questions remain open.** Where authoritative sources were
  insufficient, behaviour is configurable rather than hard-coded; see
  [docs/decisions/LEGAL_QUESTIONS.md](docs/decisions/LEGAL_QUESTIONS.md).
- **Container builds are not byte-for-byte reproducible.** Base images are pinned,
  but dependency downloads and jar timestamps are not normalized.
- **No production monitoring stack.** Actuator and Prometheus metrics are exposed,
  but no Prometheus server or alerting stack is deployed.
- **Swagger is disabled in production.** Use `docs/API.md` for the endpoint
  reference.
- **Single-instance assumptions.** ShedLock protects scheduled work, but the pilot
  is not load-tested for a large concurrent registry.
- **Public pilot data.** Use synthetic cases on the public free-tier deployment.
- **No license assigned.** See below.

### Possible future work

These are not implemented:

- Object storage and a managed malware-scanning service for documents.
- A live notification broker and delivery channels.
- External agency and payment integrations.
- A production monitoring and alerting stack.
- Approved retention and data-subject-request procedures.
- Multi-instance deployment hardening and load testing.

## License

No open-source license is currently assigned to this repository. The source is
shared for academic review and collaboration only. Do not redistribute or reuse it
without permission from the project contributors. A license should be chosen and
added with the contributors' agreement.

