# Game Session Service

The Game Session Service acts as an orchestrator. It manages the lifecycle of a simulation, coordinates automated bots using different strategies, and streams updates to the UI.

## Architecture

### State Machine

A simulation transitions through several states:

```mermaid
stateDiagram-v2
    [*] --> CREATED: createSession
    CREATED --> IN_PROGRESS: startSimulation
    IN_PROGRESS --> IN_PROGRESS: makeBotMove
    IN_PROGRESS --> FINISHED: gameEnded (Win/Draw)
    IN_PROGRESS --> CANCELLED: stopSimulation
    FINISHED --> [*]
    CANCELLED --> [*]
```

### Bot Strategies

Bots use the Strategy Pattern to decide their next move:
* `RandomMoveStrategy`: Picks a random available empty cell.
* `HeuristicMoveStrategy`: Evaluates the board to block opponents or complete a winning line.

### Concurrency & Streaming

This service starts simulations on **Java Virtual Threads** through a Spring-managed executor, allowing bot gameplay to run asynchronously while delays are handled by `DelayService`. Updates are published to the frontend using **Server-Sent Events (SSE)**.

Concurrent move contention is treated as a recoverable condition in this layer:

- If the engine responds with `409 CONFLICT`, `GameEngineClient` maps it to `GameEngineConcurrencyException`.
- The session simulation loop retries the move with backoff (up to two additional attempts) before failing the session.
- If contention still occurs after retries, the service marks the session as `FAILED` with a conflict explanation.

### State Consistency Contract

Session state is treated as the source of truth for orchestration:

- `game-session-service` persists every state change (`CREATED`, `IN_PROGRESS`, `FINISHED`, `CANCELLED`, `FAILED`) in PostgreSQL/H2 through a versioned entity (`@Version`).
- Every SSE `session-update` event carries the persisted `session.version` and uses it as the SSE event id.
- The frontend compares incoming `session.version` values and ignores out-of-order/stale updates.
- On stream connect and when SSE is unavailable, the frontend calls `GET /api/v1/sessions/{id}` as a reconciliation step.

This prevents UI flicker from duplicate events and ensures the board, move history, and status shown in `tic-tac-toe-ui` match the latest committed service state.

## Health Endpoints

`GET /health` returns current service health.

Readiness (`/health/readiness`) depends on:

- database connectivity (`db`/`database` checks),
- engine dependency check (`GAME_ENGINE_URL` + `/health`).

Schema management is handled by **Flyway**. The session service:

- runs database migrations from `src/main/resources/db/migration`,
- keeps runtime schema in sync through migration versioning,
- uses `spring.jpa.hibernate.ddl-auto=validate` to avoid automatic schema mutation.

`GET /prometheus` exposes Prometheus-format metrics for Grafana/Prometheus integrations, and `GET /metrics` exposes the raw metrics map.

### API Documentation

OpenAPI/Swagger endpoints:

- `GET /v3/api-docs`
- `GET /swagger-ui.html`

### Graceful Shutdown

This behavior is a production-hardening addition beyond the core assignment requirements. The session service owns long-running bot simulations, so graceful `SIGTERM` handling is critical: the service should not disappear while a game is in progress if it can finish cleanly and notify the UI.

The service uses Spring Boot graceful shutdown with a default `30s` request-drain window configured by `GRACEFUL_SHUTDOWN_TIMEOUT`. When shutdown begins, new HTTP requests are rejected by the web server while in-flight requests can finish.

Bot simulations are also managed gracefully. The virtual-thread simulation executor stops accepting new simulations and waits up to `SIMULATION_SHUTDOWN_TIMEOUT` for active simulations to finish before interrupting remaining tasks. The default simulation timeout is `25s`. Active SSE streams stay open during the graceful request-drain window so the final `FINISHED`, `FAILED`, or `CANCELLED` session update can be delivered before the stream is completed. Any streams still open during bean destruction receive a `service-shutdown` event as a fallback cleanup signal.

Engine calls use configurable timeouts, `GAME_ENGINE_CONNECT_TIMEOUT` and `GAME_ENGINE_READ_TIMEOUT`, both defaulting to `2s`. If the engine is stopped while a simulation is running, the failed engine call marks the session `FAILED` and publishes that terminal state to the UI.

During shutdown or browser navigation, SSE clients can close their sockets before Tomcat flushes the final event. Spring reports that as `AsyncRequestNotUsableException` / `Broken pipe`; the service treats this as a normal client disconnect and does not convert it into a 500 error response.

## API Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/sessions` | Create a session |
| POST | `/api/v1/sessions/{id}/simulate` | Start bot simulation |
| GET | `/api/v1/sessions/{id}` | Retrieve a session |
| DELETE | `/api/v1/sessions/{id}` | Cancel a session |
| GET | `/api/v1/stream/sessions/{id}` | SSE stream for real-time updates |

## Inter-Service REST Contract with Game Engine

The `game-session-service` orchestrates all gameplay operations against the `game-engine-service` via `GameEngineClient` using blocking REST calls:

| Session flow | Engine endpoint | Payload | Expected success |
|--------------|-----------------|---------|------------------|
| Create session | `POST /api/v1/games` | `{"gameId":"<sessionId>","boardSize":3}` | `200 OK` + full `GameState` JSON |
| Make move | `POST /api/v1/games/{gameId}/move` | `{"player":"X|O","row":0,"col":0}` | `200 OK` + updated `GameState` JSON |
| Read state | `GET /api/v1/games/{gameId}` | *no body* | `200 OK` + current `GameState` JSON |

Error handling policy in the client is explicit:

- `4xx` from engine → mapped to `GameEngineInvalidRequestException` (invalid request/validation mismatch), translated to `400 BAD_REQUEST` with `tictactoe.error.invalid-move`.
- `5xx` from engine responses or transport failures (timeouts, connection reset) → mapped to `GameEngineCommunicationException`, translated to `503 SERVICE_UNAVAILABLE` with `tictactoe.error.communication`.

### Failure Semantics

- Invalid or stale moves from engine responses fail the simulation and move the session to `FAILED` with a clear message for operators/UI.
- Communication failures to the engine (e.g., restart, network timeout, refused connection) fail the simulation and move the session to `FAILED` with `Game engine is unavailable. The simulation was stopped.`
- Missing sessions return `404 NOT_FOUND` (`tictactoe.error.not-found`) rather than generic `400`.

Validation tests live in `game-session-service/src/test/java/com/tictactoe/gamesession/session/client/GameEngineClientImplTest.java` and verify:

- endpoint path and request payloads,
- status-code-to-exception mapping,
- response parsing into `GameState`.

Run only these tests with:

```bash
mvn -pl game-session-service -Dtest=GameEngineClientImplTest test
```

## Test Coverage

The Game Session Service is robustly tested, currently achieving **85,40%** line coverage. Tests cover the session state machine, Strategy Pattern implementations, asynchronous simulation startup, REST API validation, and external engine client integrations.
