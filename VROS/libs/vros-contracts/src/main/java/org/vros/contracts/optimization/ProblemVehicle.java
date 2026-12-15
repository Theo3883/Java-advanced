package org.vros.contracts.optimization;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProblemVehicle(
        Long id,
        String name,
        int capacity,
        boolean available,
        double depotLat,
        double depotLng) {
}
