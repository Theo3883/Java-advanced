# Plan: replace the `vros-app` monolith with microservices

Status: proposed
Branch: `feature/monolith-to-microservices` (to be created from `feature/microservices-resilience`)

## Goal

Turn every business capability currently hosted by `vros-app` into an independently
deployable service, move each capability's data under that service's ownership, route all
traffic through an API gateway, and then delete the monolith and its shared
domain/application/infrastructure modules.

The existing `optimization-worker`, `vros-distance-service`,
`vros-delivery-request-service` and `demo-ui` are kept and integrated into the target
architecture. `vros-delivery-request-service` is merged into the new `delivery-service`
so that VROS has one delivery bounded context instead of two overlapping ones.

## Non-goals

- Rewriting the VRP solver. The worker's solver stays as it is.
- Introducing a service mesh, Kubernetes, or a full observability stack.
- Preserving the old shared database schema. Data is migrated once per service, then the
  old schema is retired.
- Keeping `vros-app` as a permanent "backend for frontend". It is deleted at the end.

## Current state

### Runtime

| Component | Port | Responsibility |
|---|---:|---|
| `vros-app` | 8080 | REST API, OpenAPI, STOMP WebSocket, security, Liquibase, devtools |
| `optimization-worker` | 8082 | Kafka-driven VRP solver and resilient distance client |
| `vros-distance-service` | 8083 | Haversine distance and fault injection |
| `vros-delivery-request-service` | 8084 | Delivery-request intake with its own H2 database |
| `demo-ui` | 8091 | Static dashboard and nginx reverse proxy |

### Code modules

| Module | Contents | Problem for microservices |
|---|---|---|
| `vros-domain` | Customer, delivery, fleet, identity, optimization and scenario domain models and repository ports | Shared by every capability; not independently deployable |
| `vros-application` | Services and module listeners for all capabilities | Contains cross-module calls such as scenario → delivery/fleet |
| `vros-infrastructure` | JPA entities, adapters, Kafka listeners, seeder | One persistence model and one datasource for all capabilities |
| `vros-contracts` | Kafka event records | Reusable as the event contract module |
| `vros-app` | REST controllers, DTOs, security, WebSocket, Liquibase, tests | The monolith runtime that must be removed |

### Database tables currently owned by the monolith

`depots`, `drivers`, `customers`, `vehicles`, `deliveries`, `scenarios`,
`scenario_vehicles`, `scenario_deliveries`, `users`, `optimization_jobs`,
`optimization_solutions`.

The current JPA model also couples modules through entity relationships:

- `DeliveryEntity` → `CustomerEntity`, `DriverEntity`
- `ScenarioEntity` → `VehicleEntity`, `DeliveryEntity`
- `VehicleEntity` → `DepotEntity`, `DriverEntity`
- `CustomerEntity` / `DriverEntity` → `UserEntity`

These relationships must be replaced by IDs and service-owned snapshots before the
modules can be extracted.

### Current API surface

| Path | Owner today |
|---|---|
| `/api/v1/users/**` | `CurrentUserController`, `UserSyncService` |
| `/api/v1/customers/**` | `CustomerController` |
| `/api/v1/vehicles/**` | `VehicleController` |
| `/api/v1/deliveries/**` | `DeliveryController` |
| `/api/v1/scenarios/**` | `ScenarioController` |
| `/api/v1/optimization/**` | `OptimizationController` |
| `/ws/**` | `WebSocketConfig`, `StompProgressBroadcaster` |
| `/api/v1/delivery-requests/**` | `vros-delivery-request-service` |
| `/api/v1/distance/**` | `vros-distance-service` |
| `/api/v1/distance/**` under the worker | `DistanceClientController` |

## Target architecture

### Services and ports

| Service | Port | Bounded context | Data owned |
|---|---:|---|---|
| `api-gateway` | 8080 | Edge routing, CORS, request IDs, WebSocket proxy | None |
| `identity-service` | 8085 | Users, Keycloak subject registry, `/users/me` | `vros_identity` |
| `customer-service` | 8086 | Customers and customer profiles | `vros_customer` |
| `fleet-service` | 8087 | Depots, drivers and vehicles | `vros_fleet` |
| `delivery-service` | 8084 | Deliveries and delivery requests | `vros_delivery` |
| `scenario-service` | 8089 | Scenarios and scenario membership | `vros_scenario` |
| `optimization-service` | 8092 | Optimization jobs, solutions and status API | `vros_optimization` |
| `optimization-worker` | 8082 | VRP solving and distance-client resilience | None (dedup cache only) |
| `vros-distance-service` | 8083 | Distance estimation | None |
| `notification-service` | 8093 | STOMP/WebSocket progress and result broadcasts | None |
| `demo-ui` | 8091 | Dashboard | None |

