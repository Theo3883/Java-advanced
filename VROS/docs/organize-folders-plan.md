# Repository organization plan

Branch: `docs/organize-folders-plan`

## Goal

Make the VROS repository easier to read and navigate by grouping related files into
predictable folders, without changing runtime behavior or public APIs.

The plan is split into phases ordered from lowest to highest risk. Each phase can be
reviewed and merged independently.

## Current state findings

- Root mixes Maven modules, operational assets, docs, IDE files and stale artifacts:
  - Maven modules: 10 services plus `vros-contracts` and `vros-platform`.
  - Empty/leftover directories not listed in the parent `pom.xml`:
    `config-server/`, `discovery-server/`, `vros-observability/` (only `target/` remains).
  - Stray compiler output and caches: `org/` (Kafka class files), `__pycache__/`,
    `jmh-result.text`, `.DS_Store`. There is no `.gitignore`.
- `docker/demo-ui/index.html` is a single 684-line file mixing markup, styles and scripts.
- Service Java packages use a small, consistent set of names
  (`api`, `domain`, `client`, `config`, `security`, `messaging`), but `api` mixes
  controllers, DTOs, mappers and application services. Some services are flatter than
  others:
  - `vros-distance-service` places most classes directly in `org.vros.distance`.
  - `optimization-worker`'s `distance` package holds 13 files covering client, config,
    DTOs, controller, metrics and exceptions.
- Docs contain one-off migration/assignment plans next to generated Modulith docs.
- `http/` files and `scripts/` are already grouped reasonably.

## Target structure

```text
VROS/
├── services/                     # deployable Spring Boot services (phase 4, optional)
│   ├── api-gateway/
│   ├── identity-service/
│   ├── customer-service/
│   ├── fleet-service/
│   ├── delivery-service/
│   ├── scenario-service/
│   ├── optimization-service/
│   ├── optimization-worker/
│   ├── notification-service/
│   └── vros-distance-service/
├── libs/                         # shared Maven libraries (phase 4, optional)
│   ├── vros-contracts/
│   └── vros-platform/
├── apps/
│   └── demo-ui/                  # dashboard split into html/css/js
├── deploy/
│   ├── app.Dockerfile
│   ├── docker/
│   │   ├── init/
│   │   └── keycloak/
│   └── docker-compose.yml        # may stay at root if tooling prefers it
├── docs/
│   ├── architecture/
│   ├── plans/
│   └── modulith/
├── http/
├── scripts/
├── pom.xml
├── README.md
└── .gitignore
```

Inside each service:

```text
<service>/src/main/java/org/vros/<service>/
├── api/
│   ├── controller/
│   └── dto/
├── application/                  # services/orchestration and mappers
├── domain/
├── client/
├── config/
├── security/
└── messaging/
```

Use only the folders a service actually needs; do not create empty packages.

## Phase 0 - Cleanup and guardrails

1. Add a root `.gitignore` covering `target/`, `.idea/`, `.DS_Store`, `__pycache__/`,
   `*.class`, local env files and generated output.
2. Remove stale non-module folders (`config-server/`, `discovery-server/`,
   `vros-observability/`) after confirming nothing references them, plus `org/`,
   `__pycache__/`, `.DS_Store` and `jmh-result.text` (or move the JMH result under
   `docs/benchmarks/` if it is worth keeping).
3. Check `docker-compose.yml`, `docker/app.Dockerfile`, `scripts/*.sh` and `README.md`
   for references before deleting anything.

Verification: `git status` clean, `./mvnw verify` still passes.

## Phase 1 - Group documentation, deployment and API examples

1. Split `docs/` into:
   - `docs/architecture/microservices-resilience.md`
   - `docs/architecture/monolith-to-microservices.md` (from the existing plan/notes)
   - `docs/plans/microservices-resilience-plan.md`
   - `docs/modulith/` stays as generated output.
2. Move Docker assets under `deploy/` (or keep `docker/` and only move the dashboard out):
   - `deploy/app.Dockerfile`
   - `deploy/docker/init/`
   - `deploy/docker/keycloak/`
   - Decide whether `docker-compose.yml` stays at root (recommended for `docker compose up`
     discoverability); if moved, update README commands.
3. Update paths in `README.md`, `docker-compose.yml`, `docker/app.Dockerfile` and docs
   links.
4. Optionally group `http/` files by area (`http/identity/`, `http/operations/`) only if
   it stays obvious; current flat files are acceptable.

Verification: `docker compose config`, `./mvnw verify`, README links/paths resolve.

## Phase 2 - Split the demo UI

1. Move `docker/demo-ui/` to `apps/demo-ui/` (or keep it under `deploy/demo-ui/` if it is
   considered deploy-only).
2. Split `index.html` into:
   - `index.html` (markup only)
   - `css/styles.css`
   - `js/api.js` (gateway calls and polling)
   - `js/dashboard.js` (rendering and event wiring)
   - `js/demo-data.js` (seed/demo flows), if useful.
3. Update `Dockerfile`/nginx static root and compose build context.
4. Keep behavior identical; verify the dashboard at `http://localhost:8091` and run the
   "Seed demo data + optimize" flow.

## Phase 3 - Tidy Java packages inside services

Apply consistently to all services (`identity`, `customer`, `fleet`, `delivery`,
`scenario`, `optimization`, `notification`, `optimization-worker`,
`vros-distance-service`, `api-gateway`, plus shared libs where it helps):

1. Separate `api` into `api/controller` and `api/dto`; keep internal controllers with the
   public controllers or under `api/internal/`.
2. Move application services and mappers from `api` into `application/`.
3. Split `optimization-worker`'s `distance` package into `distance/client`,
   `distance/api`, `distance/config` and `distance/dto` (or `distance/domain`).
4. Move `vros-distance-service` root classes into `domain/` and `api/` so it matches the
   other services.
5. Place exceptions in a consistent location (`exception/` or beside the feature package).
6. Mirror package changes in `src/test/java`.

Keep `org.vros.<service>` as the base package so Spring component scanning and existing
`@SpringBootApplication` classes keep working. Prefer package moves with no logic changes.

Verification: `./mvnw verify` (includes ArchUnit/Modulith tests where present); review
that `docs/modulith` generation still matches package names.

## Phase 4 - Optional: group Maven modules by role

This is the largest churn and is best done only after phases 0-3.

1. Move deployable services to `services/<name>/` and shared libraries to `libs/<name>/`.
2. Update the parent `pom.xml` `<modules>`, each child `pom.xml` `<relativePath>` if the
   parent location changes, Dockerfile `COPY` paths, compose build contexts and scripts.
3. Update IDE module references and README service table paths.
4. If the churn outweighs the benefit, stop after Phase 3 and keep modules at root; the
   repository is still readable.

Verification: `./mvnw clean verify`, `docker compose build`, smoke calls from README.

## Sequencing and risk

| Phase | Risk | Main files touched |
|---|---|---|
| 0 | Low | `.gitignore`, root stale artifacts |
| 1 | Low | `docs/`, `docker/`, `deploy/`, `README.md`, compose |
| 2 | Medium | `demo-ui`, nginx/Dockerfile/compose |
| 3 | Medium | Java packages and tests across services |
| 4 | High | `pom.xml` files, Docker build contexts, scripts, IDE config |

Recommended first deliverable: Phases 0-1 as one change, then Phase 2, then Phase 3 per
service or in small batches, with Phase 4 decided afterwards.
