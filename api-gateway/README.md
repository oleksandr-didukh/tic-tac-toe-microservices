# API Gateway

The API Gateway is the central entry point for the frontend application. It handles routing requests to the appropriate backend microservices and manages global cross-origin resource sharing (CORS).

## Routing Configuration

```mermaid
graph LR
    Client --> Gateway
    Gateway -->|/api/v1/sessions/**| SessionService
    Gateway -->|/api/v1/stream/sessions/**| SessionService
    Gateway -->|/api/v1/engine/**| EngineService
```

## Key Responsibilities

1. **Path Routing:** Uses Spring Cloud Gateway predicates to route traffic based on URL paths.
2. **CORS Resolution:** Uses Spring Cloud Gateway `globalcors` configuration in `application.yml` to allow the React frontend at `http://localhost:5173`.
3. **Aggregation:** Hides the complexity of the internal microservice topology from the client.

## Health Endpoints

`GET /health` is exposed for gateway health checks, with readiness (`/health/readiness`) and liveness (`/health/liveness`) probes enabled.

`GET /prometheus` exposes Prometheus-format metrics for Grafana/Prometheus integrations, and `GET /metrics` exposes the raw metrics map.

## Graceful Shutdown

The gateway enables Spring Boot graceful shutdown as production hardening beyond the core simulation requirements. On `SIGTERM`, it stops accepting new client connections and gives in-flight proxied requests and SSE streams up to `GRACEFUL_SHUTDOWN_TIMEOUT` to complete. The default timeout is `30s`.

## Tech Stack
* Spring Cloud Gateway 2025.1.1
* Spring Boot WebFlux
