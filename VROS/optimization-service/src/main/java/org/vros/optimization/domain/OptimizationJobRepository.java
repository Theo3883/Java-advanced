package org.vros.optimization.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OptimizationJobRepository extends JpaRepository<OptimizationJobEntity, UUID> {
    List<OptimizationJobEntity> findByScenarioId(Long scenarioId);
    List<OptimizationJobEntity> findByStatus(OptimizationJobStatus status);
}
