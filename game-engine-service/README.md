# Game Engine Service

The Game Engine Service is responsible for the core domain logic of Tic-Tac-Toe. It validates moves, maintains board state, and determines game outcomes.

## Architecture

This service follows a **Package by Feature** architecture, grouping classes by domain concept (e.g., `com.tictactoe.gameengine.game`).

## Core Algorithmic & Persistence Design

To support configurable $N \times N$ board sizes efficiently, this service employs strict $O(1)$ complexity guarantees for domain win checking and append-only move persistence. The current domain validation allows board sizes from `3` through `6`.

### 1. In-Memory Domain Logic: O(1) Win Checking

Instead of iterating over the entire $N \times N$ board on every move (which would be $O(N^2)$), the engine uses tracking counters.

```mermaid
classDiagram
    class Game {
        -String id
        -int boardSize
        -Player[][] board
        -GameStatus status
        -int[] rowSums
        -int[] colSums
        -int diagSum
        -int antiDiagSum
        +movePlayer(Player player, int row, int col)
        -checkWinCondition()
    }
```

* **Mechanism:** When Player X moves, we add `+1` to the respective `rowSums`, `colSums`, and diagonal counters. When Player O moves, we subtract `-1`. 
* **Condition:** A win is achieved the moment any tracking counter reaches exactly `+boardSize` or `-boardSize`. This check requires exactly 4 operations per move, guaranteeing $O(1)$ time complexity regardless of how large the matrix $N$ becomes.

### 2. Event-Sourced Persistence: O(1) Database Updates

Standard persistence approaches (e.g., serializing the board to a JSON string or scanning a 2D array to build a flat string) become a massive bottleneck as $N$ grows ($O(N^2)$ per save). 

* **The Solution:** The persistence layer operates on a lightweight **Event Sourcing** model. The `GameEntity` does not store the board state string at all. Instead, it maintains an append-only `List<MoveEmbeddable>`.
* **Saving ( O(1) ):** When `movePlayer` completes, the repository appends the `lastMove` coordinates to the list. Appending a single element to a collection and writing a single row to a join-table is an $O(1)$ operation that is decoupled from matrix size $N$.
* **Loading ( O(M) ):** When loading a game, the repository constructs an empty `Game` domain object and replays the historical moves in sequence. Because `movePlayer` evaluates in $O(1)$ time, reconstructing a game with $M$ total moves takes $O(M)$ time. This naturally restores the optimized in-memory counters.

### 3. Concurrency via Pessimistic Locking

Because players (or bots) might attempt to submit moves concurrently, the persistence layer utilizes PostgreSQL-optimized **Pessimistic Write Locking**.

* When `GameServiceImpl.makeMove` executes, the repository issues a `SELECT ... FOR UPDATE` query via Spring Data JPA's `@Lock(LockModeType.PESSIMISTIC_WRITE)`.
* This ensures that the specific game row is locked at the database level for the duration of the `@Transactional` method, preventing race conditions and maintaining strict data integrity.
* If another request holds the same lock, the service returns `409 CONFLICT` (`tictactoe.error.conflict`) via `ConcurrentMoveException`, so callers can retry with backoff.

## API Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/games` | Creates a new game |
| POST | `/api/v1/games/{id}/move` | Submits a move |
| GET | `/api/v1/games/{id}` | Retrieves game state |

### Error Contract

The engine service returns machine-readable error payloads with stable codes:

- `tictactoe.error.validation` for request validation violations (Bean Validation / method argument failures).
- `tictactoe.error.invalid-move` for rule violations (out-of-bounds, occupied cell, game already finished).
- `tictactoe.error.not-found` when a game id does not exist.
- `tictactoe.error.conflict` for unsupported state transitions.
- `tictactoe.error.invalid-params` for malformed engine call payloads that map to `IllegalArgumentException`.

## Health Endpoints

`GET /health` returns container-ready health status.

The readiness probe (`/health/readiness`) requires the database dependency to be healthy.

Database schema is managed by **Flyway**:

- migrations are located in `src/main/resources/db/migration`
- service startup runs `V1__create_schema.sql` and validates the schema with `spring.jpa.hibernate.ddl-auto=validate`.
- production environments must keep `ddl-auto=validate` so schema drift is detected instead of auto-mutated.

### API Documentation

OpenAPI/Swagger endpoints:

- `GET /v3/api-docs`
- `GET /swagger-ui.html`

`GET /prometheus` exposes Prometheus-format metrics for Grafana/Prometheus integrations, and `GET /metrics` exposes the raw metrics map.

## Graceful Shutdown

The service enables Spring Boot graceful shutdown as production hardening beyond the core simulation requirements. On `SIGTERM`, the embedded web server stops accepting new requests and allows in-flight game creation, move, and lookup requests to finish within `GRACEFUL_SHUTDOWN_TIMEOUT`, which defaults to `30s`.

## Test Coverage

The Game Engine Service is comprehensively tested, currently achieving **91,30%** line coverage. This includes tests for the core algorithmic domain logic, edge case validation, REST controllers, and event-sourced persistence mapping.

## Tech Stack
* Spring Boot Web
* Spring Data JPA (H2 by default, PostgreSQL via Compose override)
* Lombok
