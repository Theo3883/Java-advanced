package org.vros.optimization.internal.port;

import org.vros.optimization.api.OptimizationProblem;

import java.util.Optional;

public interface OptimizationProblemRepository {

    Optional<OptimizationProblem> findByScenarioId(Long scenarioId);
}
