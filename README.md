# Employee Management System

A role-based HR and workforce management **REST API** built with Java 21, Spring Boot, Spring Security, PostgreSQL and Liquibase. This repository contains the backend API. The React application and reactive API gateway are maintained in separate repositories; gateway implementation notes and local integration support are documented here.

> **Project status: IN PROGRESS.** Development is integrated through `develop`. Changes are delivered through reviewed pull requests and must pass the applicable CI and Docker checks. A green CI run does not establish production readiness.

## Architecture

The React client calls the API gateway, which forwards authorized requests to the Spring MVC backend. The backend remains authoritative for account state, resource ownership and authorization.

```mermaid
flowchart TD
    C[React Client] --> G[Reactive API Gateway]
    G -->|JWT and route policy| API[Spring Boot REST API]
    API --> SEC[Spring Security]
    SEC --> CTRL[REST Controllers]
    CTRL --> SVC[Service Layer]
    SVC --> REPO[Spring Data JPA]
    REPO --> DB[(PostgreSQL)]
    MIG[Liquibase Changelog] --> DB
    G --> REDIS[(Redis)]
```

- Frontend: [ems_frontend](https://github.com/robinmwaniki/ems_frontend)
- Gateway integration notes: [gateway/README.md](gateway/README.md)
- Separately maintained gateway implementation: [ems-gateway](https://github.com/robinmwaniki/ems-gateway)
- Current delivery record: [docs/PROJECT_STATUS.md](docs/PROJECT_STATUS.md)
- External testing and release gates: [docs/RELEASE_READINESS_73_83_85.md](docs/RELEASE_READINESS_73_83_85.md)
- Database migration and cutover procedure: [docs/DATABASE_MIGRATIONS.md](docs/DATABASE_MIGRATIONS.md)
- Production configuration guardrails: [docs/PRODUCTION_CONFIGURATION.md](docs/PRODUCTION_CONFIGURATION.md)
- Provider-neutral deployment and staging smoke tests: [docs/DEPLOYMENT_AND_SMOKE_TESTS.md](docs/DEPLOYMENT_AND_SMOKE_TESTS.md)

## Functional scope

- Employee, department and user administration.
- Attendance and leave workflows.
- Payroll records, payslips and statutory payroll data.
- Announcements, notifications and performance records.
- Reporting, PDF responses and system activity logs.
- JWT authentication, request validation, DTOs and role-based/resource-level authorization.
- PostgreSQL persistence with Liquibase-managed schema changes.

## Technology

| Area | Technology |
| --- | --- |
| Language | Java 21 |
| Backend | Spring Boot 4.1.1, Spring MVC REST |
| Security | Spring Security, JJWT |
| Persistence | Spring Data JPA, Hibernate |
| Database | PostgreSQL |
| Migrations | Liquibase |
| Gateway | Spring Cloud Gateway WebFlux, Redis, Resilience4j |
| API docs | Springdoc OpenAPI |
| Operations | Spring Boot Actuator, Micrometer |
| Build | Maven Wrapper, Docker, Docker Compose |
| Tests | JUnit, Spring Boot Test, PostgreSQL Testcontainers |

## Local development

### Prerequisites

- Git
- Java 21
- Docker Engine and Docker Compose plugin

### Configure environment

Create a local `.env` file (never commit it). The Compose stack requires database credentials, a JWT signing key and a gateway management key.

```dotenv
DB_USERNAME=ems
DB_PASSWORD=replace-with-a-strong-local-password
JWT_SECRET=REPLACE_WITH_BASE64_ENCODED_32_BYTE_OR_LONGER_SECRET
JWT_EXPIRATION_MS=3600000
EMS_MANAGEMENT_API_KEY=replace-with-a-long-random-secret
CORS_ALLOWED_ORIGIN=http://localhost:5173
EMS_CORS_ALLOWED_ORIGINS=http://localhost:3000,http://localhost:5173
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=
MAIL_PASSWORD=
```

Generate secrets locally rather than reusing the examples:

```bash
openssl rand -base64 48
```

### Start the local stack

```bash
git clone https://github.com/robinmwaniki/employment-management-system.git
cd employment-management-system
docker compose up --build
```

The Compose stack starts the local PostgreSQL, backend, Redis and gateway integration components defined in this repository's Compose configuration. The independently maintained gateway repository remains the source of truth for the separately deployed gateway service. Check the service health endpoints/logs before testing requests. Stop it with `docker compose down`. Use `docker compose down -v` only when you intentionally want to delete local database and upload volumes.

## Configuration reference

| Variable | Required | Purpose |
| --- | --- | --- |
| `DB_URL` | Yes outside Compose | PostgreSQL JDBC URL |
| `DB_USERNAME`, `DB_PASSWORD` | Yes | Database credentials |
| `JWT_SECRET` | Yes outside local dev profile | Base64 HMAC signing key (at least 256 bits) |
| `JWT_AUDIENCE` | No (`ems-api`) | Required audience claim for backend and gateway token validation |
| `EMS_MANAGEMENT_API_KEY` | Gateway | Protects gateway management endpoints |
| `CORS_ALLOWED_ORIGIN` | No | Backend allowed browser origin |
| `EMS_CORS_ALLOWED_ORIGINS` | Gateway | Gateway allowed browser origins |
| `PORT` | No | Backend HTTP port; defaults to 8080 |
| `JWT_EXPIRATION_MS` | No | JWT lifetime in milliseconds |
| `MAIL_HOST`, `MAIL_PORT` | No | SMTP server settings |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | No | SMTP credentials |
| `SENTRY_DSN` | No | Error-reporting DSN; disabled when empty |
| `SWAGGER_ENABLED` | No | Enables OpenAPI/Swagger in trusted environments |

Gmail SMTP setup, Google App Password instructions and Render environment-variable names are documented in [docs/GMAIL_SMTP_SETUP.md](docs/GMAIL_SMTP_SETUP.md). Never commit SMTP credentials.

The backend also supports environment-based Hikari pool sizing and tracing settings. See `application.yml` and the deployment configuration for the complete list. When the `prod` profile starts, automated validation rejects missing database/JWT settings, weak or development JWT keys, local database URLs, non-HTTPS CORS origins and enabled Swagger. See [docs/PRODUCTION_CONFIGURATION.md](docs/PRODUCTION_CONFIGURATION.md). Supply production secrets through the host's secret manager, not source control or frontend build variables.

## Public resource identifiers

Externally addressable EMS resources expose stable, immutable `publicId` UUIDs while retaining their existing BIGINT primary keys and foreign keys internally. The additive UUID contract covers employees, departments, users, attendance records, leave requests, payroll records, performance reviews, announcements, notifications, access bundles and access roles. Company profile is a singleton and does not require a resource-ID route; permission codes and compatibility role codes remain their own stable identifiers.

UUID lookup and mutation routes are available alongside legacy numeric routes where the resource supports those operations. Employee-scoped collection routes derive ownership from the authenticated principal. UUIDs are identifiers only: they are not authentication secrets, JWT identity claims or permission grants.

- [Complete UUID route contract and request examples](docs/API_PUBLIC_UUID_ROUTES.md)
- [Entity, endpoint and migration inventory](docs/API_PUBLIC_UUID_INVENTORY.md)

The Liquibase UUID changesets backfill existing rows, enforce unique non-null UUID values and supply database defaults for new rows. They do not replace numeric primary keys or foreign keys. Existing numeric routes and request fields remain during the compatibility period. Do not remove compatibility routes until all downstream clients and the production release contract have been verified.
## Database migrations

Liquibase is the only active schema migration engine. Changesets are under `src/main/resources/db/changelog/`; the master changelog is `db.changelog-master.xml`. Hibernate uses `ddl-auto: validate` and must not create or update the schema.

Existing Flyway-managed databases must be at successful Flyway V7 before the documented cutover. The Liquibase changelog records the existing migrations as executed without replaying their SQL and retains `flyway_schema_history` for audit purposes. Do not remove that history table. Read [docs/DATABASE_MIGRATIONS.md](docs/DATABASE_MIGRATIONS.md) and verify the process against a production-like database copy before any production rollout.

## Security and access-control model

EMS retains the compatibility roles `ROLE_ADMIN`, `ROLE_HR_MANAGER` and `ROLE_EMPLOYEE`, while introducing permission-based authorization:

- **Permissions** use the `domain.action` convention (for example `employee.read`, `leave.approve` and `payroll.generate`).
- **Access bundles** group permissions into reusable sets.
- **Access roles** combine one or more bundles and can be assigned to users. Users may hold multiple roles.
- **Composition is additive:** effective custom permissions are the union of all assigned roles and bundles. There is no explicit deny override; a permission granted by any assigned role remains effective.
- **Role assignment** replaces a user's custom-role set while preserving built-in compatibility roles. Administrators cannot change their own role assignments or modify roles/bundles assigned to themselves.
- **Revocation is request-time:** the backend reloads persisted assignments for every authenticated request and does not trust JWT permission claims as grants. Removing the last source of a permission or disabling an account takes effect on the next request with the same otherwise-valid token.
- **Backend authorization** is the security boundary. Hiding a frontend control is not authorization; protected API operations must enforce permissions server-side.

See [docs/AUTHORIZATION_MODEL.md](docs/AUTHORIZATION_MODEL.md) for composition, assignment and audit semantics, and [docs/AUTHORIZATION_ENDPOINT_MATRIX.md](docs/AUTHORIZATION_ENDPOINT_MATRIX.md) for the route-by-route policy inventory. Both documents track ongoing work under [issue #151](https://github.com/robinmwaniki/employment-management-system/issues/151); they do not claim that every route has completed individual integration coverage.

API clients authenticate with a bearer token:

```http
Authorization: Bearer <access-token>
```

The gateway provides defense-in-depth JWT and route checks. The backend remains authoritative and rechecks current user state, resource ownership and permissions. Never log or commit credentials, tokens, cookies, employee PII or payroll data.

The permission catalogue, built-in bundles and role-to-user backfill are represented in Liquibase changesets `008` and `009`. New permission codes require reviewed Liquibase changesets. Keep this rollout marked IN PROGRESS until all issue #151 acceptance criteria and verification gates are complete.

## Testing

Run the automated suite with Java 21 and Docker available for PostgreSQL Testcontainers:

**Linux / macOS**
```bash
./mvnw verify
```

**Windows**
```powershell
.\\mvnw.cmd verify
```

CI must run the full verification suite and Docker image build. Tests must use disposable databases and synthetic data; they must never connect to production resources.

## Health and API documentation

The backend exposes Actuator health probes. OpenAPI and Swagger UI are disabled by default and can be enabled with `SWAGGER_ENABLED` in a trusted development environment. Do not expose operational or API documentation endpoints publicly without an explicit access policy.

## Isolated demo profile

The opt-in `demo` Spring profile is intended only for a separately provisioned demo deployment and database. It seeds synthetic records and provides role-based demo token exchange. It must never point to production resources or contain real employee, payroll or identity data. See the demo configuration and issue #88 before provisioning; do not create billable infrastructure without explicit approval.

## Deployment and release status

For hosted environments, use managed PostgreSQL, HTTPS, exact CORS origins, host-managed secrets, persistent/object storage for uploaded files, and a verified private gateway-to-backend network path where required. Validate backup and restore procedures and run browser-level smoke tests against isolated staging before production changes.

**This repository is not declared production-ready.** Gateway deployment, React workflow parity, database cutover verification and measured capacity remain separate release gates. See the release-readiness document; do not infer readiness from CI alone.

## Project structure

The source tree is currently a **hybrid modular monolith**. Multiple domains now own their HTTP controllers, while shared technical-layer packages still contain many DTOs, entities, mappers, repositories and services. The tree below reflects the current layout rather than the target architecture.

```text
src/
├── main/
│   ├── java/com/ems/
│   │   ├── access/           # Access administration API
│   │   ├── announcement/     # Announcement API
│   │   ├── attendance/       # Attendance API
│   │   ├── audit/            # System-log and audit API
│   │   ├── company/          # Company profile API
│   │   ├── department/       # Department domain
│   │   ├── employee/         # Employee domain
│   │   ├── identity/         # Authentication and user administration APIs
│   │   ├── leave/            # Leave workflow API
│   │   ├── notification/     # Notification API
│   │   ├── payroll/          # Payroll and payslip APIs
│   │   ├── performance/      # Performance API
│   │   ├── report/           # Reports and dashboard APIs
│   │   ├── controller/       # Cross-domain self-service composition (MeController)
│   │   ├── config/           # Spring configuration
│   │   ├── dto/              # Shared request/response DTOs
│   │   ├── entity/           # Shared JPA entities
│   │   ├── exception/        # API exception handling
│   │   ├── mapper/           # Shared entity/DTO mapping
│   │   ├── observability/    # Logging, metrics and tracing
│   │   ├── payload/          # Shared payload models
│   │   ├── repository/       # Shared persistence interfaces
│   │   ├── security/         # JWT and authorization infrastructure
│   │   ├── service/          # Shared service contracts/implementations
│   │   ├── storage/          # File-storage abstractions/adapters
│   │   └── demo/             # Isolated demo profile support
│   └── resources/
│       └── db/changelog/     # Liquibase master changelog, changesets and SQL
├── test/
│   └── java/com/ems/
│       ├── architecture/    # Architecture/package-boundary tests
│       ├── attendance/      # Attendance-focused tests
│       ├── department/      # Department-focused tests
│       ├── employee/        # Employee-focused tests
│       ├── identity/        # Identity/authentication tests
│       ├── leave/           # Leave workflow tests
│       ├── notification/    # Notification tests
│       ├── payroll/         # Payroll tests
│       ├── performance/     # Performance tests
│       ├── integration/     # Cross-domain integration/security tests
│       └── security/        # Cross-cutting security tests
gateway/                     # In-repository reactive gateway implementation
docs/                        # Architecture, API, operational and release documentation
Dockerfile
docker-compose.yml
pom.xml
mvnw / mvnw.cmd
```

The target package boundaries and migration sequence are documented in [docs/DOMAIN_ARCHITECTURE.md](docs/DOMAIN_ARCHITECTURE.md). Do not interpret the target map as a claim that every domain has already migrated.

## Disclaimer and maintainer

This project is not a certified HR or payroll platform. Validate applicable privacy, employment and statutory requirements before processing real employee information.

**Robin Mwaniki** · [GitHub](https://github.com/robinmwaniki)

