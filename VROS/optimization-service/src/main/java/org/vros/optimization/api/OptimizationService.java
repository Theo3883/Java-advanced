package org.vros.optimization.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vros.contracts.optimization.*;
import org.vros.observability.CorrelationIdFilter;
import org.vros.optimization.domain.*;
import org.vros.platform.client.ServiceClient;
import org.vros.platform.exception.OptimizationJobNotReadyException;
import org.vros.platform.exception.OptimizationSubmissionException;
import org.vros.platform.exception.ResourceNotFoundException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OptimizationService {

    public static final String CORRELATION_HEADER = "X-Correlation-Id";

    private final OptimizationJobRepository jobRepository;
    private final OptimizationSolutionRepository solutionRepository;
    private final ServiceClient scenarioClient;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${vros.kafka.topics.requests}")
    private String requestsTopic;

    @Transactional
    public OptimizationJobEntity submit(Long scenarioId) {
        OptimizationProblem problem = scenarioClient.get(
                "/internal/scenarios/" + scenarioId + "/problem", OptimizationProblem.class, null);
        validate(problem);

        Instant now = Instant.now();
        OptimizationJobEntity job = OptimizationJobEntity.builder()
                .id(UUID.randomUUID())
                .scenarioId(scenarioId)
                .status(OptimizationJobStatus.PENDING)
                .progress(0)
                .phase("SUBMITTED")
                .attempts(0)
                .createdAt(now)
                .updatedAt(now)
                .build();
        job = jobRepository.save(job);

        try {
            ProducerRecord<String, Object> record = new ProducerRecord<>(
                    requestsTopic, job.getId().toString(), toRequest(problem, job.getId(), now));
            // Keep the caller's correlation id across the Kafka hop. The job id is the fallback
            // when the request did not pass through the HTTP filter (for example a CLI call).
            String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
            if (correlationId == null || correlationId.isBlank()) {
                correlationId = job.getId().toString();
            }
            record.headers().add(new RecordHeader(
                    CORRELATION_HEADER, correlationId.getBytes(StandardCharsets.UTF_8)));
            kafkaTemplate.send(record).get(5, TimeUnit.SECONDS);
            job.setStatus(OptimizationJobStatus.QUEUED);
            job.setPhase("QUEUED");
            job.setUpdatedAt(Instant.now());
            log.info("Submitted optimization job {} for scenario {} ({} deliveries, {} vehicles)",
                    job.getId(), scenarioId, problem.deliveries().size(), problem.vehicles().size());
            return jobRepository.save(job);
        } catch (Exception ex) {
            job.setStatus(OptimizationJobStatus.SUBMISSION_FAILED);
            job.setPhase("SUBMISSION_FAILED");
            job.setErrorMessage(rootMessage(ex));
            job.setUpdatedAt(Instant.now());
            jobRepository.save(job);
            throw new OptimizationSubmissionException(
                    "Could not publish optimization request for scenario " + scenarioId, ex);
        }
    }

    public OptimizationJobEntity getJob(UUID jobId) {
        return jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Optimization job " + jobId));
    }

    public OptimizationSolutionResponse getSolution(UUID jobId) {
        OptimizationJobEntity job = getJob(jobId);
        if (job.getStatus() != OptimizationJobStatus.COMPLETED) {
            throw new OptimizationJobNotReadyException(jobId, job.getStatus().name());
        }
        OptimizationSolutionEntity solution = solutionRepository.findById(jobId)
                .orElseThrow(() -> new OptimizationJobNotReadyException(jobId, job.getStatus().name()));
        return new OptimizationSolutionResponse(
                solution.getJobId(),
                job.getScenarioId(),
                solution.getAlgorithm(),
                solution.getTotalDistanceKm(),
                solution.getComputationMillis(),
                solution.isFeasible(),
                readLongs(solution.getUnassignedDeliveryIds()),
                readRoutes(solution.getRoutesJson()),
                solution.getCreatedAt());
    }

    public List<OptimizationJobEntity> list(Long scenarioId, OptimizationJobStatus status) {
        List<OptimizationJobEntity> jobs;
        if (scenarioId != null) {
            jobs = jobRepository.findByScenarioId(scenarioId);
        } else if (status != null) {
            jobs = jobRepository.findByStatus(status);
        } else {
            jobs = jobRepository.findAll();
        }
        if (scenarioId != null && status != null) {
            jobs = jobs.stream().filter(job -> job.getStatus() == status).toList();
        }
        return jobs.stream()
                .sorted(Comparator.comparing(OptimizationJobEntity::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    @Transactional
    public void handleAck(OptimizationAckEvent event) {
        jobRepository.findById(event.jobId()).ifPresent(job -> {
            if (job.getStatus().isTerminal()) {
                return;
            }
            switch (event.status()) {
                case ACCEPTED -> {
                    if (job.getStatus() != OptimizationJobStatus.RUNNING) {
                        job.setStatus(OptimizationJobStatus.ACCEPTED);
                        job.setPhase("ACCEPTED");
                    }
                }
                case REJECTED -> {
                    job.setStatus(OptimizationJobStatus.RETRYING);
                    job.setPhase("RETRYING");
                    job.setErrorMessage(event.message());
                }
                case RUNNING -> {
                    job.setStatus(OptimizationJobStatus.RUNNING);
                    job.setPhase("RUNNING");
                }
                case FAILED -> {
                    job.setStatus(OptimizationJobStatus.FAILED);
                    job.setPhase("FAILED");
                    job.setErrorMessage(event.message());
                    job.setCompletedAt(Instant.now());
                }
                case COMPLETED -> {
                    // The result event is the source of truth for completion.
                }
            }
            job.setUpdatedAt(Instant.now());
            jobRepository.save(job);
        });
    }

    @Transactional
    public void handleProgress(OptimizationProgressEvent event) {
        jobRepository.findById(event.jobId()).ifPresent(job -> {
            if (job.getStatus().isTerminal()) {
                return;
            }
            if (event.progress() < 100) {
                job.setProgress(event.progress());
                job.setPhase(event.phase());
                job.setUpdatedAt(Instant.now());
                jobRepository.save(job);
            }
        });
    }

    @Transactional
    public void handleResult(OptimizationResultEvent event) {
        if (solutionRepository.findById(event.jobId()).isPresent()) {
            return;
        }
        OptimizationJobEntity job = jobRepository.findById(event.jobId()).orElse(null);
        if (job == null) {
            return;
        }
        Instant completedAt = event.completedAt() == null ? Instant.now() : event.completedAt();
        solutionRepository.save(OptimizationSolutionEntity.builder()
                .jobId(event.jobId())
                .totalDistanceKm(event.totalDistanceKm())
                .computationMillis(event.computationMillis())
                .algorithm(event.algorithm())
                .feasible(event.feasible())
                .unassignedDeliveryIds(writeJson(event.unassignedDeliveryIds()))
                .routesJson(writeJson(event.routes()))
                .createdAt(completedAt)
                .build());
        job.setStatus(OptimizationJobStatus.COMPLETED);
        job.setProgress(100);
        job.setPhase("COMPLETED");
        job.setCompletedAt(completedAt);
        job.setUpdatedAt(Instant.now());
        jobRepository.save(job);
    }

    @Transactional
    public void markDeadLettered(UUID jobId, String reason) {
        jobRepository.findById(jobId).ifPresent(job -> {
            if (job.getStatus() == OptimizationJobStatus.COMPLETED) {
                return;
            }
            job.setStatus(OptimizationJobStatus.FAILED);
            job.setPhase("FAILED");
            job.setErrorMessage(reason);
            job.setCompletedAt(Instant.now());
            job.setUpdatedAt(Instant.now());
            jobRepository.save(job);
        });
    }

    private void validate(OptimizationProblem problem) {
        if (problem == null || problem.scenarioId() == null) {
            throw new IllegalArgumentException("Scenario id is required");
        }
        boolean hasUsableVehicle = problem.vehicles() != null && problem.vehicles().stream()
                .anyMatch(vehicle -> vehicle.available() && vehicle.capacity() > 0);
        if (!hasUsableVehicle) {
            throw new IllegalArgumentException(
                    "Scenario " + problem.scenarioId() + " has no available vehicle with capacity");
        }
        if (problem.deliveries() == null || problem.deliveries().isEmpty()) {
            throw new IllegalArgumentException("Scenario " + problem.scenarioId() + " has no deliveries");
        }
        for (ProblemDelivery delivery : problem.deliveries()) {
            if (delivery.quantity() <= 0) {
                throw new IllegalArgumentException("Delivery " + delivery.id() + " has a non-positive quantity");
            }
        }
    }

    private OptimizationRequestEvent toRequest(OptimizationProblem problem, UUID jobId, Instant now) {
        List<VehicleSpec> vehicles = problem.vehicles().stream()
                .filter(vehicle -> vehicle.available() && vehicle.capacity() > 0)
                .map(vehicle -> new VehicleSpec(
                        vehicle.id(), vehicle.name(), vehicle.capacity(), vehicle.depotLat(), vehicle.depotLng()))
                .toList();
        List<DeliverySpec> deliveries = problem.deliveries().stream()
                .map(delivery -> new DeliverySpec(
                        delivery.id(), delivery.customerId(), delivery.quantity(), delivery.lat(), delivery.lng()))
                .toList();
        return new OptimizationRequestEvent(
                OptimizationRequestEvent.CURRENT_SCHEMA_VERSION,
                jobId,
                problem.scenarioId(),
                problem.scenarioName(),
                vehicles,
                deliveries,
                now);
    }

    private String writeJson(Object value) {
        try {
            return value == null ? "[]" : objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not serialize optimization payload", ex);
        }
    }

    private List<RoutePlan> readRoutes(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<List<RoutePlan>>() {
            });
        } catch (Exception ex) {
            throw new IllegalStateException("Could not deserialize optimization routes", ex);
        }
    }

    private List<Long> readLongs(String json) {
        try {
            return json == null ? List.of() : objectMapper.readValue(json, new TypeReference<List<Long>>() {
            });
        } catch (Exception ex) {
            throw new IllegalStateException("Could not deserialize delivery ids", ex);
        }
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current.getMessage() == null ? current.getClass().getSimpleName() : current.getMessage();
    }
}