Existing infrastructure stays: PostgreSQL `5432`, Keycloak `8081`, Kafka `9092`,
Kafka UI `8090`.

`api-gateway` becomes the only public entry point. `demo-ui` calls the gateway, not the
individual services.

### Data ownership rules

1. Each service has its own database. No service reads another service's tables.
2. Cross-service references are IDs plus a local snapshot of the fields needed for the
   service's own decisions. For example, `scenario-service` stores the vehicle IDs and a
   snapshot of capacity/depot coordinates needed to build an optimization problem.
3. No foreign keys cross database boundaries.
4. All cross-service state changes are published as events through a transactional
   outbox. Consumers are idempotent and deduplicate by event ID.
5. Reads that need fresh data use a synchronous REST call with resilience. Writes never
   depend on a synchronous fan-out that can leave partial state; they validate and fail
   fast, then publish an event.

### Service responsibilities

#### `api-gateway`

- Spring Cloud Gateway on WebFlux.
- Routes the old paths to the owning services so clients and the demo UI keep working:
  - `/api/v1/users/**` → `identity-service`
  - `/api/v1/customers/**` → `customer-service`
  - `/api/v1/vehicles/**` → `fleet-service`
  - `/api/v1/deliveries/**`, `/api/v1/delivery-requests/**` → `delivery-service`
  - `/api/v1/scenarios/**` → `scenario-service`
  - `/api/v1/optimization/**` → `optimization-service`
  - `/api/v1/distance/**` → `vros-distance-service`
  - `/api/v1/worker/**` or the worker's current distance admin paths → `optimization-worker`
  - `/ws/**` → `notification-service`
- Propagates `Authorization`, adds `X-Request-Id`, applies CORS, exposes aggregated health
  and service discovery links for the dashboard.
- Contains no business logic and no database.

#### `identity-service`

- Owns `users` and the mapping `keycloak subject → internal user id`.
- `GET /api/v1/users/me` and `POST /api/v1/users/me/customer-profile` move here.
- The customer-profile operation calls `customer-service` to create/update the profile;
  it does not write customer data itself.
- Publishes `UserRegistered` / `UserVerified` events so customer and fleet services can
  link pre-existing profiles by verified email.
- Every other service still validates JWTs locally; identity-service is not on the
  authentication hot path.

#### `customer-service`

- Owns `customers`, including coordinates and optional `user_id`.
- Keeps the existing customer CRUD and search endpoints.
- Publishes `CustomerCreated`, `CustomerUpdated`, `CustomerDeleted` with the fields needed
  by delivery and scenario.
- Ownership checks use the customer's stored `user_id`/subject; no remote call to
  identity-service is required for the common path.

#### `fleet-service`

- Owns `depots`, `drivers` and `vehicles`.
- Keeps the existing vehicle CRUD, available-vehicle query and driver/depot services.
- Publishes `VehicleCreated/Updated/Deleted`, `DepotUpdated`, `DriverUpdated` with
  capacity, availability and depot coordinates.
- Vehicle/driver assignment stays inside this service.

#### `delivery-service`

- Replaces both `DeliveryController` in the monolith and
  `vros-delivery-request-service`.
- Owns `deliveries` and `delivery_requests`.
- Keeps `/api/v1/deliveries/**` and `/api/v1/delivery-requests/**`.
- Stores `customer_id` and `assigned_driver_id` as references; validates them through
  `customer-service` and `fleet-service` clients with timeouts and circuit breakers.
- Publishes `DeliveryCreated/Updated/Cancelled` with customer coordinates, quantity and
  assignment.
- The delivery-request lifecycle remains `NEW → CANCELLED`; the old H2 data is either
  exported/imported once or deliberately discarded and documented.

#### `scenario-service`

