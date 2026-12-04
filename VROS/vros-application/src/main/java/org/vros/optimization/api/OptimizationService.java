package org.vros.optimization.api;

import org.vros.contracts.optimization.OptimizationAckEvent;
import org.vros.contracts.optimization.OptimizationProgressEvent;
import org.vros.contracts.optimization.OptimizationResultEvent;
import org.vros.optimization.api.OptimizationJob;
import org.vros.optimization.api.OptimizationJobStatus;
import org.vros.optimization.api.OptimizationSolution;

import java.util.List;
import java.util.UUID;

public interface OptimizationService {

    OptimizationJob submit(Long scenarioId);

    OptimizationJob getJob(UUID jobId);

    OptimizationSolution getSolution(UUID jobId);

    List<OptimizationJob> list(Long scenarioId, OptimizationJobStatus status);

    void handleAck(OptimizationAckEvent event);

    void handleProgress(OptimizationProgressEvent event);

    void handleResult(OptimizationResultEvent event);

    void markDeadLettered(UUID jobId, String reason);
}
