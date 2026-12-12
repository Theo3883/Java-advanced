# Observability, monitoring and cloud plan

This plan maps the assignment requirements to the current VROS codebase, lists the gaps,
and describes the implementation that accompanies this document. Items already present are
kept and improved instead of being re-implemented.

Status legend: **[done already]**, **[improved]**, **[new]**.

---

## 1. Compulsory (1p): Micrometer, Actuator, counters, timers, SLF4J

### 1.1 Actuator health and metrics endpoints

| Requirement | Status | Evidence |
|---|---|---|
| Expose health information | **[done already]** | Every module has `spring-boot-starter-actuator` and `management.endpoints.web.exposure.include=health,info,metrics,prometheus`. |
| Inspect `/actuator/health` | **[done already]** | Docker healthchecks already use it for every service. |
| Inspect `/actuator/metrics` | **[done already]** | Exposure includes `metrics`; details visible through `management.endpoint.health.show-details=always`. |
| Prometheus scrape endpoint | **[done already]** | `micrometer-registry-prometheus` is on every service. |

**Improvements**

* Add `management.endpoint.health.probes.enabled=true` and expose `loggers`/`refresh`
  where useful.
* Publish timer percentiles/histograms so Grafana can calculate p50/p95/p99.

Inspect:

```bash
curl -s http://localhost:8082/actuator/health | jq
curl -s http://localhost:8082/actuator/metrics | jq '.names'
curl -s http://localhost:8082/actuator/metrics/vros.optimization.algorithm.duration | jq
curl -s http://localhost:8082/actuator/prometheus | grep vros_optimization
```

### 1.2 Counter for algorithm invocations

The existing `WorkerMetrics` had `jobs.submitted` (Kafka requests accepted) and
`jobs.completed` (jobs that produced a result). Neither counts **algorithm invocations**:
a retried solve can run the algorithm several times for one job.

**Implementation** **[improved]** — `optimization-worker`:

```text
vros.optimization.algorithm.invocations{algorithm, outcome, size}
```

* `algorithm` = `GREEDY_NEAREST_NEIGHBOR`
* `outcome` = `success` / `failure`
* `size` = `small` (<= 25 deliveries), `medium` (26-100), `large` (> 100)

The counter is incremented once per `solver.solve(...)` invocation, inside the retry loop,
so retries and problem sizes are visible independently.

### 1.3 Timer for algorithm execution time

The existing `vros.optimization.solve.duration` timer covered the whole asynchronous task,
including the simulated delay, retry backoff and Kafka publishing. That is useful for the
user-facing latency, but it is not the algorithm time.

**Implementation** **[improved]**:

```text
vros.optimization.algorithm.duration{algorithm, outcome, size}
```

It is measured with `System.nanoTime()` immediately around `solver.solve(...)`, on every
attempt. The end-to-end timer is kept as `vros.optimization.solve.duration`.

Histograms and percentiles are enabled so Grafana can plot p50/p95/p99 and compare problem
sizes.

### 1.4 SLF4J logging with appropriate levels

SLF4J is already used through Lombok `@Slf4j` in the worker and every service.

**Improvements** **[improved]**:

* `INFO`: job accepted, job completed (duration, routes, unassigned), algorithm start/finish.
* `WARN`: retry attempts, fallbacks, gateway upstream failures.
* `ERROR`: terminal solver failure, Kafka publish failure, DLT routing, uncaught async errors.
* `DEBUG`: Kafka record metadata and per-attempt details.
* Exceptions are always passed as the last argument so the stack trace is preserved.

---

## 2. Homework (2p): Prometheus, Grafana, benchmark, alerts, structured logs

### 2.1 Install Prometheus and Grafana

**Implementation** **[new]** — added to `docker-compose.yml`:

| Tool | Port | Purpose |
|---|---:|---|
| Prometheus | 9090 | Scrapes `/actuator/prometheus` on every VROS service. |
| Alertmanager | 9093 | Routes Prometheus alerts. |
| Grafana | 3000 | Dashboards and alerting UI (admin/admin by default). |

Files:

```text
docker/prometheus/prometheus.yml
docker/prometheus/alerts.yml
docker/alertmanager/alertmanager.yml
docker/grafana/provisioning/datasources/prometheus.yml
docker/grafana/provisioning/dashboards/dashboards.yml
docker/grafana/dashboards/vros-observability.json
docker/grafana/provisioning/alerting/vros-alerts.yml
```

Start:

```bash
docker compose up -d prometheus alertmanager grafana
open http://localhost:9090     # Prometheus
open http://localhost:3000     # Grafana (admin/admin)
open http://localhost:9093     # Alertmanager
```

### 2.2 Grafana dashboard

**Implementation** **[new]** — provisioned dashboard `VROS / Optimization & JVM`:

