package org.vros.worker.distance.dto;

import java.time.Instant;

/**
 * Result of a distance lookup.
 *
 * @param degraded true when the remote service could not be used and the local Haversine
 *                 fallback produced the value
 * @param detail   failure reason for a degraded result, or {@code null}
 * @param attempts number of HTTP attempts made in this call (including retries)
 */
public record DistanceEstimate(
        double distanceKm,
        String unit,
        String source,
        boolean degraded,
        String detail,
        int attempts,
        long elapsedMs,
        Instant at) {
}
