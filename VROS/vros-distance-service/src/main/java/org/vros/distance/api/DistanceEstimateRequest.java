package org.vros.distance.api;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record DistanceEstimateRequest(
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double fromLat,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double fromLng,
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double toLat,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double toLng) {
}
