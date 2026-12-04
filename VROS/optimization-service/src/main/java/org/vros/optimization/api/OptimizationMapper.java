package org.vros.optimization.api;

import org.vros.optimization.domain.OptimizationJobEntity;

public final class OptimizationMapper {

    private OptimizationMapper() {
    }

    public static OptimizationJobResponse toResponse(OptimizationJobEntity job) {
        return OptimizationJobResponse.builder()
                .jobId(job.getId())
                .scenarioId(job.getScenarioId())
                .status(job.getStatus())
                .progress(job.getProgress())
                .phase(job.getPhase())
                .error(job.getErrorMessage())
                .attempts(job.getAttempts())
                .submittedAt(job.getCreatedAt())
                .updatedAt(job.getUpdatedAt())
                .completedAt(job.getCompletedAt())
                .build();
    }
}
