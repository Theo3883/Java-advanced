package org.vros.distance.api;

import java.time.Instant;

public record DistanceEstimateResponse(
        double fromLat,
        double fromLng,
        double toLat,
        double toLng,
        double distanceKm,
        String unit,
        String source,
        long elapsedMicros,
        Instant calculatedAt) {
}
