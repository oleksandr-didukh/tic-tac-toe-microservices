# Distributed Tic-Tac-Toe Microservices

A modern, distributed application simulating automated Tic-Tac-Toe games between bots using a microservices architecture. 

## Demo

<div align="center">
  <img src="./tic-tac-toe-play-demo.gif" width="960" alt="Distributed Tic-Tac-Toe gameplay demo" />
  <br />
  <a href="./tic-tac-toe-play-1080p.mp4">Open the 1080p MP4 demo</a>
</div>

## System Architecture

```mermaid
graph TD
    Client[Web Browser - React UI] -->|HTTP/SSE| Gateway[API Gateway :29000]
    Gateway -->|/api/v1/sessions| SessionSvc[Game Session Service :28081]
    Gateway -->|/api/v1/stream/sessions| SessionSvc
    Gateway -->|/api/v1/engine/**| EngineSvc[Game Engine Service :28080]
    
    SessionSvc -->|REST /api/v1/games| EngineSvc
    
    subgraph Spring Boot Backend
        Gateway
        SessionSvc
        EngineSvc
    end
    
    subgraph Persistence
        SessionDB[(In-Memory H2)] -.-> SessionSvc
        EngineDB[(In-Memory H2)] -.-> EngineSvc
    end
```

## Project Structure

This project consists of four main modules:

1. **[Game Engine Service](./game-engine-service/README.md):** Core domain logic, validation, and O(1) win-condition checking.
2. **[Game Session Service](./game-session-service/README.md):** Orchestrates automated gameplay, bot strategies, and SSE streams using Virtual Threads.
3. **[API Gateway](./api-gateway/README.md):** Spring Cloud Gateway handling routing and CORS.
4. **[Tic-Tac-Toe UI](./tic-tac-toe-ui/README.md):** React + Vite frontend for real-time visualization.

## Inter-Service Communication

The Session and Engine services are contract-bound via REST:

- `game-session-service` calls `game-engine-service` directly (not through UI/gateway) using the following endpoints:
  - `POST /api/v1/games`
  - `POST /api/v1/games/{gameId}/move`
  - `GET /api/v1/games/{gameId}`
- Shared contracts are validated by `GameEngineClientImplTest` (payload shape, HTTP path, and status mapping).
- Engine request failures are surfaced through explicit client exceptions:
  - `4xx` → `GameEngineInvalidRequestException` (`400 BAD_REQUEST`, code `tictactoe.error.invalid-move`)
  - communication/`5xx`/network issues → `GameEngineCommunicationException` (`503 SERVICE_UNAVAILABLE`, code `tictactoe.error.communication`)
- `game-session-service` emits session snapshots for clients through SSE with optimistic `version` tracking; the UI ignores out-of-order updates and always reconciles with `GET /api/v1/sessions/{id}` on stream reconnects for stronger state consistency.

Run the contract validation quickly:

```bash
mvn -pl game-session-service -Dtest=GameEngineClientImplTest test
```

## Tech Stack

* **Java 25**
* **Spring Boot 4.0.6**
* **Spring Cloud 2025.1.1**
* **React 19 + TypeScript + Vite**
* **Docker & Docker Compose**

## Test Coverage

The backend microservices are extensively tested with both unit and integration tests. The current Jacoco line coverage metrics are:

* **Game Engine Service:** `91,30%`
* **Game Session Service:** `85,40%`

Keep these values current with:

```bash
./scripts/update-coverage.sh
```

Use `--no-tests` when you already have fresh `jacoco.xml` reports and only want README updates:

```bash
./scripts/update-coverage.sh --no-tests
```

### Integration Testing Matrix

Backend integration tests cover cross-service behavior and end-to-end flows:

- `game-engine-service`:
  - `GameEngineIntegrationTest` – full HTTP game lifecycle, validation failures, and concurrent move handling.
- `game-session-service`:
  - `GameSessionIntegrationTest` – session orchestration with mocked engine client contracts.
  - `GameSessionRealEngineIntegrationTest` – session/service contract against an in-memory engine implementation.
  - `GameSessionHttpEngineIntegrationTest` – end-to-end session flow against a local in-process fake HTTP engine and dependency-health readiness checks.

Run them with:

```bash
mvn -pl game-engine-service,game-session-service test
```

## Quick Start

### Using Docker Compose (Recommended)

You can launch the entire stack using either the default in-memory H2 database or a persistent PostgreSQL database.

**Option 1: In-Memory H2 Database (Default)**
```bash
docker-compose up -d --build
```

**Option 2: PostgreSQL Database**
```bash
docker-compose -f docker-compose-postgres.yml up -d --build
```

