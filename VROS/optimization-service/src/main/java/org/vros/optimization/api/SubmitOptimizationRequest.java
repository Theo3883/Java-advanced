package org.vros.optimization.api;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SubmitOptimizationRequest {
    @NotNull
    private Long scenarioId;
}
