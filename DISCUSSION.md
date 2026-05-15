# Discussion and Alternative Design Approaches

This document outlines the design decisions made for the Distributed Tic-Tac-Toe system, how it fulfills the assignment requirements, and presents potential future improvements.

## 1. Current Architecture Highlights

### Package by Feature Structure
Both microservices (Game Engine and Game Session) were refactored from a strict Hexagonal layer-based structure to a **Package by Feature** architecture. This aligns with Spring Boot best practices by keeping all domain, presentation, and persistence logic for a single feature highly cohesive, making the modules easier to navigate and maintain as the project grows.

### O(1) Win Validation Algorithm
To ensure high throughput during simulations, the Game Engine uses an `O(1)` per-move validation strategy. Rather than rescanning rows/columns/diagonals after each move, each move updates constant-size counters (`rowSums`, `colSums`, `diagSum`, `antiDiagSum`). After placing a mark, the move updates one row counter, one column counter, and potentially one diagonal counter by `+1` or `-1`. A win is then determined in constant time by checking whether any updated counter reached `N` (X) or `-N` (O); a draw is detected when `moveCount == N * N`.

### Java Virtual Threads & SSE
Automated bot simulations introduce non-blocking delays (e.g., waiting 500ms between moves so the UI can keep up visually). Using standard OS threads for this would be highly inefficient and limit horizontal scalability. Therefore, the Game Session Service leverages **Java 25 Virtual Threads**. This allows thousands of simultaneous game sessions to "sleep" without blocking any platform threads. The updates are streamed efficiently to the React UI using Server-Sent Events (SSE).

### Concurrency and Locking
To satisfy the requirement of handling concurrent moves gracefully, the H2 database entities utilize JPA's `@Version` annotation. This enables **Optimistic Locking**, ensuring that if two players attempt to move simultaneously on the same game state, one transaction will succeed while the other receives an `ObjectOptimisticLockingFailureException` (which translates to an HTTP 409 Conflict), keeping the board state strictly consistent.

### Database Ownership
The Docker Compose PostgreSQL setup currently keeps the assignment simple by using one PostgreSQL instance, but the services should not be treated as owning one shared application database schema in a production microservices architecture. A shared schema couples release cycles, migrations, table names, operational permissions, and rollback strategies across services. It also makes it easier for one service to accidentally depend on another service's private persistence model instead of using the public REST API contract.

The current implementation mitigates part of this risk by keeping each service's Flyway migration history separate, but the stronger production pattern is **database-per-service ownership**. That can still run on the same PostgreSQL server for a small deployment, but each service should ideally have its own database or at least its own schema, database user, migrations, and privileges.

---

## 2. Potential Improvements & Alternative Approaches

While the current system covers all mandatory and optional requirements, scaling this into a massive production environment would benefit from the following architectural shifts:

### A. Event-Driven Architecture (Choreography)
**Current:** The Game Session Service acts as a central orchestrator, making synchronous REST calls to the Game Engine. 

**Alternative:** Transition to an Event-Driven Choreography model using Apache Kafka or RabbitMQ. 

* The Session Service publishes a `MoveRequestedEvent`.
* The Game Engine subscribes, validates, and publishes a `MoveValidatedEvent` or `GameFinishedEvent`.
* This decouples the services completely, increases fault tolerance, and allows the system to easily handle immense traffic spikes.

### B. Scalable Persistence & Distributed Caching
**Current:** The system supports H2 for lightweight local/test execution and PostgreSQL for Docker-based execution. PostgreSQL is useful for durable local verification, but if multiple services share one database/schema it becomes an architectural compromise rather than a pure microservices boundary.

**Alternative:** 
* Keep **PostgreSQL** or **MySQL** for durable long-term storage, but split ownership by service. Prefer one database per service; if operational simplicity requires one PostgreSQL server, use separate schemas, users, Flyway history tables, and privileges.
* Introduce **Redis** to cache active game states and manage distributed locks if multiple instances of the Game Engine try to manipulate the same game simultaneously. Redis Pub/Sub could also replace the local SSE streaming mechanism to easily route events to the correct frontend client regardless of which Gateway instance they are connected to.

### C. Dedicated Matchmaking Service
**Current:** Sessions are created directly against the Game Session Service.

