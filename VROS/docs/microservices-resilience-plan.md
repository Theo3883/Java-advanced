# Microservices and resilience plan

Branch: `feature/microservices-resilience`

## Goal

Split the relevant VROS capabilities into independently deployable services, add a remote
distance-estimation service, and make the OptimizationWorker resilient against its failures.

The work is split into the compulsory, homework and advanced parts of the assignment.

## Services and ports

| Service | Port | Responsibility | Persistence |
|---|---:|---|---|
| `vros-app` | 8080 | Existing VROS monolith (customers, deliveries, scenarios) | PostgreSQL |
| `optimization-worker` | 8082 | Kafka-driven VRP worker and resilient distance client | In-memory dedup cache |
| `vros-distance-service` | 8083 | Haversine distance estimation and fault injection | None |
| `vros-delivery-request-service` | 8084 | Delivery request intake, own lifecycle and API | Its own H2 file database |
| `demo-ui` | 8091 | Static HTML dashboard and nginx reverse proxy | None |

Existing infrastructure: PostgreSQL `5432`, Keycloak `8081`, Kafka `9092`, Kafka UI `8090`.

## Phase 1 - Compulsory

1. Add a separate Spring Boot application (`vros-distance-service`).
2. Expose `POST /api/v1/distance/estimate` and
   `GET /api/v1/distance?fromLat=..&fromLng=..&toLat=..&toLng=..`.
3. Return distance in kilometres using Haversine and report the calculation source.
4. Call the service from `optimization-worker` with Spring `RestClient`.
5. Add worker endpoints for the distance estimate and client status.
6. Run both applications on different ports.
7. Demonstrate unavailability by stopping the distance container and calling the worker.
   The worker falls back to a local Haversine calculation, so optimization remains available
   in degraded mode.

## Phase 2 - Homework

1. Add `vros-delivery-request-service` with its own REST API and H2 file database.
2. Endpoints:
   - `POST /api/v1/delivery-requests`
   - `GET /api/v1/delivery-requests`
   - `GET /api/v1/delivery-requests/{id}`
   - `POST /api/v1/delivery-requests/{id}/cancel`
3. Implement configurable resilience in the worker's distance client:
   - Retry only for transient/idempotent GET failures.
   - HTTP connect/read timeout plus a Resilience4j TimeLimiter.
   - Local Haversine fallback with `degraded=true` and a reason.
4. Add tests for retry, timeout, and fallback/unavailability.
5. Document how the patterns interact: timeouts bound each attempt, retries repeat
   idempotent attempts, and the fallback returns a degraded result after all attempts are
   exhausted.

## Phase 3 - Advanced

1. Circuit breaker:
   - count-based sliding window
   - configurable failure threshold, open-state wait and half-open probe count
   - expose state transitions in the worker status endpoint.
2. Bulkhead:
   - semaphore bulkhead with configurable concurrent calls and zero wait by default
   - excess calls take the local fallback immediately.
3. Rate limiter:
   - configurable permits per refresh period
   - excess calls take the local fallback immediately.
4. Bind Resilience4j metrics to Micrometer and expose them through Actuator.
5. Add tests for:
   - CLOSED -> OPEN -> HALF_OPEN -> CLOSED recovery
   - bulkhead rejection under concurrent slow calls
   - rate-limiter rejection under a burst
6. Compare behavior with resilience disabled and enabled in the HTML dashboard.

## Resilience configuration

All values are externalisable through `application.properties` and environment variables:

```properties
vros.distance.base-url=${DISTANCE_SERVICE_URL:http://localhost:8083}
vros.distance.connect-timeout=500ms
vros.distance.read-timeout=2s
vros.distance.resilience.retry.max-attempts=3
vros.distance.resilience.retry.wait-duration=200ms
vros.distance.resilience.timeout.duration=800ms
vros.distance.resilience.circuit-breaker.failure-rate-threshold=50
vros.distance.resilience.circuit-breaker.minimum-number-of-calls=5
vros.distance.resilience.circuit-breaker.wait-duration-in-open-state=5s
vros.distance.resilience.bulkhead.max-concurrent-calls=3
vros.distance.resilience.bulkhead.max-wait-duration=0ms
vros.distance.resilience.rate-limiter.limit-for-period=5
vros.distance.resilience.rate-limiter.limit-refresh-period=1s
vros.distance.resilience.rate-limiter.timeout-duration=0ms
```

Order of protection (outermost first):

```text
RateLimiter -> Bulkhead -> CircuitBreaker -> Retry -> TimeLimiter -> HTTP call
```

- Rate limiting rejects a burst before it consumes other resources.
- Bulkhead limits concurrent in-flight calls and isolates the worker from a slow service.
- Circuit breaker stops calls while the remote service is failing.
- Retry repeats only transient failures inside the circuit breaker, so a whole retry cycle
  counts as one circuit-breaker result.
- TimeLimiter bounds each individual attempt.
- Fallback is outside all decorators and always returns a local distance estimate.

## Docker and demos

1. Add one multi-stage `docker/app.Dockerfile` with a `MODULE` build argument.
2. Add `vros-app`, `optimization-worker`, `vros-distance-service`,
   `vros-delivery-request-service` and `demo-ui` to `docker-compose.yml`.
3. Add a static dashboard served by nginx that proxies all services on one origin.
4. The dashboard can:
   - call distance estimation directly and through the worker
   - change distance-service fault mode (`NONE`, `SLOW`, `ERROR`, `UNAVAILABLE`)
   - run burst and concurrent requests
   - show circuit-breaker state/transitions and resilience metrics
   - create, list and cancel delivery requests
5. Add Actuator/Prometheus metrics and links to the relevant metric names.

## Verification after every commit

```bash
docker compose build
docker compose up -d
curl -fsS http://localhost:8080/api/v1/customers
curl -fsS http://localhost:8082/actuator/health
curl -fsS http://localhost:8083/actuator/health
curl -fsS http://localhost:8084/actuator/health
curl -fsS http://localhost:8091/
```

For the final demonstration, stop `vros-distance-service` and repeat a worker distance call
to show the local fallback and the degraded result.
