# NetPulse Cloud

[![NetPulse Cloud CI](https://github.com/MasoudDehghan/netpulse-cloud/actions/workflows/ci.yml/badge.svg)](https://github.com/MasoudDehghan/netpulse-cloud/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21_LTS-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot 3.4](https://img.shields.io/badge/Spring_Boot-3.4-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![Angular 20](https://img.shields.io/badge/Angular-20_(Signals_%2B_OnPush)-DD0031?style=flat-square&logo=angular&logoColor=white)
![OpenAPI 3](https://img.shields.io/badge/Contract--First-OpenAPI_3.0-6BA539?style=flat-square&logo=openapiinitiative&logoColor=white)
![Flyway](https://img.shields.io/badge/DB_Migrations-Flyway-CC0200?style=flat-square&logo=flyway&logoColor=white)
![Kafka](https://img.shields.io/badge/Apache_Kafka-KRaft-231F20?style=flat-square&logo=apachekafka&logoColor=white)

A learning project for **network device inventory and telemetry**, built with Java 21, Spring Boot 3.4, PostgreSQL, Kafka and Angular 20. The current implementation includes a local Kafka telemetry starter and best-effort live alerts; automated remediation is a future goal, not an implemented feature.

> **Development status:** This is a local demonstration, not a production-ready platform. The single-node broker, demo Keycloak realm, credentials and HTTP configuration are for local use only. Docker Compose, the Docker-backed Testcontainers run and the complete browser-to-alert flow have not been verified in the development sandbox.

## Current architecture

The telemetry producer and alert evaluator are **decoupled components within the same Spring Boot application**, not separate deployable services.

```mermaid
flowchart LR
    Client["Admin client"] -->|"POST telemetry"| API["Spring Boot API\nJWT roles + inventory check"]
    API -->|"deviceId key + JSON"| Main[("Kafka main topic\n3 partitions · 1 replica")]
    API <-->|"inventory"| PG[("PostgreSQL\nFlyway + JPA")]
    Main --> Listener["Kafka listener\nCPU threshold evaluator"]
    Listener -->|"CPU ≥ 85%"| Hub["In-memory alert hub"]
    Hub -->|"SSE · best effort"| UI["Angular console\nSignals · OnPush"]
    Listener -->|"processing failure"| Retry[("Retry topics")]
    Retry -->|"exhausted eligible failures"| DLT[("Dead-letter topic")]
    DLT --> Log["Log record metadata"]
    UI <-->|"OIDC · PKCE"| KC["Keycloak"]
```

The Week 3 router simulator runs independently and **does not publish to Kafka or connect to real devices**. Redis is included in Compose and has a container smoke test; it is not shown as part of the telemetry flow. Retry handling may route some non-retryable failures directly to the DLT, and the DLT handler logs metadata only—there is no repair or replay workflow.

## Implemented features

- **Contract-first inventory and telemetry APIs:** OpenAPI 3.0.3 defines the contract in `contracts/netpulse-openapi.yaml`. Maven generates Spring interfaces and models; an optional `npm run generate:api` command can generate an Angular client. Generation alone does not eliminate all contract drift.
- **Persistence and architecture:** Spring Data JPA / Hibernate with PostgreSQL, Flyway migrations, `ddl-auto: validate`, optimistic locking and a framework-free domain. ArchUnit tests enforce package boundaries. Domain and validation errors use Spring `ProblemDetail`.
- **Local authentication:** Angular uses Keycloak Authorization Code + PKCE. Spring validates JWT signature, issuer, expiry and API audience. Operators and admins can read inventory and open the alert stream; only admins can submit telemetry and modify devices.
- **Kafka telemetry starter:** An admin submits a CPU reading for an existing device. The producer publishes a `DeviceMetricRecorded` JSON event keyed by `deviceId` to `netpulse.telemetry.v1`. A Spring Kafka listener evaluates the inclusive **85% CPU threshold**.
- **Retries and DLT:** `@RetryableTopic` configures up to three attempts total, with approximately one- and two-second retry delays. Eligible exhausted failures go to a DLT, where `@DltHandler` logs topic, partition and offset. Non-blocking retries can reorder processing; DLT repair, monitoring and replay are not implemented.
- **Angular live alerts:** A standalone `OnPush` component displays an authenticated fetch-based SSE stream and up to 20 recent in-memory alerts. The stream is best-effort, per backend instance and has no history or replay.
- **Java 21 simulator:** A finite virtual-thread router simulator and separate local HTTP concurrency benchmark for learning—not production performance evidence.

### Kafka topics

| Topic | Purpose |
|---|---|
| `netpulse.telemetry.v1` | Main topic for initially published telemetry; three partitions, one replica |
| `netpulse.telemetry.v1-retry-1000` | First retry topic, approximately one-second delay |
| `netpulse.telemetry.v1-retry-2000` | Second retry topic, approximately two-second delay |
| `netpulse.telemetry.v1-dlt` | Dead-letter topic for failures routed there by retry handling |

With an unchanged partition count and normal key-based partitioning, records with the same device key normally reach the same **main-topic partition**. There is no global order across partitions, and non-blocking retries do not preserve end-to-end processing order.

### Delivery limitations

- HTTP **`202` means the producer received a Kafka acknowledgement**, not that an alert was evaluated or seen in a browser. A timeout or `503` can leave delivery uncertain; blindly retrying can create another event.
- `acks=all` with a single replica is not high availability. Producer idempotence does not deduplicate repeated HTTP requests or guarantee exactly-once processing.
- There is no transactional outbox, consumer deduplication, durable alert history, shared multi-instance SSE fan-out or DLT replay. The alert hub can drop notifications during disconnects or overload.
- The local broker uses plaintext without authentication. The local realm uses HTTP and publicly documented demo passwords. These settings must not be exposed to the internet or used in production.

## Repository structure

```text
netpulse-cloud/
├── contracts/netpulse-openapi.yaml  # OpenAPI contract
├── backend/                         # Java 21 · Spring Boot · Kafka · JPA · Flyway
├── frontend/                        # Angular 20 standalone components · Signals · OnPush
├── docker/                          # Local Keycloak realm configuration
├── docker-compose.yml               # PostgreSQL, Redis, Kafka and Keycloak
├── docs/                            # Workbooks, architecture notes and seeder guide
├── tools/                           # Fictional test-router seeder and tests
└── .github/workflows/ci.yml         # Backend verify and frontend build workflow
```

## Quick start — local development

### Prerequisites

- Java 21, Docker Desktop/Engine with Compose, and Node.js/npm compatible with Angular 20.
- Access to Maven Central, npm and the configured container registries.
- Free local ports: `4200`, `8080`, `8180`, `9092`, `5432` and `6379`.

The backend and Angular run **on the host**; Kafka advertises `localhost:9092`, which is not suitable for remote clients or a backend running in another container without additional listener configuration.

### 1. Start local dependencies

From the repository root:

```bash
docker compose up -d postgres redis kafka keycloak
docker compose ps
```

Keycloak is at `http://localhost:8180` and imports the local `netpulse` realm when it is first created. Wait for the services to start; consult `docker compose logs kafka` or `docker compose logs keycloak` if needed. See the [Week 4 workbook](docs/WEEK_4_WORKBOOK.md) for demo accounts and safe reset instructions.

### 2. Start the backend

In a separate terminal:

```bash
cd backend
sh ./mvnw spring-boot:run
```

On Windows PowerShell, use `.\mvnw.cmd spring-boot:run`. The API defaults to `http://localhost:8080`; the health endpoint is `http://localhost:8080/actuator/health`.

### 3. Start the Angular console

In another terminal:

```bash
cd frontend
npm ci
npm start
```

Open **http://localhost:4200/** exactly and sign in using a local Keycloak account. Device inventory, the injectable telemetry client and live alerts use the backend origin configured in `frontend/src/environments/environment.ts` (default `http://localhost:8080`). The value is public, built into the application and must point to a **trusted** API because requests can carry bearer tokens. Restart or rebuild after changing it. Keycloak login uses its separate issuer on port `8180`.

The local CORS and Keycloak settings use `localhost:4200`; `127.0.0.1:4200` is a different origin. Other hosts and deployments need appropriate HTTPS, CORS, identity and API configuration.

### 4. Try the telemetry flow

1. Sign in to the UI and wait for the **Live CPU alerts** section to connect.
2. With an **admin** bearer token, submit a reading for an existing fictional device to `POST /api/v1/telemetry`:

   ```json
   { "deviceId": "<existing-device-uuid>", "cpuPercent": 90 }
   ```

3. The expected response is `202` with an `eventId` if the broker acknowledges the publish. A connected UI may then show a best-effort alert. A reading below 85% should not create an alert; an invalid reading is rejected before publication.

There is an injectable Angular `TelemetryService`, but no telemetry submission form. For complete local browser-console steps, finding or creating a fictional device, token safety and troubleshooting, see the [Week 5 workbook](docs/WEEK_5_WORKBOOK.md). Never share or commit access tokens.

### 5. Run tests

From `backend`:

```bash
sh ./mvnw clean test     # unit, MVC and ArchUnit tests; no Docker required
sh ./mvnw clean verify   # also runs PostgreSQL, Redis and Kafka Testcontainers ITs
```

On Windows PowerShell, replace `sh ./mvnw` with `.\mvnw.cmd`. Full `verify` requires a working Docker daemon and access to `postgres:16-alpine`, `redis:7.4-alpine` and `apache/kafka:3.9.0`. The Redis test is a container smoke test, not an application integration test.

From `frontend`, run `npm ci` and `npm run build` to check the Angular production build. This build uses local-development endpoint defaults unless they are changed; a successful build is not a production-security or end-to-end test.

**Verification performed in the development sandbox:** backend unit/MVC/architecture tests and the Angular build passed. The focused threshold and authorization test classes each passed after Missions A and B. The Kafka integration test passed against a standalone Kafka 3.9 KRaft broker, with the alert hub mocked. Docker-backed verification and the full browser-to-alert flow were not verified there. The mocked JWT decoder in MVC authorization tests does not validate real signatures or Keycloak configuration; separate JWT validation tests cover signed-token checks.

### 6. Optional: simulator and fictional inventory

Run the Week 3 simulator from `backend`:

```bash
sh ./mvnw -q compile exec:java -Dexec.mainClass=io.netpulse.cloud.simulator.RouterSimulator
```

It runs finite in-memory virtual-thread tasks; it is not connected to the Kafka pipeline. See the [Week 3 workbook](docs/WEEK_3_WORKBOOK.md) and [ADR 001](docs/adr/001-virtual-threads-vs-webflux.md).

Preview fictional inventory with Python 3.10+ from the repository root:

```bash
python3 tools/seed_test_routers.py --count 10 --dry-run
```

See the [seeder guide](docs/TEST_ROUTER_SEEDER.md) before writing data. The optional status PATCH targets a separately implemented local endpoint whose exact compatibility was not verified in this workspace. `--provisioning-only` avoids status updates.