**Alternative:** Introduce a Matchmaking Microservice that allows human players to queue up and be paired dynamically against other humans or different difficulties of bots.

### D. Advanced AI Strategies
**Current:** Uses `Random` and a simple blocking `Heuristic`.

**Alternative:** Implement the **Minimax Algorithm** with Alpha-Beta pruning for a mathematically "unbeatable" bot, providing the ultimate challenge for the $3 \times 3$ board size.

### E. Centralized Configuration Management
**Current:** Game rules (such as `min-board-size` and `max-board-size` for the validation logic) are duplicated in the `application.yml` files of both the `game-engine-service` and `game-session-service` to maintain decoupling while utilizing config-driven validation.

**Alternative:** To prevent configuration drift and manage properties in a single place without tight code coupling, the system should adopt a centralized configuration approach:

1. **Spring Cloud Config Server:**
   * Create a new microservice (`config-server`) that serves as the central hub for configuration properties.
   * Store the global `application.yml` (containing the `game.rules.*` properties) in a Git repository.
   * Both `game-engine-service` and `game-session-service` would fetch their configurations dynamically at startup. This enables updating game rules globally without restarting the services using `@RefreshScope`.

2. **Infrastructure-Level Injection (Docker / Kubernetes):**
   * Extract the duplicate YAML keys into environment variables (e.g., `MIN_BOARD_SIZE` and `MAX_BOARD_SIZE`).
   * Define these variables exactly once in a shared `.env` file or as a shared anchor in `docker-compose.yml` (or Kubernetes `ConfigMap`).
   * This is a lightweight approach that keeps the configuration centralized at the deployment level while remaining simple to orchestrate.

### F. Operational Resilience and Observability
**Current:** The platform already uses Spring Boot Actuator for `/health` and Prometheus metrics, and graceful shutdown with bounded cleanup windows to keep simulations consistent across service restarts.

**Alternative/Incremental Enhancements:**  
* Add **circuit breakers** and **retry budgets** (for example, Resilience4J) on the session↔engine HTTP calls to avoid retry storms and to fail fast when the engine degrades.
* Emit **OpenTelemetry traces** for each simulated move and include trace IDs in SSE/error payloads, which makes cross-service root-cause analysis much easier during intermittent failures.
* Introduce a dedicated **alerting rule set** for health/readiness anomalies (for example, readiness flapping or prolonged startup time) so the platform can automatically mark nodes for maintenance.
* Stand up a centralized logging stack for production-grade operations (e.g., **Filebeat → Logstash → Elasticsearch → Kibana**). This makes cross-service log correlation and troubleshooting significantly easier than per-container logs, and Kibana dashboards should be added for startup/shutdown flow, API failures, and simulation errors.
* Add a dedicated metrics stack based on **Prometheus + Grafana** as the primary time-series layer. Prometheus should scrape Micrometer/Actuator endpoints, while Grafana provides dashboards, alerting, and long-term trend analysis for request latency, JVM utilization, SSE throughput, and simulation completion rates.

### G. API Evolution and Versioning
**Current:** API endpoints are already path-versioned (`/api/v1`) across both internal services and gateway routes.

**Alternative/Incremental Enhancements:**  
* Introduce a formal contract-evolution policy for `/api/v2` transitions (for example: additive first, deprecation headers, and compatibility windows).
* Keep request/response envelopes explicit (`error` + `errorCode` + `traceId`) to make integration contracts clearer for external clients.
* Add contract tests at the boundary (consumer-driven contracts) to prevent accidental breaking changes as strategy plugins and client behavior expand.

### H. Stateful Traffic Distribution for SSE and Future Multiplayer Features
**Current:** SSE streams are local to each running Game Session Service instance.

**Alternative/Incremental Enhancements:**  
* Introduce a **pub/sub fan-out layer** (Redis Streams, NATS JetStream, or Kafka) so stream updates can be broadcast across multiple session-service replicas.
* Add optional **sticky routing / instance affinity** at the gateway when SSE fan-out is not required, and move to pub/sub once scale-out across replicas becomes a hard requirement.
* If full multiplayer modes are added, separate session state from move-processing streams and consider a small command model (`MoveCommand` + deduplicated idempotency key) to make replay and reconciliation safer.
