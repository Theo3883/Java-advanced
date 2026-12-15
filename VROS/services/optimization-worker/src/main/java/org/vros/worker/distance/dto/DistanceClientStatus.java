package org.vros.worker.distance.dto;

import org.vros.worker.distance.config.DistanceClientConfig;

import java.util.List;

public record DistanceClientStatus(
        boolean resilienceEnabled,
        String circuitBreakerState,
        float circuitBreakerFailureRate,
        int circuitBreakerBufferedCalls,
        int circuitBreakerFailedCalls,
        int circuitBreakerSuccessfulCalls,
        int circuitBreakerNotPermittedCalls,
        int retryAttempts,
        int bulkheadAvailableConcurrentCalls,
        int rateLimiterAvailablePermissions,
        List<CircuitTransition> transitions,
        DistanceClientConfig config) {
}