- Owns `scenarios`, `scenario_vehicles` and `scenario_deliveries`.
- Keeps scenario CRUD and search.
- On create/update, validates referenced vehicles and deliveries through the fleet and
  delivery clients. A failed validation returns `409`/`503`; no partial scenario is saved.
- Maintains a local projection of vehicle/delivery snapshots from events so that
  optimization-problem assembly does not require a synchronous fan-out on every request.
- Exposes an internal endpoint `GET /internal/scenarios/{id}/problem` returning the
  `OptimizationProblem` shape expected by `optimization-service`.
- Publishes `ScenarioCreated/Updated/Deleted`.

#### `optimization-service`

- Owns `optimization_jobs` and `optimization_solutions`.
- Keeps `/api/v1/optimization/**` (submit, get job, get solution, list).
- On submit:
  1. loads the problem from `scenario-service`;
  2. validates it;
  3. persists a `PENDING` job;
  4. publishes `OptimizationRequestEvent` to Kafka;
  5. marks the job `QUEUED` or `SUBMISSION_FAILED`.
- Consumes ACK, progress and result topics, updates the job/solution, and publishes
  `OptimizationJobUpdated` for the notification service.
- The existing worker stays the compute tier; this service is the API and persistence
  tier.

#### `notification-service`

- Owns no data.
- Consumes optimization progress/result/job events and broadcasts the existing STOMP
  payloads on `/topic/optimization/{jobId}` and `/topic/optimization`.
- Keeps the same STOMP authentication rules and dev-bypass behavior.
- Extracted from `StompProgressBroadcaster`, `WebSocketConfig` and
  `StompAuthChannelInterceptor`.

#### `optimization-worker` and `vros-distance-service`

- Keep their current responsibilities and resilience features.
- The worker's distance client remains the reference implementation for the shared
  resilience starter.
- The worker's admin/demo endpoints stay available in the demo profile and are protected
  in production.

### Event contracts

`vros-contracts` remains the home for Kafka payloads. Add a common envelope:

```json
{
  "eventId": "uuid",
  "eventType": "CustomerUpdated",
  "version": 1,
  "occurredAt": "2026-01-01T00:00:00Z",
  "aggregateId": "42",
  "payload": {}
}
```

New topics:

| Topic | Producer | Consumers |
|---|---|---|
| `vros.identity.events` | identity-service | customer-service, fleet-service |
| `vros.customer.events` | customer-service | delivery-service, scenario-service |
| `vros.fleet.events` | fleet-service | delivery-service, scenario-service |
| `vros.delivery.events` | delivery-service | scenario-service |
| `vros.scenario.events` | scenario-service | optimization-service |
| `vros.optimization.jobs` | optimization-service | notification-service |
| existing `vros.optimization.requests/acks/results/progress` | optimization-service / worker | worker / optimization-service / notification-service |

Rules:

- Events are versioned and additive-only.
- Consumers store processed event IDs for idempotency.
- Producers write to an outbox table in the same transaction as the business change.
- A scheduled outbox publisher sends events and marks them published; failures are retried
  with backoff and visible metrics.

## API mapping

| Old endpoint | New owner | Compatibility |
|---|---|---|
| `GET/POST/PUT/DELETE /api/v1/customers/**` | customer-service | Same paths through gateway |
| `GET/POST/PUT/DELETE /api/v1/vehicles/**` | fleet-service | Same paths through gateway |
| `GET/POST/PUT/DELETE /api/v1/deliveries/**` | delivery-service | Same paths through gateway |
| `GET/POST /api/v1/delivery-requests/**` | delivery-service | Same paths through gateway |
| `GET/POST/PUT/DELETE /api/v1/scenarios/**` | scenario-service | Same paths through gateway |
| `GET/POST /api/v1/optimization/**` | optimization-service | Same paths through gateway |
| `GET/POST /api/v1/users/**` | identity-service | Same paths through gateway |
| `/ws/**` | notification-service | Gateway WebSocket route |
| `/api/v1/distance/**` | vros-distance-service | Gateway route |
| worker distance demo endpoints | optimization-worker | Gateway route, demo profile only |

The gateway preserves paths, so the demo UI and HTTP files need only their base URL
changed from `http://localhost:8080` to the gateway.

## Migration strategy

The migration is a strangler migration. The monolith stays deployable until every
capability has a working replacement and the gateway cutover is complete.