* UI: `http://localhost:5173` (mapped to container port 80 in Docker)
* API Gateway: `http://localhost:29000`

## Health Endpoints

All backend services expose `/health` (with Spring Boot Actuator) for container probes:

- `GET /health`
- `GET /health/readiness`
- `GET /health/liveness`

REST services with direct controllers (game-engine-service and game-session-service) expose OpenAPI docs:

- `GET /v3/api-docs`
- `GET /swagger-ui.html`

For observability, metrics are also exposed at `/metrics` and `/prometheus` (Prometheus format) on each service at their respective ports:

- `GET /prometheus` from
  - `game-engine-service` on `http://localhost:28080/prometheus`
  - `game-session-service` on `http://localhost:28081/prometheus`
  - `api-gateway` on `http://localhost:29000/prometheus`

Readiness is configured to reflect service dependencies:

- Game Engine Service: H2/PostgreSQL DB check
- Game Session Service: H2/PostgreSQL DB check and game-engine reachability check (`GAME_ENGINE_URL`)
- API Gateway: process-level readiness state (no external dependencies)

## Database Migrations

Both `game-engine-service` and `game-session-service` use **Flyway** for schema evolution:

- migrations are under each service `src/main/resources/db/migration`
- startup uses migration-driven schema creation/updates and validates schema (`spring.jpa.hibernate.ddl-auto=validate`)
- `SPRING_JPA_HIBERNATE_DDL_AUTO=update` is not configured for production; this avoids runtime drift and ensures explicit change control.

## Code Quality Standards

The backend codebase follows a few concrete quality rules to keep behavior explicit and easy to evolve:

- **Layered organization:** controllers for HTTP concerns, services for orchestration and state transitions, clients for cross-service calls, repositories for persistence.
- **Transaction boundaries:** service methods mutate state in `@Transactional` blocks and mark read-only read paths with `@Transactional(readOnly = true)`.
- **Explicit state model checks:** helper methods like `isSessionActive(...)` and `isEngineGameInProgress(...)` replace ad-hoc inline status string checks.
- **Failure-first resilience:** bounded retries for engine concurrency conflicts, graceful fallback for optional engine reads in `GET /sessions/{id}`, and clear operational failure reasons (`FAILED` state).
- **Persistence best practices:** JPA sessions disable `spring.jpa.open-in-view` to keep transactional boundaries explicit and avoid accidental DB access from UI/web layers.
- **Observability and reliability:** strict health checks for DB and dependencies, deterministic shutdown behavior, and dependency URL normalization to avoid runtime edge cases.

## Graceful Shutdown

Graceful shutdown is an intentional **production-readiness enhancement** beyond the baseline Tic-Tac-Toe simulation requirements. It is especially important for containerized services because Docker, Kubernetes, and most deployment platforms stop applications with `SIGTERM` first. Handling that signal correctly prevents in-progress simulations from being cut off mid-game, avoids stale `IN_PROGRESS` UI states, and gives the system a chance to publish a final result before the process exits.

All Spring backend services use graceful shutdown. When a service receives `SIGTERM`, Spring stops accepting new HTTP requests and gives in-flight requests up to `GRACEFUL_SHUTDOWN_TIMEOUT` to finish. The default timeout is `30s`.

Docker Compose gives the Java services `45s` before forcing container termination, leaving enough room for the application shutdown window. The Game Session Service also manages bot simulations through a Spring-owned virtual-thread executor and waits up to `SIMULATION_SHUTDOWN_TIMEOUT` for active simulations to complete before interrupting remaining tasks. The default simulation timeout is `25s`. Active SSE streams remain open long enough to deliver the terminal session update, then complete so connected clients are released cleanly.

The Game Session Service owns running simulations. If the Game Engine Service is stopped while a simulation is still playing, the next engine call times out quickly, the session is marked `FAILED`, and the UI shows the failure reason instead of leaving the board in a stale `IN_PROGRESS` state.

Both timeouts can be overridden with environment variables:

```bash
GRACEFUL_SHUTDOWN_TIMEOUT=45s
SIMULATION_SHUTDOWN_TIMEOUT=35s
GAME_ENGINE_CONNECT_TIMEOUT=2s
GAME_ENGINE_READ_TIMEOUT=2s
```

### Manual Build

**Backend:**
```bash
mvn clean install -Dmaven.test.skip=true
```

Run backend tests with coverage:
```bash
mvn test
```

**Frontend:**
```bash
cd tic-tac-toe-ui
npm install
npm run dev
```

## Development Guidelines
Please refer to `GEMINI.md` for architectural rules and conventions.
