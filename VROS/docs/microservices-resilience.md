# Microservices and resilience

Branch: `feature/microservices-resilience`

This document describes the distance-estimation service, the extracted delivery capability,
and the resilience stack used by the OptimizationWorker. The original `vros-app` monolith has
been replaced by independently deployable services behind an API gateway.

## Services

| Service | Host port | Container port | Responsibility | Persistence |
|---|---:|---:|---|---|
| `api-gateway` | 8080 | 8080 | Public REST entry point and service routing | None |
| `identity-service` | 8085 | 8080 | Users and Keycloak subject registry | `vros_identity` |
| `customer-service` | 8086 | 8080 | Customers and profiles | `vros_customer` |
| `fleet-service` | 8087 | 8080 | Depots, drivers and vehicles | `vros_fleet` |
| `delivery-service` | 8084 | 8080 | Deliveries and delivery requests | `vros_delivery` |
| `scenario-service` | 8089 | 8080 | Scenarios and optimization-problem assembly | `vros_scenario` |
| `optimization-service` | 8092 | 8080 | Optimization jobs, solutions and status API | `vros_optimization` |
| `optimization-worker` | 8082 | 8080 | Kafka-driven VRP worker and resilient distance client | In-memory dedup cache |
| `vros-distance-service` | 8083 | 8080 | Haversine distance estimation and fault injection | None |
| `notification-service` | 8093 | 8080 | STOMP/WebSocket progress and result broadcasts | None |
| `demo-ui` | 8091 | 80 | Dashboard and same-origin reverse proxy | None |

Infrastructure: PostgreSQL `5432`, Keycloak `8081`, Kafka `9092`, Kafka UI `8090`.
Each service owns a separate PostgreSQL database; there are no cross-database foreign keys.

All application images are built by `docker/app.Dockerfile`. The Compose build passes the
Maven artifact id as the `MODULE` build argument.

## Compulsory part: remote distance service

`vros-distance-service` is an independent Spring Boot application:

```text
GET  /api/v1/distance?fromLat=44.4268&fromLng=26.1025&toLat=46.7712&toLng=23.6236
POST /api/v1/distance/estimate
GET  /api/v1/distance/fault
PUT  /api/v1/distance/fault          {"mode":"NONE|SLOW|ERROR|UNAVAILABLE","slowDelayMs":1500}
POST /api/v1/distance/fault/reset
```

The worker calls it with a Spring `RestClient` and exposes the result:

```text
GET  /api/v1/distance/estimate
GET  /api/v1/distance/status
POST /api/v1/distance/resilience/toggle?enabled=false
POST /api/v1/distance/reset
POST /api/v1/distance/burst?requests=12&concurrency=12
```

The worker's VRP solver uses the same client for route legs. When the service is unavailable,
the client falls back to a local Haversine calculation and marks the estimate
`degraded=true`; the solver keeps producing routes instead of failing the job.

Demonstrate unavailability:

```bash
docker compose stop vros-distance-service
curl 'http://localhost:8082/api/v1/distance/estimate'
# distanceKm is still returned, source=LOCAL_FALLBACK, degraded=true
docker compose start vros-distance-service
```

## Homework part: delivery capability

`delivery-service` owns delivery-request intake, listing, lookup, cancellation and the delivery
records themselves. It has no database foreign keys into another service and uses its own
PostgreSQL database (`vros_delivery`). Customer and driver references are validated through
resilient REST clients; the service stores the snapshots it needs for route planning.

```text
POST /api/v1/delivery-requests
GET  /api/v1/delivery-requests?status=NEW
GET  /api/v1/delivery-requests/{id}
POST /api/v1/delivery-requests/{id}/cancel
```

Lifecycle: `NEW -> CANCELLED`. Cancelling twice returns `409 Conflict`; unknown ids return
`404 Not Found`; validation failures return `400 Bad Request` as RFC 9457 `ProblemDetail`.

## Resilience patterns

Order of protection, outermost first:

```text
RateLimiter -> Bulkhead -> CircuitBreaker -> Retry -> TimeLimiter -> HTTP call
```

