package org.vros.worker.distance.dto;

public record BurstResult(int index, DistanceEstimate estimate, String error) {
}
