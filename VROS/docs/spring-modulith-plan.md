# Spring Modulith implementation plan

This plan refactors VROS into a modular monolith while keeping the existing Maven build
units. Spring Modulith modules are package-based, so each business capability gets a
top-level package directly under `org.vros`:

| Modulith module | Responsibility | Public API | Implementation |
|---|---|---|---|
| `identity` | Local projection of Keycloak users | `org.vros.identity.api` | `org.vros.identity.internal` |
| `customer` | Customer profiles and coordinates | `org.vros.customer.api` | `org.vros.customer.internal` |
| `fleet` | Depots, drivers and vehicles | `org.vros.fleet.api` | `org.vros.fleet.internal` |
| `delivery` | Deliveries, criteria search and driver assignment | `org.vros.delivery.api` | `org.vros.delivery.internal` |
| `scenario` | VRP scenario composition | `org.vros.scenario.api` | `org.vros.scenario.internal` |
| `optimization` | Job lifecycle and Kafka event adapters | `org.vros.optimization.api` | `org.vros.optimization.internal` |

`org.vros.shared` is a deliberately small shared kernel (coordinates, `Person`, domain
exceptions). Cross-cutting technical packages (`api`, `security`, `infrastructure`,
`devtools`, `contracts`) remain outside the business modules.

## Steps

1. Add the Spring Modulith BOM, starters, JDBC event registry and test support.
2. Extract the shared kernel and the identity capability.
3. Extract customer, fleet, delivery, scenario and optimization packages into
   `api` (public) and `internal` (implementation) subpackages.
4. Remove the `Customer -> Delivery` back-reference so the module graph stays acyclic.
5. Add `@ApplicationModule(allowedDependencies = ...)` and `@NamedInterface("api")`.
6. Publish `ScenarioCreatedEvent` from the scenario module and handle it in optimization.
   (Publishing a delivery-assignment event from delivery to fleet would introduce a
   `delivery -> fleet -> delivery` cycle, so the event flows in the opposite direction.)
7. Persist the transactional event publication registry in the configured database.
8. Add JUnit/ArchUnit tests, an `@ApplicationModuleTest`, and generated diagrams.
9. Document the actual dependency graph, remaining coupling and improvements in
   [`spring-modulith.md`](spring-modulith.md).

## Verification after every commit

- `docker compose up -d db kafka keycloak kafka-ui`
- `./mvnw clean verify`
- start the API with the `dev` profile and run `curl` smoke checks for scenarios,
  customers, deliveries, vehicles and optimization.