Fallback is outside every decorator.

| Pattern | Purpose | Default |
|---|---|---|
| Retry | Repeat only transient/idempotent failures (I/O, 5xx, timeout) | 3 attempts, 200 ms wait |
| Timeout | Bound every individual HTTP attempt | 800 ms TimeLimiter, 500 ms connect, 2 s read |
| Fallback | Return a local distance instead of failing the solver | local Haversine, `degraded=true` |
| Circuit breaker | Stop calling a failing service and recover automatically | 50 % failure rate, 5 minimum calls, 10-call window, 5 s open, 1 half-open probe |
| Bulkhead | Limit concurrent in-flight calls | 3 concurrent, 0 wait |
| Rate limiter | Protect the remote service from bursts | 5 calls/s, 0 wait |

### How the patterns interact

1. The **rate limiter** is outermost. Excess requests are rejected before they consume a
   thread, a bulkhead slot or a circuit-breaker sample.
2. The **bulkhead** bounds concurrent calls. A slow remote service can therefore occupy at most
   three worker calls; other requests immediately receive the local fallback.
3. The **circuit breaker** wraps the whole retry cycle, so a failed call with three attempts
   counts as one failure sample. Once open, calls fail fast without touching the network.
4. **Retry** repeats only transient failures. HTTP 4xx responses are not retried because they
   are not safe/meaningful to repeat.
5. The **TimeLimiter** bounds each individual attempt inside the retry loop. The HTTP client
   connect/read timeouts are a second, lower-level guard.
6. The **fallback** is outside all decorators and always returns a usable local estimate.
   It records the failure reason so the dashboard can show why the result is degraded.

This ordering means a retry cycle never holds a bulkhead slot longer than the configured
timeout, and an open circuit does not spend retry attempts. Rate limiting and bulkhead
rejection are intentional fast failures, not errors.

## Configuration

Every value is externalisable. See `optimization-worker/src/main/resources/application.properties`
for the complete list. The main ones:

```properties
vros.distance.base-url=${DISTANCE_SERVICE_URL:http://localhost:8083}
vros.distance.connect-timeout=${DISTANCE_CONNECT_TIMEOUT:500ms}
vros.distance.read-timeout=${DISTANCE_READ_TIMEOUT:2s}
vros.distance.solver-enabled=${DISTANCE_SOLVER_ENABLED:true}

vros.distance.resilience.enabled=${DISTANCE_RESILIENCE_ENABLED:true}
vros.distance.resilience.retry.max-attempts=${DISTANCE_RETRY_MAX_ATTEMPTS:3}
vros.distance.resilience.retry.wait-duration=${DISTANCE_RETRY_WAIT:200ms}
vros.distance.resilience.timeout.duration=${DISTANCE_TIMEOUT:800ms}
vros.distance.resilience.circuit-breaker.failure-rate-threshold=${DISTANCE_CB_FAILURE_RATE:50}
vros.distance.resilience.circuit-breaker.minimum-number-of-calls=${DISTANCE_CB_MIN_CALLS:5}
vros.distance.resilience.circuit-breaker.sliding-window-size=${DISTANCE_CB_WINDOW:10}
vros.distance.resilience.circuit-breaker.wait-duration-in-open-state=${DISTANCE_CB_OPEN_WAIT:5s}
vros.distance.resilience.circuit-breaker.permitted-number-of-calls-in-half-open-state=${DISTANCE_CB_HALF_OPEN_CALLS:1}
vros.distance.resilience.bulkhead.max-concurrent-calls=${DISTANCE_BULKHEAD_MAX_CONCURRENT:3}
vros.distance.resilience.bulkhead.max-wait-duration=${DISTANCE_BULKHEAD_MAX_WAIT:0ms}
vros.distance.resilience.rate-limiter.limit-for-period=${DISTANCE_RATE_LIMIT:5}
vros.distance.resilience.rate-limiter.limit-refresh-period=${DISTANCE_RATE_LIMIT_REFRESH:1s}
vros.distance.resilience.rate-limiter.timeout-duration=${DISTANCE_RATE_LIMIT_TIMEOUT:0ms}
```

