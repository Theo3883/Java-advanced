package org.vros.worker.distance.client;

import org.vros.worker.distance.dto.DistanceClientStatus;
import org.vros.worker.distance.dto.DistanceEstimate;

public interface DistanceClient {

    DistanceEstimate estimate(double fromLat, double fromLng, double toLat, double toLng);

    DistanceClientStatus status();

    void setResilienceEnabled(boolean enabled);

    void reset();
}