### Phase 0 — Baseline and guardrails

1. Create `feature/monolith-to-microservices` from the current branch.
2. Capture the baseline: `./mvnw clean verify`, `docker compose build`,
   `docker compose up -d`, and the existing smoke curls.
3. Write OpenAPI specs for the existing public API before moving anything.
4. Add an architecture rule that no new code may introduce a new cross-module JPA
   relationship or a new shared table.
5. Add a service skeleton and shared build conventions:
   - `vros-security-starter`
   - `vros-resilience-starter`
   - `vros-test-support`
   - a common `Dockerfile` template with a `MODULE` build argument
6. Add Compose profiles so the old monolith and new services can run side by side during
   the migration.

Exit criteria: no behavior change, baseline build and smoke tests still pass.

### Phase 1 — Decouple the monolith's persistence model

This is the most important prerequisite. Extracting code without removing shared
persistence would produce a distributed monolith.

1. Replace cross-module entity relationships with IDs:
   - `DeliveryEntity` stores `customerId`, `assignedDriverId`.
   - `ScenarioEntity` stores vehicle/delivery IDs or snapshot rows instead of
     `@ManyToMany` to fleet/delivery entities.
   - `CustomerEntity`/`DriverEntity` store `userId` instead of `@ManyToOne UserEntity`.
2. Introduce module-owned snapshot tables or JSON columns for fields needed across
   boundaries (customer coordinates on delivery; vehicle capacity and depot coordinates
   on scenario).
3. Replace cross-module service calls with ports:
   - scenario → delivery/fleet becomes a `DeliveryCatalog` / `FleetCatalog` port.
   - optimization problem assembly becomes a scenario-owned projection.
4. Add the transactional outbox table and publisher.
5. Split the Liquibase changelog by module so each changelog can move with its service.
6. Port the existing tests to the new ID-based model.

Exit criteria: the monolith still passes its tests, but no module reads another module's
tables and no entity relationship crosses a module boundary.

### Phase 2 — Extract the leaf services

Order: `identity-service` → `customer-service` → `fleet-service`.

For each service:

1. Create the Spring Boot module with its own `pom.xml`, main class, configuration and
   Liquibase changelog.
2. Move the relevant domain, application, persistence and REST code into the service.
3. Replace the monolith repository adapter with a REST adapter that calls the new service
   during the transition, or route the public API directly to the new service and stop
   the monolith from writing that context.
4. Create the service database and migrate data once.
5. Add contract and integration tests.
6. Add the gateway route behind a per-context feature flag.

Cut over one context at a time. The gateway flag can send a path to the monolith or to the
new service; the old database is kept read-only for rollback until the context is stable.

Exit criteria per service: API parity, data counts match, gateway route works, rollback
flag works, and the monolith no longer writes that context's tables.

### Phase 3 — Extract delivery and scenario

1. Create `delivery-service` and merge `vros-delivery-request-service` into it.
2. Move `deliveries` and `delivery_requests` into `vros_delivery`.
3. Replace customer/driver entity references with IDs and validate through resilient
   clients.
4. Create `scenario-service` with scenario membership and snapshot projections.
5. Move the optimization-problem assembly into scenario-service.
6. Update `optimization-service` (still inside the monolith at this point) to call the
   scenario problem endpoint instead of joining tables.
7. Cut over `/api/v1/deliveries/**`, `/api/v1/delivery-requests/**` and
   `/api/v1/scenarios/**`.

Exit criteria: delivery and scenario CRUD work through the gateway; scenario creation
rejects missing references cleanly; optimization submission still works.

### Phase 4 — Extract optimization and notification

1. Create `optimization-service` with `optimization_jobs` and `optimization_solutions`.
2. Move `OptimizationController`, `OptimizationServiceImpl`, Kafka ACK/progress/result
   listeners and the optimization metrics.
3. Create `notification-service` with the STOMP configuration, auth interceptor and
   broadcaster.
4. Publish `OptimizationJobUpdated` events from optimization-service and consume them in
   notification-service.
5. Cut over `/api/v1/optimization/**` and `/ws/**`.

Exit criteria: submit → ACK → progress → result → solution works end to end through the
gateway; WebSocket subscribers receive the same notifications as before.

### Phase 5 — Gateway cutover and demo UI

