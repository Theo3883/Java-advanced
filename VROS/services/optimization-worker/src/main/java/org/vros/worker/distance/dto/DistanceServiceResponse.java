package org.vros.worker.distance.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Wire shape of {@code vros-distance-service}. Kept local to the worker so the two services can
 * evolve independently; only the fields the worker needs are declared.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DistanceServiceResponse(
        double distanceKm,
        String unit,
        String source,
        long elapsedMicros) {
}