1. Optimization requests per second (`vros_optimization_jobs_submitted_total`,
   `vros_optimization_jobs_completed_total`).
2. Algorithm invocations by outcome and problem size.
3. Algorithm execution time p50/p95/p99, split by problem size
   (`vros_optimization_algorithm_duration_seconds`).
4. End-to-end solve duration.
5. In-flight solver tasks (`vros_optimization_inflight`).
6. JVM heap used / max (`jvm_memory_used_bytes`, `jvm_memory_max_bytes`).
7. JVM GC pause time (`jvm_gc_pause_seconds`).
8. Failures by reason (`vros_optimization_jobs_failed_total`).
9. Kafka consumer lag.
10. Circuit-breaker state and distance-client outcomes.

The datasource is provisioned automatically; no manual click-through is required.

### 2.3 Analyse and compare problem sizes

**Implementation** **[improved]**:

* The algorithm timer carries a `size` tag, so the dashboard can compare small/medium/large
  scenarios directly.
* `scripts/benchmark-problem-sizes.sh` runs the existing benchmark for several scenario ids
  and appends one summary per size.
* `scripts/benchmark-optimization.sh` remains the single-size throughput/latency tool.

Run:

```bash
SCENARIO_IDS="1 2 3" JOBS=20 OUT=docs/benchmark-results.md \
  ./scripts/benchmark-problem-sizes.sh
```

Expected observation: O(V x N^2) growth; p95 and algorithm duration increase with the
number of deliveries, while JVM heap stays bounded if the scenarios are released between
runs.

### 2.4 Grafana alerts

**Implementation** **[new]**:

Prometheus rules (always active) and Grafana unified-alerting rules (provisioned):

* `VrosHighJvmHeap`: heap usage > 85% for 5 minutes.
* `VrosSlowOptimization`: p95 algorithm duration > 5 seconds for 5 minutes.
* `VrosOptimizationFailures`: failure counter increases.
* `VrosWorkerNoProgress`: in-flight tasks > 0 but no completions for 10 minutes.

Alertmanager receives the Prometheus alerts. The receiver is a placeholder webhook; point
it at Slack, Teams, e-mail or PagerDuty in `docker/alertmanager/alertmanager.yml`.

### 2.5 Structured logging and correlation identifiers

**Implementation** **[new]**:

* New `vros-observability` module with a servlet `CorrelationIdFilter`:
  * reads `X-Correlation-Id` (falling back to `X-Request-Id`), generates a UUID if absent;
  * puts it in SLF4J MDC as `correlationId`;
  * returns it in the response header.
* The API gateway propagates `X-Request-Id` **and** `X-Correlation-Id`.
* `optimization-service` writes the `X-Correlation-Id` header on the Kafka request
  (value = job id).
* `optimization-worker` puts `jobId` and `correlationId` in MDC for the listener and the
  asynchronous solver thread (`TaskDecorator` copies MDC).
* A `structured` Spring profile enables Boot's native ECS JSON logging:
  `logging.structured.format.console=ecs`. Every service has
  `application-structured.properties`.

Run the stack with structured logs:

```bash
SPRING_PROFILES_ACTIVE=dev,structured docker compose up -d
docker compose logs -f optimization-worker | jq
```

Every line contains `correlationId`, `jobId` (worker), service name and logger.

---

## 3. Advanced (2p): discovery, gateway load balancing, config, Vault

Advanced features are isolated behind optional profiles so the default stack keeps working
without the extra infrastructure. Use `docker-compose.advanced.yml`.

### 3.1 Service discovery

**Implementation** **[new]**:

* New `discovery-server` module (Netflix Eureka server, port 8761).
* Every service can register as a Eureka client
  (`eureka.client.enabled=${EUREKA_ENABLED:false}`).
* In the `cloud` profile the worker resolves `http://vros-distance-service` through Eureka
  + Spring Cloud LoadBalancer, and `optimization-service`, `delivery-service`,
  `scenario-service` and `identity-service` resolve their dependencies the same way.
  No host or port is hardcoded in those URLs.
* The `scg` gateway routes also use `lb://<service-id>` instead of fixed URLs.
* Instance ids include host/port/random suffix so scaled instances are distinct.

Run:

```bash
docker compose -f docker-compose.yml -f docker-compose.advanced.yml up -d discovery-server
open http://localhost:8761
```

### 3.2 Multiple instances + Spring Cloud Gateway load balancing

**Implementation** **[new]**:

* `api-gateway` gains the **Spring Cloud Gateway Server WebMVC** starter.
* The existing custom `GatewayController` is kept for the default profile and disabled in
  the `scg` profile (`@Profile("!scg")`).
* In the `scg` profile, routes use `lb://<service-id>` and are configured in
  `api-gateway/src/main/resources/application-scg.properties`.