1. Make `api-gateway` the only public entry point on 8080.
2. Remove the monolith route from the gateway.
3. Point `demo-ui` nginx at the gateway, or replace nginx with gateway static hosting.
4. Update the dashboard health list, links and demo text.
5. Add a service map and an end-to-end "create customer → vehicle → delivery → scenario →
   optimize" flow.
6. Keep the resilience dashboard and add service-to-service failure drills.

Exit criteria: every public path is served by a microservice; no request reaches
`vros-app`.

### Phase 6 — Delete the monolith and legacy modules

Delete:

- `vros-app/`
- `vros-domain/`
- `vros-application/`
- `vros-infrastructure/`

Keep:

- `vros-contracts/` (Kafka events and shared error/response contracts)
- `vros-security-starter/`
- `vros-resilience-starter/`
- `vros-test-support/`
- the service modules
- `docker/` and `demo-ui`

Update:

- root `pom.xml` modules
- `docker/app.Dockerfile` module list
- `docker-compose.yml` (remove `vros-app`, add all services, update `demo-ui` dependencies)
- `docker/init/` database creation scripts
- `docker/demo-ui/nginx.conf` and dashboard text
- `http/*.http` base URLs
- `docs/microservices-resilience.md` and this plan
- any scripts that start `vros-app`

Remove obsolete artifacts:

- the old monolith Liquibase changelog after the data migration is verified
- the `vros_delivery_data` H2 volume after the delivery-request data is migrated
- monolith-only tests, replaced by per-service tests and contract tests

Exit criteria: `rg 'vros-app'` returns only historical documentation, and
`./mvnw clean verify` builds only microservices and shared starters.

### Phase 7 — Data migration and decommission

1. Create one PostgreSQL database per service in the same Postgres instance for local
   development:
   `vros_identity`, `vros_customer`, `vros_fleet`, `vros_delivery`, `vros_scenario`,
   `vros_optimization`.
2. Add a `docker/init/02-service-databases.sql` script that creates the databases and
   roles.
3. Add Liquibase changelogs per service, based on the old schema but without cross-database
   foreign keys.
4. Write a one-time migration job/script:
   - copy rows with IDs preserved;
   - reset sequences with `setval`;
   - validate row counts and orphan references;
   - export the H2 delivery-request rows to CSV/JSON if they must be preserved.
5. Run the migration against a copy first and compare counts.
6. Keep the old `vros` database read-only for one release as a rollback source.
7. Drop the old database and schema after the rollback window.

Exit criteria: every service starts against its own empty database and its Liquibase
changelog creates the schema; the migrated data passes validation; the old database is no
longer referenced.

## Cross-cutting design

### Security

- Extract `vros-security-starter` from `SecurityConfig`, `DevAuthenticationFilter`,
  `KeycloakJwtAuthenticationConverter`, `AudienceValidator`, `SecurityProblemSupport` and
  `MethodSecurityConfig`.
- Every service validates JWTs locally against Keycloak. The gateway also validates and
  propagates the token (defense in depth).
- Each service owns its authorization rules. Do not centralize business authorization in
  the gateway.
- Ownership checks stay local by storing the owning subject/user ID on the service's own
  records. Avoid a synchronous identity lookup on every request.
- Add a Keycloak confidential client `vros-internal` with client credentials for
  service-to-service calls. `RestClient` interceptors obtain and cache tokens.
- Dev bypass remains profile-gated and must never be enabled in production.
- The gateway strips external access to `/actuator/**` except health/info, and to worker
  admin endpoints unless the demo profile is active.

### Resilience

- Extract `vros-resilience-starter` from the worker's `ResilientDistanceClient`
  configuration: programmatic Resilience4j decorators, externalized properties, Micrometer
  metrics and a status endpoint.
- Default order for service clients:
  `RateLimiter -> Bulkhead -> CircuitBreaker -> Retry -> TimeLimiter -> HTTP`.
- Reads may use a stale-cache or degraded fallback. Writes fail fast with `503` and a
  `Retry-After` header; never retry a non-idempotent write without an idempotency key.
- Every client has:
  - connect/read timeout;
  - bounded retry for transient/idempotent failures;
  - circuit breaker with configurable thresholds and half-open probes;
  - bulkhead and rate limiter sized to the caller;
  - metrics and logs tagged with the target service.
