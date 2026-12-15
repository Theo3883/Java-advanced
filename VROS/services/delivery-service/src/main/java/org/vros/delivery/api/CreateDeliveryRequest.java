package org.vros.delivery.api;

import jakarta.validation.constraints.*;

public record CreateDeliveryRequest(
        @NotNull @Positive Long customerId,
        @Min(1) @Max(100_000) int quantity,
        @DecimalMin("-90") @DecimalMax("90") double latitude,
        @DecimalMin("-180") @DecimalMax("180") double longitude,
        @Size(max = 500) String notes) {
}
