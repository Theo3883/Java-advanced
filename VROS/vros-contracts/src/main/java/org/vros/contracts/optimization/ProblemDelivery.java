package org.vros.contracts.optimization;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProblemDelivery(
        Long id,
        Long customerId,
        int quantity,
        double lat,
        double lng) {
}
