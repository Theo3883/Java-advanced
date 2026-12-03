package org.vros.optimization.internal.port;

import org.vros.optimization.api.OptimizationSolution;

import java.util.Optional;
import java.util.UUID;

public interface OptimizationSolutionRepository {

    Optional<OptimizationSolution> findByJobId(UUID jobId);
}
