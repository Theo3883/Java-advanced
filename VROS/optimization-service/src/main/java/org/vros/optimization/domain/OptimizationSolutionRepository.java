package org.vros.optimization.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OptimizationSolutionRepository extends JpaRepository<OptimizationSolutionEntity, UUID> {
}