- Scenario problem assembly must not silently optimize partial data. If a required
  snapshot is missing and the source is unavailable, return a clear `503`/`409`.
- Add idempotency keys to create endpoints and Kafka consumers.

### Observability

- Actuator health, liveness, readiness and Prometheus on every service.
- Common tags: `service`, `version`, `instance`.
- Gateway-generated `X-Request-Id` propagated through REST and Kafka headers.
- Micrometer Tracing with a simple exporter (logging or OTLP) for the demo.
- Dashboard panels for service health, latency, error rate, circuit-breaker state and
  bulkhead/rate-limiter rejections.

### Contracts and testing

- Publish OpenAPI 3 per service; keep the old paths stable.
- Generate typed clients from OpenAPI into per-service client modules, or use
  hand-written `RestClient` adapters behind ports until generation is set up.
- Keep Kafka events in `vros-contracts` with an envelope and version.
- Test pyramid per service:
  - unit tests for domain rules;
  - `@WebMvcTest` for controllers and security;
  - `@DataJpaTest` for persistence;
  - Testcontainers integration tests for PostgreSQL and Kafka;
  - resilience tests for timeout, retry, circuit breaker, bulkhead and rate limiter;
  - consumer-driven contract tests for events and REST clients.
- Add an ArchUnit rule per service: no dependency on another service's packages and no
  shared JPA entities.
- Add a migration verification test/script comparing old and new row counts.

## Commit plan

Keep each commit small and verify after each one.

1. `docs(plan): add monolith to microservices decomposition plan`
2. `feat(platform): add shared security, resilience and test starters`
3. `refactor(persistence): remove cross-module entity relationships and add outbox`
4. `feat(identity): extract identity service`
5. `feat(customer): extract customer service`
6. `feat(fleet): extract fleet service`
7. `feat(delivery): extract delivery service and merge delivery requests`
8. `feat(scenario): extract scenario service and problem assembly`
9. `feat(optimization): extract optimization service and notification service`
10. `feat(gateway): add API gateway and route all services`
11. `chore(monolith): delete vros-app and legacy shared modules`
12. `docs: update runbook, dashboard and verification steps`

After every commit:

```bash
./mvnw clean verify
docker compose build
docker compose up -d
curl -fsS http://localhost:8080/actuator/health
curl -fsS http://localhost:8080/api/v1/customers
curl -fsS http://localhost:8080/api/v1/vehicles
curl -fsS http://localhost:8080/api/v1/deliveries
curl -fsS http://localhost:8080/api/v1/scenarios
curl -fsS http://localhost:8080/api/v1/optimization/jobs
curl -fsS http://localhost:8091/
```

During the migration, run the targeted service's build and smoke test first, then the
full compose build.

## Risks and mitigations

| Risk | Mitigation |
|---|---|
| Distributed monolith: services still share tables or deploy together | Enforce database-per-service, no shared JPA entities, ArchUnit rules, independent Compose services |
| Data inconsistency during migration | One-time copy, row-count/orphan checks, read-only old database, gateway rollback flag |
| Partial writes across services | Outbox, idempotent consumers, sagas/compensations, fail-fast validation |
| Increased latency from synchronous calls | Local snapshots/read models, parallel calls, timeouts, caching, circuit breakers |
| Security gaps between services | JWT validation everywhere, client-credentials for internal calls, no dev bypass in prod |
| API breakage | Gateway preserves paths, OpenAPI contract tests, version events additively |
| Operational complexity | Compose profiles, healthchecks, consistent Dockerfile, per-service dashboards |
| Scope creep | Phased delivery; monolith stays until parity; delete only after cutover |

## Definition of done

- `vros-app`, `vros-domain`, `vros-application` and `vros-infrastructure` are deleted.
- Every business capability runs as its own Spring Boot service with its own database.
- `api-gateway` is the only public entry point.
- The demo UI works against the gateway, including the resilience and optimization flows.
- `./mvnw clean verify` passes.
- `docker compose build` and `docker compose up -d` pass.
- End-to-end smoke test succeeds: customer → vehicle → delivery → scenario → optimization
  → solution.
- Failure drills succeed: stop a dependency, observe timeout/retry/circuit-breaker
  behavior, and confirm the documented fallback or error.
- Data migration validation passes and the old database is retired.
- Documentation, HTTP files and scripts reference only the microservices.
