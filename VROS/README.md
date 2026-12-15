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

Each service owns its database. There are no cross-database foreign keys. Synchronous
service-to-service reads go through `vros-platform`'s resilient REST client (timeouts, retry,
circuit breaker, bulkhead, rate limiter). Internal endpoints are protected by a shared
`X-Vros-Internal-Token` and are not routed by the gateway.

## Repository layout

| Folder | Contents |
|---|---|
| `services/` | Deployable Spring Boot microservices |
| `libs/` | Shared Maven libraries (`vros-contracts`, `vros-platform`) |
| `apps/demo-ui/` | Static dashboard (`index.html`, `css/`, `js/`) |
| `deploy/` | Multi-module Dockerfile and container init/Keycloak assets |
| `docs/` | Architecture docs, plans and generated Modulith docs |
| `http/` | Ready-to-run HTTP request examples |
| `scripts/` | Demo, benchmark and migration scripts |

`docker-compose.yml` stays at the repository root so `docker compose up` works from there.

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

## Migration

The migration plan is in `docs/architecture/monolith-to-microservices.md`. The old monolith
(`vros-app`) and its shared domain/application/infrastructure modules have been removed.
To copy data once from the old `vros` database, start the stack, then run:

```bash
./scripts/migrate-legacy-data.sh
```

The script skips tables that are missing or already populated.
