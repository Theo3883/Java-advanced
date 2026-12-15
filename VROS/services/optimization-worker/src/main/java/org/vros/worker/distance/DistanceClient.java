package org.vros.worker.distance;

public interface DistanceClient {

    DistanceEstimate estimate(double fromLat, double fromLng, double toLat, double toLng);

    DistanceClientStatus status();

    void setResilienceEnabled(boolean enabled);

    void reset();
}