Justification:

- **Retry 3 x 200 ms** covers a short restart or transient network error without creating a
  retry storm. The 200 ms wait is short enough for an interactive demo and long enough to let a
  transient condition clear.
- **Timeout 800 ms** is below the 2 s HTTP read timeout, so the TimeLimiter is the primary
  bound and the HTTP timeout is a safety net. It keeps the solver responsive when the remote
  service hangs.
- **Circuit breaker 50 % / 5 calls / 10-call window** opens quickly during a demo but needs
  enough samples to avoid opening on a single blip. A 5 s open window makes recovery easy to
  demonstrate. One half-open probe closes the breaker as soon as the service is healthy again.
- **Bulkhead 3 concurrent, zero wait** protects the worker's solver threads. The fallback is
  cheap, so waiting for a slot is not useful.
- **Rate limiter 5/s, zero wait** matches a small service and makes excess calls visible
  immediately. In production the limit would be derived from the remote service's capacity.

## Metrics

The worker exposes Actuator and Prometheus:

```text
http://localhost:8082/actuator/health
http://localhost:8082/actuator/metrics
http://localhost:8082/actuator/prometheus
```

Relevant meters:

- `vros.distance.client.calls{outcome=success|fallback|failure}`
- `vros.distance.client.attempts`
- `vros.distance.client.latency`
- `resilience4j.circuitbreaker.state`
- `resilience4j.circuitbreaker.calls`
- `resilience4j.retry.calls`
- `resilience4j.bulkhead.available.concurrent.calls`
- `resilience4j.ratelimiter.available.permissions`
- `resilience4j.timelimiter.calls`

The distance service exposes:

- `vros.distance.estimates`
- `vros.distance.faults.injected`

## Dashboard

Open <http://localhost:8091>. It provides:

- health for every service
- direct vs worker distance calls
- fault-mode controls (`NONE`, `SLOW`, `ERROR`, `UNAVAILABLE`)
- resilience on/off toggle
- live circuit-breaker state and transition history
- reset and recovery controls
- server-side bursts for bulkhead and rate-limiter demonstrations
- a with/without-resilience comparison
- Micrometer metric values
- delivery-request create/list/cancel

The dashboard uses nginx reverse-proxy paths, so all calls are same-origin:

```text
/api/                  -> api-gateway:8080
/worker/actuator/      -> optimization-worker:8080
/health/{service}      -> each service's actuator health endpoint
/ws                    -> notification-service:8080
```

The gateway preserves the old public paths, so `/api/v1/customers`, `/api/v1/deliveries`,
`/api/v1/scenarios`, `/api/v1/optimization` and `/api/v1/delivery-requests` keep working.

## Running and verifying

```bash
cd VROS
docker compose build
docker compose up -d

curl -fsS http://localhost:8080/api/v1/customers
curl -fsS http://localhost:8080/api/v1/vehicles
curl -fsS http://localhost:8080/api/v1/deliveries
curl -fsS http://localhost:8080/api/v1/scenarios
curl -fsS http://localhost:8080/api/v1/optimization/jobs
curl -fsS http://localhost:8082/actuator/health
curl -fsS http://localhost:8083/actuator/health
curl -fsS http://localhost:8084/actuator/health
curl -fsS http://localhost:8091/
```

Run the tests:

```bash
./mvnw clean verify
```

The resilience tests use a local JDK `HttpServer` and cover:

- successful remote call
- transient failure retried and then succeeding
- 503 fallback
- slow response timeout fallback
- `CLOSED -> OPEN -> HALF_OPEN -> CLOSED` recovery
- bulkhead rejection of a concurrent call
- rate-limiter rejection of an excess call
- disabled-resilience failure propagation
- solver use of the remote client and local bypass

Delivery-request tests cover create, list/filter, get, cancel, duplicate cancel (`409`), missing
request (`404`) and validation (`400`). Distance-service tests cover GET/POST estimates,
coordinate validation, `ERROR`, `UNAVAILABLE`, `SLOW`, and fault reset.

