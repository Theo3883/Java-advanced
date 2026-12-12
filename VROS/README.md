# VROS

Vehicle Routing Optimization System, split into independently deployable services.

## Architecture

| Service | Host port | Responsibility | Database |
|---|---:|---|---|
| `api-gateway` | 8080 | Public REST entry point | None |
| `identity-service` | 8085 | Users and Keycloak identity mapping | `vros_identity` |
| `customer-service` | 8086 | Customers | `vros_customer` |
| `fleet-service` | 8087 | Depots, drivers, vehicles | `vros_fleet` |
| `delivery-service` | 8084 | Deliveries and delivery requests | `vros_delivery` |
| `scenario-service` | 8089 | Scenarios and optimization-problem assembly | `vros_scenario` |
| `optimization-service` | 8092 | Optimization jobs and solutions | `vros_optimization` |
| `optimization-worker` | 8082 | Kafka-driven VRP solver | None |
| `vros-distance-service` | 8083 | Distance estimation and fault injection | None |
| `notification-service` | 8093 | STOMP/WebSocket notifications | None |
| `demo-ui` | 8091 | Dashboard | None |

Infrastructure: PostgreSQL `5432`, Keycloak `8081`, Kafka `9092`, Kafka UI `8090`.
Observability: Prometheus `9090`, Grafana `3000`, Alertmanager `9093`.
Advanced overlay: Eureka `8761`, Config Server `8888`, Vault `8200`.

Each service owns its database. There are no cross-database foreign keys. Synchronous
service-to-service reads go through `vros-platform`'s resilient REST client (timeouts, retry,
circuit breaker, bulkhead, rate limiter). Internal endpoints are protected by a shared
`X-Vros-Internal-Token` and are not routed by the gateway.

## Run

```bash
docker compose build
docker compose up -d
```

Open the dashboard at <http://localhost:8091>. The gateway is <http://localhost:8080>.

For an existing PostgreSQL volume, create the per-service databases once:

```bash
for db in vros_identity vros_customer vros_fleet vros_delivery vros_scenario vros_optimization; do
  docker compose exec -T db psql -U postgres -tc "SELECT 1 FROM pg_database WHERE datname='$db'" | grep -q 1 \
    || docker compose exec -T db psql -U postgres -c "CREATE DATABASE $db"
done
```

## Verify

```bash
./mvnw clean verify
curl -fsS http://localhost:8080/api/v1/customers
curl -fsS http://localhost:8080/api/v1/vehicles
curl -fsS http://localhost:8080/api/v1/deliveries
curl -fsS http://localhost:8080/api/v1/scenarios
curl -fsS http://localhost:8080/api/v1/optimization/jobs
curl -fsS http://localhost:8091/
```

The dashboard's **Seed demo data + optimize** button creates a depot, customer, vehicle,
delivery and scenario through the gateway, submits the optimization job and polls the
solution.

## Resilience demo

```bash
# Direct call
curl 'http://localhost:8080/api/v1/distance?fromLat=44.4268&fromLng=26.1025&toLat=46.7712&toLng=23.6236'

# Through the worker's resilient client
curl 'http://localhost:8080/api/v1/worker/distance/estimate'

# Break the distance service and call the worker again: it degrades locally
curl -X PUT http://localhost:8080/api/v1/distance/fault \
  -H 'Content-Type: application/json' -d '{"mode":"UNAVAILABLE"}'
curl 'http://localhost:8080/api/v1/worker/distance/estimate'
curl -X PUT http://localhost:8080/api/v1/distance/fault \
  -H 'Content-Type: application/json' -d '{"mode":"NONE"}'
```

Cross-service resilience can be demonstrated by stopping `customer-service` and creating a
delivery; the delivery service returns `503` with a `ProblemDetail` instead of hanging.

## Observability and monitoring

Every service exposes Actuator and Micrometer Prometheus endpoints:

```bash
curl -s http://localhost:8082/actuator/health | jq
curl -s http://localhost:8082/actuator/metrics/vros.optimization.algorithm.duration | jq
curl -s http://localhost:8082/actuator/prometheus | grep vros_optimization
```

The worker records:

* `vros.optimization.algorithm.invocations{algorithm,outcome,size}` — one per solver run.
* `vros.optimization.algorithm.duration{algorithm,outcome,size}` — solver-only duration.
* `vros.optimization.solve.duration` — end-to-end asynchronous task duration.
* `vros.optimization.jobs.submitted|completed|failed|retried|dead_lettered`.
* `vros.optimization.inflight` — currently executing solver tasks.

Prometheus, Grafana and Alertmanager start with the normal stack:

```bash
docker compose up -d prometheus alertmanager grafana
open http://localhost:9090   # Prometheus targets/rules
open http://localhost:3000   # Grafana, admin/admin, dashboard "VROS Optimization & JVM"
open http://localhost:9093   # Alertmanager
```

The provisioned dashboard shows request rate, algorithm p50/p95/p99 by problem size,
end-to-end latency, in-flight tasks, JVM heap/GC, failures and Kafka lag. Alerts fire when
heap > 85% or algorithm p95 > 5 seconds.

Compare problem sizes:

```bash
SCENARIO_IDS="1 2 3" JOBS=20 OUT=docs/benchmark-results.md \
  ./scripts/benchmark-problem-sizes.sh
```

Structured logs and correlation ids:

```bash
SPRING_PROFILES_ACTIVE=dev,structured docker compose up -d
docker compose logs -f optimization-worker | jq
# correlationId/jobId are top-level ECS fields; every HTTP response also returns
# X-Correlation-Id and X-Request-Id.
```

Full details: `docs/observability-and-cloud-plan.md`.

## Advanced: discovery, config and Vault

Use the overlay to add Eureka, Spring Cloud Config, Vault, Spring Cloud Gateway `lb://`
routes and a second distance-service replica:

```bash
docker compose -f docker-compose.yml -f docker-compose.advanced.yml up -d --build

open http://localhost:8761       # Eureka: all services + two distance instances
open http://localhost:8888/optimization-worker/dev
curl -s -H "X-Vault-Token: root" http://localhost:8200/v1/secret/data/vros | jq
```

Verify gateway load balancing (the distance service returns `X-Instance-Id`):

```bash
for i in $(seq 1 10); do
  curl -s -D - -o /dev/null http://localhost:8080/api/v1/distance/fault \
    | grep -i '^x-instance-id:'
done
```

Refresh worker configuration without a restart:

```bash
# edit vros.worker.simulated-delay-ms in config-repo/optimization-worker-dev.properties
curl -X POST http://localhost:8082/actuator/refresh
```

The `docker-compose.advanced.yml` overlay sets `SPRING_PROFILES_ACTIVE=dev,cloud` (and
`dev,scg,cloud` for the gateway). In that profile the worker and the services with
service-to-service clients resolve dependencies through Eureka (`lb`-style service ids)
instead of fixed host/port URLs. Without the overlay, all cloud features stay disabled and
the original custom gateway keeps working.

## Migration

The migration plan is in `docs/monolith-to-microservices-plan.md`. The old monolith
(`vros-app`) and its shared domain/application/infrastructure modules have been removed.
To copy data once from the old `vros` database, start the stack, then run:

```bash
./scripts/migrate-legacy-data.sh
```

The script skips tables that are missing or already populated.