* Requests still preserve the original path and forward correlation headers.
* `docker-compose.advanced.yml` scales `vros-distance-service` to two replicas and sets
  `SPRING_PROFILES_ACTIVE=dev,scg` for the gateway.

Verify distribution:

```bash
for i in $(seq 1 10); do
  curl -s -D - -o /dev/null http://localhost:8080/api/v1/distance/fault \
    | grep -i '^x-instance-id:'
done
# or inspect the gateway log / Eureka dashboard; requests alternate between replicas
```

The distance service exposes its instance identity in `X-Instance-Id` (see
`InstanceIdFilter`), which makes the round-robin visible.

### 3.3 Spring Cloud Config

**Implementation** **[new]**:

* New `config-server` module (port 8888) with the `native` profile.
* `config-repo/` contains:
  * `application.properties`, `application-dev.properties`, `application-prod.properties`;
  * `optimization-worker.properties`, `api-gateway.properties`,
    `optimization-service.properties` and environment overrides.
* Services import config with
  `spring.config.import=optional:configserver:http://config-server:8888`
  (only in the advanced profile, so local runs do not depend on it).
* Actuator `refresh` is exposed; `WorkerProperties` is annotated `@RefreshScope` so
  `POST /actuator/refresh` applies changed worker settings without a restart.

Demonstrate without restart:

```bash
# change vros.worker.simulated-delay-ms in config-repo/optimization-worker-dev.properties
curl -X POST http://localhost:8082/actuator/refresh
# the next job uses the new value
```

### 3.4 HashiCorp Vault + Spring Cloud Vault

**Implementation** **[new]**:

* Vault dev server in `docker-compose.advanced.yml` (port 8200).
* `docker/vault/init.sh` seeds a KV v2 mount at `secret/`:
  * `secret/vros` (`vros.db.username`, `vros.db.password`,
    `vros.api.internal-token`, `vros.api.key`);
  * `secret/vros/dev` and `secret/vros/cloud` with the same keys for profile-specific
    overrides.
* Services that need secrets add `spring-cloud-starter-vault-config` and import
  `optional:vault://` in the advanced profile.
* Credentials are referenced as `${...}` properties, so the same image works with Vault or
  with environment variables.
* Vault is optional at startup (`optional:` prefix), so a missing Vault does not break the
  service.

Run:

```bash
docker compose -f docker-compose.yml -f docker-compose.advanced.yml up -d vault vault-init
curl -s -H "X-Vault-Token: root" http://localhost:8200/v1/secret/data/vros | jq
curl -s -H "X-Vault-Token: root" http://localhost:8200/v1/secret/data/vros/dev | jq
```

---

## 4. File map

| Area | Files |
|---|---|
| Compulsory metrics | `optimization-worker/.../metrics/WorkerMetrics.java`, `.../service/OptimizationTaskService.java` |
| Logging / MDC | `vros-observability/**`, `optimization-worker/.../config/AsyncConfig.java`, `.../listener/OptimizationRequestListener.java`, `.../service/OptimizationOrchestrator.java`, `api-gateway/.../GatewayController.java`, `optimization-service/.../OptimizationService.java` |
| Homework infra | `docker-compose.yml`, `docker/prometheus/**`, `docker/grafana/**`, `docker/alertmanager/**` |
| Homework scripts | `scripts/benchmark-problem-sizes.sh` |
| Advanced | `discovery-server/**`, `config-server/**`, `config-repo/**`, `docker/vault/**`, `docker-compose.advanced.yml`, `api-gateway/src/main/resources/application-scg.properties` |

## 5. Verification checklist

```bash
# 1. Build
./mvnw clean verify

# 2. Default stack
docker compose build
docker compose up -d
curl -fsS http://localhost:8082/actuator/health | jq
curl -fsS http://localhost:8082/actuator/metrics/vros.optimization.algorithm.duration | jq
curl -fsS http://localhost:9090/-/ready
curl -fsS http://localhost:3000/api/health

# 3. Produce traffic
curl -X POST http://localhost:8080/api/v1/optimization/jobs \
  -H 'Content-Type: application/json' -d '{"scenarioId":1}'

# 4. Structured logs and correlation
docker compose logs optimization-worker | grep -o '"correlationId":"[^"]*"' | head

# 5. Advanced stack
docker compose -f docker-compose.yml -f docker-compose.advanced.yml up -d
open http://localhost:8761
open http://localhost:8888/optimization-worker/dev
curl -s -H "X-Vault-Token: root" http://localhost:8200/v1/secret/data/vros | jq
for i in $(seq 1 10); do curl -s -D - -o /dev/null http://localhost:8080/api/v1/distance/fault | grep -i '^x-instance-id:'; done
```
