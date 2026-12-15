package org.vros.worker.distance;

public record BurstResult(int index, DistanceEstimate estimate, String error) {
}