## Demonstrations

### Temporary failure and retry

```bash
curl -X PUT localhost:8083/api/v1/distance/fault \
  -H 'Content-Type: application/json' -d '{"mode":"ERROR"}'
curl localhost:8082/api/v1/distance/estimate
# degraded=true, attempts=3, detail contains 500
```

### Slow response and timeout

```bash
curl -X PUT localhost:8083/api/v1/distance/fault \
  -H 'Content-Type: application/json' -d '{"mode":"SLOW","slowDelayMs":1500}'
curl localhost:8082/api/v1/distance/estimate
# degraded=true, TimeLimiter timeout detail
```

### Unavailability and fallback

```bash
curl -X PUT localhost:8083/api/v1/distance/fault \
  -H 'Content-Type: application/json' -d '{"mode":"UNAVAILABLE"}'
curl localhost:8082/api/v1/distance/estimate
# degraded=true, source=LOCAL_FALLBACK
```

### Circuit breaker

```bash
for i in 1 2 3 4 5 6; do curl -s localhost:8082/api/v1/distance/estimate >/dev/null; done
curl -s localhost:8082/api/v1/distance/status
# circuitBreakerState=OPEN
curl -X PUT localhost:8083/api/v1/distance/fault \
  -H 'Content-Type: application/json' -d '{"mode":"NONE"}'
sleep 6
curl -s localhost:8082/api/v1/distance/estimate
curl -s localhost:8082/api/v1/distance/status
# HALF_OPEN -> CLOSED, transitions contains CLOSED->OPEN and OPEN->HALF_OPEN
```

### Bulkhead

```bash
curl -X PUT localhost:8083/api/v1/distance/fault \
  -H 'Content-Type: application/json' -d '{"mode":"SLOW","slowDelayMs":1500}'
curl -X POST 'localhost:8082/api/v1/distance/burst?requests=12&concurrency=12'
# some results contain "Bulkhead ... is full"
```

### Rate limiter

```bash
curl -X PUT localhost:8083/api/v1/distance/fault \
  -H 'Content-Type: application/json' -d '{"mode":"NONE"}'
curl -X POST 'localhost:8082/api/v1/distance/burst?requests=12&concurrency=1'
# 5 remote successes, 7 fallbacks with "RateLimiter ... does not permit further calls"
```

### With vs without resilience

```bash
curl -X PUT localhost:8083/api/v1/distance/fault \
  -H 'Content-Type: application/json' -d '{"mode":"UNAVAILABLE"}'

# with patterns: local degraded estimates
curl -s -X POST 'localhost:8082/api/v1/distance/burst?requests=5&concurrency=5'

# without patterns: HTTP 503 from the worker
curl -s -X POST 'localhost:8082/api/v1/distance/resilience/toggle?enabled=false'
curl -i 'localhost:8082/api/v1/distance/estimate'

# restore
curl -s -X POST 'localhost:8082/api/v1/distance/resilience/toggle?enabled=true'
```

## Design notes

- Resilience4j is configured programmatically instead of through Spring Boot auto-configuration.
  This keeps the behaviour deterministic and avoids coupling the worker to a specific
  Resilience4j Boot starter version. The Micrometer module still publishes the standard
  `resilience4j.*` meters.
- The worker only retries exceptions that are safe to repeat: I/O errors, HTTP 5xx and
  timeouts. HTTP 4xx responses are not retried.
- The fallback is intentionally local and deterministic, so a degraded optimization is still a
  valid route plan. The result carries the failure reason for observability.
- Every service owns its schema and database. A service can be deployed, scaled or restarted
  without the others, and the gateway keeps the public API stable during failures.
- Service-to-service clients use the shared `vros-platform` resilient client: HTTP timeouts,
  retry, circuit breaker, bulkhead and rate limiter. Internal endpoints are protected by a
  shared `X-Vros-Internal-Token` header and are not exposed through the gateway.
