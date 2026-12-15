package org.vros.contracts.optimization;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OptimizationProblem(
        Long scenarioId,
        String scenarioName,
        List<ProblemVehicle> vehicles,
        List<ProblemDelivery> deliveries) {
}
