# VROS Spring Modulith architecture

VROS is a modular monolith. The Maven modules remain the build units, while Spring Modulith
verifies the business boundaries inside them. Every business capability lives in a top-level
package below `org.vros`, exposes a named `api` interface and keeps its implementation in
`internal`.

## Modules

| Module | Responsibility | Public API | Implementation |
|---|---|---|---|
| `identity` | Local projection of Keycloak users | `org.vros.identity.api` | `org.vros.identity.internal` |
| `customer` | Customer profiles and coordinates | `org.vros.customer.api` | `org.vros.customer.internal` |
| `fleet` | Depots, drivers and vehicles | `org.vros.fleet.api` | `org.vros.fleet.internal` |
| `delivery` | Deliveries, criteria search and driver assignment | `org.vros.delivery.api` | `org.vros.delivery.internal` |
| `scenario` | VRP scenario composition | `org.vros.scenario.api` | `org.vros.scenario.internal` |
| `optimization` | Job lifecycle and asynchronous optimization events | `org.vros.optimization.api` | `org.vros.optimization.internal` |

`org.vros.shared` is the deliberately small shared kernel (`Coordinates`, `Person`, domain
exceptions). Technical packages (`api`, `security`, `infrastructure`, `devtools`, `contracts`)
stay outside the business modules because they are delivery mechanisms or cross-cutting
adapters, not business capabilities.

## Dependency graph

```text
identity  <-  customer
identity  <-  fleet
customer  <-  delivery  ->  fleet
delivery  <-  scenario  ->  fleet
scenario  <-  optimization   (event listener)
```

The generated C4 component diagram is
[docs/modulith/components.puml](modulith/components.puml). Per-module diagrams and canvases are
generated next to it:

- [module-identity.puml](modulith/module-identity.puml)
- [module-customer.puml](modulith/module-customer.puml)
- [module-fleet.puml](modulith/module-fleet.puml)
- [module-delivery.puml](modulith/module-delivery.puml)
- [module-scenario.puml](modulith/module-scenario.puml)
- [module-optimization.puml](modulith/module-optimization.puml)

Run `ModuleDocumentationTest` to regenerate them. `all-docs.adoc` aggregates all diagrams and
module canvases.

## Boundaries

Each module root is annotated with `@ApplicationModule` and declares its allowed dependencies
by named interface. For example:

```java
@ApplicationModule(
        displayName = "Delivery",
        allowedDependencies = {"customer :: api", "fleet :: api"})
package org.vros.delivery;
```

Each public API package is annotated with `@NamedInterface("api")`, so other modules cannot
reach implementation types. Two layers of tests enforce this:

- `ModularityTest` runs `ApplicationModules.verify()`, which rejects undeclared module
  dependencies and access to non-exposed packages.
- `ArchitectureTest` checks with ArchUnit that APIs do not depend on internals, business modules
  do not depend on technical outer layers, and top-level packages stay free of cycles.

Module detection is explicit:

```properties
spring.modulith.detection-strategy=explicitly-annotated
```

This keeps packages such as `org.vros.api` and `org.vros.infrastructure` out of the module model.

## Synchronous communication

Modules call each other only through the public API. `ScenarioServiceImpl` uses
`DeliveryService` and `VehicleService` to validate that referenced deliveries and vehicles
exist before persisting a scenario. It never touches their repositories or entities.

## Domain event

Creating a scenario publishes `ScenarioCreatedEvent` from the scenario module:

```java
events.publishEvent(new ScenarioCreatedEvent(saved.getId(), saved.getName(), Instant.now()));
```

`ScenarioCreatedListener` in the optimization module consumes it with
`@ApplicationModuleListener`. This is intentionally a one-way event edge:
`optimization -> scenario`. Keeping the delivery-assignment event inside the fleet module would
have created a `delivery -> fleet -> delivery` package cycle because delivery already uses the
fleet API for the assigned driver.

The event is published inside a transaction, so Spring Modulith stores it in the persistent JDBC
event publication registry (`event_publication` table) and removes/completes it after the
asynchronous listener succeeds. `EventPublicationRegistryTest` verifies the persisted publication
and completion against the test database.

## Coupling and improvements

**What improved**

- Business capabilities are now visible in the package structure instead of being spread over
  layered `domain`/`application` packages.
- Module APIs are explicit and enforced; the web layer can only use public application services.
- The `Customer -> Delivery` back-reference was removed, eliminating an avoidable cycle.
- Cross-module side effects use events instead of direct calls, so optimization can react to new
  scenarios without the scenario module knowing about optimization.
- The persistent registry makes asynchronous event delivery restart-safe.
- Generated diagrams give a living view of the dependency graph.

**Remaining coupling**

- `delivery.api.Delivery` still embeds `fleet.api.Driver` and `customer.api.Customer`, and
  `scenario.api.Scenario` embeds `delivery.api.Delivery` and `fleet.api.Vehicle`. This is
  acceptable aggregate composition today, but replacing embedded objects with identifiers would
  reduce coupling further.
- `optimization` depends on `scenario` only for the event type. If more modules need to consume
  scenario events, their event contracts could move to a small published-events module.
- Infrastructure adapters intentionally implement module-internal ports. They are outside the
  module model, which keeps persistence details from leaking into business code.
- The event registry needs a retention policy for completed publications in long-running
  environments; this can be configured with `spring.modulith.events.completed-retention-duration`.

## Verification

```bash
docker compose up -d
./mvnw clean verify
```

Start the API with the `dev` profile and smoke-test:

```bash
curl -fsS http://localhost:8080/api/v1/customers
curl -fsS http://localhost:8080/api/v1/vehicles
curl -fsS http://localhost:8080/api/v1/deliveries
curl -fsS http://localhost:8080/api/v1/scenarios
curl -fsS http://localhost:8080/api/v1/optimization/jobs
curl -fsS http://localhost:8080/api/v1/scenarios/9
```
