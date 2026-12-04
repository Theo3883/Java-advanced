package org.vros.optimization.api;

import org.vros.contracts.optimization.RoutePlan;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OptimizationSolutionResponse(
        UUID jobId,
        Long scenarioId,
        String algorithm,
        double totalDistanceKm,
        long computationMillis,
        boolean feasible,
        List<Long> unassignedDeliveryIds,
        List<RoutePlan> routes,
        Instant completedAt) {
}
