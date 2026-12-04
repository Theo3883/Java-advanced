package org.vros.optimization.api;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.vros.optimization.domain.OptimizationJobStatus;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OptimizationJobResponse {
    private UUID jobId;
    private Long scenarioId;
    private OptimizationJobStatus status;
    private int progress;
    private String phase;
    private String error;
    private int attempts;
    private Instant submittedAt;
    private Instant updatedAt;
    private Instant completedAt;
}
