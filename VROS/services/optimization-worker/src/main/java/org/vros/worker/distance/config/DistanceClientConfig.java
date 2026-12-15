package org.vros.worker.distance.config;

import java.time.Duration;

/**
 * Snapshot of the active configuration, exposed through the status endpoint so the dashboard can
 * show the exact numbers behind the observed behaviour.
 */
public record DistanceClientConfig(
        String baseUrl,
        Duration connectTimeout,
        Duration readTimeout,
        int retryMaxAttempts,
        Duration retryWaitDuration,
        Duration timeoutDuration,
        float circuitBreakerFailureRateThreshold,
        int circuitBreakerMinimumNumberOfCalls,
        int circuitBreakerSlidingWindowSize,
        Duration circuitBreakerWaitDurationInOpenState,
        int circuitBreakerPermittedCallsInHalfOpenState,
        int bulkheadMaxConcurrentCalls,
        Duration bulkheadMaxWaitDuration,
        int rateLimiterLimitForPeriod,
        Duration rateLimiterLimitRefreshPeriod,
        Duration rateLimiterTimeoutDuration) {
}
