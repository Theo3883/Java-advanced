package org.vros.distance.domain;

import org.springframework.stereotype.Component;

/**
 * Great-circle distance on the WGS-84 sphere.
 *
 * <p>The service deliberately uses a cheap deterministic formula instead of a road-network
 * provider: the assignment is about remote calls and resilience, not routing accuracy.</p>
 */
@Component
public class HaversineCalculator {

    /** Mean earth radius in kilometres. */
    private static final double EARTH_RADIUS_KM = 6371.0088;

    public double distanceKm(double fromLat, double fromLng, double toLat, double toLng) {
        double dLat = Math.toRadians(toLat - fromLat);
        double dLng = Math.toRadians(toLng - fromLng);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(fromLat)) * Math.cos(Math.toRadians(toLat))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return round(EARTH_RADIUS_KM * c);
    }

    private double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}
