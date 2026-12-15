package org.vros.worker.distance.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configurable remote-call policy for the distance service.
 *
 * <p>Every value can be overridden with an environment variable through Spring's relaxed
 * binding, for example {@code VROS_DISTANCE_RESILIENCE_RETRY_MAX_ATTEMPTS=5}.</p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "vros.distance")
public class DistanceServiceProperties {

    private String baseUrl = "http://localhost:8083";
    private Duration connectTimeout = Duration.ofMillis(500);
    private Duration readTimeout = Duration.ofSeconds(2);
    /** Whether the VRP solver uses the remote service (with local fallback) for legs. */
    private boolean solverEnabled = true;

    private final Resilience resilience = new Resilience();

    @Getter
    @Setter
    public static class Resilience {
        private boolean enabled = true;
        private final Retry retry = new Retry();
        private final Timeout timeout = new Timeout();
        private final CircuitBreaker circuitBreaker = new CircuitBreaker();
        private final Bulkhead bulkhead = new Bulkhead();
        private final RateLimiter rateLimiter = new RateLimiter();
    }

    @Getter
    @Setter
    public static class Retry {
        private int maxAttempts = 3;
        private Duration waitDuration = Duration.ofMillis(200);
    }

    @Getter
    @Setter
    public static class Timeout {
        private Duration duration = Duration.ofMillis(800);
    }

    @Getter
    @Setter
    public static class CircuitBreaker {
        private float failureRateThreshold = 50f;
        private int minimumNumberOfCalls = 5;
        private int slidingWindowSize = 10;
        private Duration waitDurationInOpenState = Duration.ofSeconds(5);
        private int permittedNumberOfCallsInHalfOpenState = 1;
    }

    @Getter
    @Setter
    public static class Bulkhead {
        private int maxConcurrentCalls = 3;
        private Duration maxWaitDuration = Duration.ZERO;
    }

    @Getter
    @Setter
    public static class RateLimiter {
        private int limitForPeriod = 5;
        private Duration limitRefreshPeriod = Duration.ofSeconds(1);
        private Duration timeoutDuration = Duration.ZERO;
    }
}
