package org.vros.worker.distance;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.functions.CheckedSupplier;
import io.github.resilience4j.micrometer.tagged.TaggedBulkheadMetrics;
import io.github.resilience4j.micrometer.tagged.TaggedCircuitBreakerMetrics;
import io.github.resilience4j.micrometer.tagged.TaggedRateLimiterMetrics;
import io.github.resilience4j.micrometer.tagged.TaggedRetryMetrics;
import io.github.resilience4j.micrometer.tagged.TaggedTimeLimiterMetrics;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.vros.worker.solver.HaversineDistance;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Remote distance client with the full resilience stack.
 *
 * <pre>
 * RateLimiter -> Bulkhead -> CircuitBreaker -> Retry -> TimeLimiter -> HTTP
 * </pre>
 *
 * <p>Fallback sits outside every decorator: if any layer rejects or exhausts the call, the worker
 * returns a local Haversine estimate and marks it {@code degraded}. The solver therefore keeps
 * working when the distance service is slow or down.</p>
 */
@Slf4j
@Component
public class ResilientDistanceClient implements DistanceClient {

    public static final String NAME = "vrosDistanceService";

    /**
     * Bean name of the builder used for distance calls. The default profile resolves it to a
     * plain builder; the cloud profile resolves it to the {@code @LoadBalanced} builder.
     */
    public static final String REST_CLIENT_BUILDER_BEAN = "vrosDistanceRestClientBuilder";

    private final DistanceServiceProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final CircuitBreaker circuitBreaker;
    private final Retry retry;
    private final Bulkhead bulkhead;
    private final RateLimiter rateLimiter;
    private final TimeLimiter timeLimiter;
    private final ExecutorService executor;

    private final AtomicBoolean resilienceEnabled;
    private final Deque<CircuitTransition> transitions = new ArrayDeque<>();
    private final AtomicLong retryAttempts = new AtomicLong();

    private final Counter successes;
    private final Counter fallbacks;
    private final Counter directFailures;
    private final Counter attempts;
    private final Timer remoteLatency;

    public ResilientDistanceClient(DistanceServiceProperties properties,
                                   MeterRegistry meterRegistry,
                                   @Qualifier(REST_CLIENT_BUILDER_BEAN) RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.resilienceEnabled = new AtomicBoolean(properties.getResilience().isEnabled());

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.getConnectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.getReadTimeout());
        this.restClient = restClientBuilder.clone()
                .baseUrl(properties.getBaseUrl())
                .requestFactory(requestFactory)
                .build();

        DistanceServiceProperties.Resilience resilience = properties.getResilience();

        CircuitBreakerConfig circuitBreakerConfig = CircuitBreakerConfig.custom()
                .failureRateThreshold(resilience.getCircuitBreaker().getFailureRateThreshold())
                .minimumNumberOfCalls(resilience.getCircuitBreaker().getMinimumNumberOfCalls())
                .slidingWindowSize(resilience.getCircuitBreaker().getSlidingWindowSize())
                .waitDurationInOpenState(resilience.getCircuitBreaker().getWaitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(
                        resilience.getCircuitBreaker().getPermittedNumberOfCallsInHalfOpenState())
                .recordException(this::isTransient)
                .build();
        CircuitBreakerRegistry circuitBreakerRegistry = CircuitBreakerRegistry.of(circuitBreakerConfig);
        this.circuitBreaker = circuitBreakerRegistry.circuitBreaker(NAME);

        RetryConfig retryConfig = RetryConfig.custom()
                .maxAttempts(Math.max(1, resilience.getRetry().getMaxAttempts()))
                .waitDuration(resilience.getRetry().getWaitDuration())
                .retryOnException(this::isTransient)
                .build();
        RetryRegistry retryRegistry = RetryRegistry.of(retryConfig);
        this.retry = retryRegistry.retry(NAME);

        BulkheadConfig bulkheadConfig = BulkheadConfig.custom()
                .maxConcurrentCalls(Math.max(1, resilience.getBulkhead().getMaxConcurrentCalls()))
                .maxWaitDuration(resilience.getBulkhead().getMaxWaitDuration())
                .build();
        BulkheadRegistry bulkheadRegistry = BulkheadRegistry.of(bulkheadConfig);
        this.bulkhead = bulkheadRegistry.bulkhead(NAME);

        RateLimiterConfig rateLimiterConfig = RateLimiterConfig.custom()
                .limitForPeriod(Math.max(1, resilience.getRateLimiter().getLimitForPeriod()))
                .limitRefreshPeriod(resilience.getRateLimiter().getLimitRefreshPeriod())
                .timeoutDuration(resilience.getRateLimiter().getTimeoutDuration())
                .build();
        RateLimiterRegistry rateLimiterRegistry = RateLimiterRegistry.of(rateLimiterConfig);
        this.rateLimiter = rateLimiterRegistry.rateLimiter(NAME);

        TimeLimiterConfig timeLimiterConfig = TimeLimiterConfig.custom()
                .timeoutDuration(resilience.getTimeout().getDuration())
                .cancelRunningFuture(true)
                .build();
        TimeLimiterRegistry timeLimiterRegistry = TimeLimiterRegistry.of(timeLimiterConfig);
        this.timeLimiter = timeLimiterRegistry.timeLimiter(NAME);

        this.executor = Executors.newFixedThreadPool(8, runnable -> {
            Thread thread = new Thread(runnable, "distance-client");
            thread.setDaemon(true);
            return thread;
        });

        TaggedCircuitBreakerMetrics.ofCircuitBreakerRegistry(circuitBreakerRegistry).bindTo(meterRegistry);
        TaggedRetryMetrics.ofRetryRegistry(retryRegistry).bindTo(meterRegistry);
        TaggedBulkheadMetrics.ofBulkheadRegistry(bulkheadRegistry).bindTo(meterRegistry);
        TaggedRateLimiterMetrics.ofRateLimiterRegistry(rateLimiterRegistry).bindTo(meterRegistry);
        TaggedTimeLimiterMetrics.ofTimeLimiterRegistry(timeLimiterRegistry).bindTo(meterRegistry);

        this.successes = Counter.builder("vros.distance.client.calls")
                .description("Distance client outcomes")
                .tag("outcome", "success")
                .register(meterRegistry);
        this.fallbacks = Counter.builder("vros.distance.client.calls")
                .description("Distance client outcomes")
                .tag("outcome", "fallback")
                .register(meterRegistry);
        this.directFailures = Counter.builder("vros.distance.client.calls")
                .description("Distance client outcomes")
                .tag("outcome", "failure")
                .register(meterRegistry);
        this.attempts = Counter.builder("vros.distance.client.attempts")
                .description("HTTP attempts made by the distance client")
                .register(meterRegistry);
        this.remoteLatency = Timer.builder("vros.distance.client.latency")
                .description("Remote distance call latency")
                .publishPercentiles(0.5, 0.95, 0.99)
                .publishPercentileHistogram()
                .register(meterRegistry);

        this.circuitBreaker.getEventPublisher().onStateTransition(event -> {
            CircuitTransition transition = new CircuitTransition(
                    Instant.now(),
                    event.getStateTransition().getFromState().name(),
                    event.getStateTransition().getToState().name());
            synchronized (transitions) {
                transitions.addLast(transition);
                while (transitions.size() > 20) {
                    transitions.removeFirst();
                }
            }
            log.info("Distance circuit breaker {} -> {}",
                    transition.fromState(), transition.toState());
        });
        this.retry.getEventPublisher().onRetry(event -> retryAttempts.incrementAndGet());
    }

    @Override
    public DistanceEstimate estimate(double fromLat, double fromLng, double toLat, double toLng) {
        long startedAt = System.nanoTime();

        if (!resilienceEnabled.get()) {
            return directEstimate(fromLat, fromLng, toLat, toLng, startedAt);
        }

        AtomicInteger attemptsThisCall = new AtomicInteger();
        CheckedSupplier<DistanceEstimate> attempt = () -> {
            attemptsThisCall.incrementAndGet();
            attempts.increment();
            return timedRemoteCall(fromLat, fromLng, toLat, toLng);
        };

        CheckedSupplier<DistanceEstimate> decorated = Retry.decorateCheckedSupplier(retry, attempt);
        decorated = CircuitBreaker.decorateCheckedSupplier(circuitBreaker, decorated);
        decorated = Bulkhead.decorateCheckedSupplier(bulkhead, decorated);
        decorated = RateLimiter.decorateCheckedSupplier(rateLimiter, decorated);

        try {
            DistanceEstimate estimate = decorated.get();
            successes.increment();
            return withAttempts(estimate, attemptsThisCall.get(), startedAt);
        } catch (Throwable throwable) {
            fallbacks.increment();
            return localFallback(fromLat, fromLng, toLat, toLng, attemptsThisCall.get(), startedAt, throwable);
        }
    }

    @Override
    public DistanceClientStatus status() {
        CircuitBreaker.Metrics metrics = circuitBreaker.getMetrics();
        List<CircuitTransition> snapshot;
        synchronized (transitions) {
            snapshot = List.copyOf(transitions);
        }
        return new DistanceClientStatus(
                resilienceEnabled.get(),
                circuitBreaker.getState().name(),
                metrics.getFailureRate(),
                metrics.getNumberOfBufferedCalls(),
                metrics.getNumberOfFailedCalls(),
                metrics.getNumberOfSuccessfulCalls(),
                (int) metrics.getNumberOfNotPermittedCalls(),
                (int) retryAttempts.get(),
                bulkhead.getMetrics().getAvailableConcurrentCalls(),
                rateLimiter.getMetrics().getAvailablePermissions(),
                snapshot,
                configSnapshot());
    }

    @Override
    public void setResilienceEnabled(boolean enabled) {
        resilienceEnabled.set(enabled);
        log.info("Distance resilience patterns {}", enabled ? "enabled" : "disabled");
    }

    @Override
    public void reset() {
        circuitBreaker.reset();
        retryAttempts.set(0);
        synchronized (transitions) {
            transitions.addLast(new CircuitTransition(Instant.now(), circuitBreaker.getState().name(), "RESET"));
            while (transitions.size() > 20) {
                transitions.removeFirst();
            }
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    private DistanceEstimate timedRemoteCall(
            double fromLat, double fromLng, double toLat, double toLng) throws Exception {
        Callable<DistanceEstimate> timed = TimeLimiter.decorateFutureSupplier(
                timeLimiter,
                () -> executor.submit(() -> remoteCall(fromLat, fromLng, toLat, toLng)));
        return timed.call();
    }

    private DistanceEstimate remoteCall(double fromLat, double fromLng, double toLat, double toLng)
            throws Exception {
        long startedAt = System.nanoTime();
        String body = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/v1/distance")
                        .queryParam("fromLat", fromLat)
                        .queryParam("fromLng", fromLng)
                        .queryParam("toLat", toLat)
                        .queryParam("toLng", toLng)
                        .build())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(String.class);
        if (body == null || body.isBlank()) {
            throw new IllegalStateException("Distance service returned an empty body");
        }
        DistanceServiceResponse response = objectMapper.readValue(body, DistanceServiceResponse.class);
        remoteLatency.record(Duration.ofNanos(System.nanoTime() - startedAt));
        return new DistanceEstimate(
                response.distanceKm(),
                response.unit() == null ? "km" : response.unit(),
                response.source() == null ? "REMOTE" : response.source(),
                false,
                null,
                0,
                0,
                Instant.now());
    }

    private DistanceEstimate directEstimate(
            double fromLat, double fromLng, double toLat, double toLng, long startedAt) {
        attempts.increment();
        try {
            DistanceEstimate estimate = remoteCall(fromLat, fromLng, toLat, toLng);
            successes.increment();
            return withAttempts(estimate, 1, startedAt);
        } catch (Exception ex) {
            directFailures.increment();
            throw new DistanceServiceUnavailableException(
                    "Distance service failed and resilience is disabled: " + rootMessage(ex), ex);
        }
    }

    private DistanceEstimate localFallback(
            double fromLat,
            double fromLng,
            double toLat,
            double toLng,
            int attemptsMade,
            long startedAt,
            Throwable failure) {
        double distanceKm = Math.round(HaversineDistance.between(fromLat, fromLng, toLat, toLng) * 1000.0)
                / 1000.0;
        String reason = rootMessage(failure);
        log.warn("Distance service fallback after {} attempt(s): {}", attemptsMade, reason);
        return new DistanceEstimate(
                distanceKm,
                "km",
                "LOCAL_FALLBACK",
                true,
                reason,
                attemptsMade,
                elapsedMillis(startedAt),
                Instant.now());
    }

    private DistanceEstimate withAttempts(DistanceEstimate estimate, int attemptsMade, long startedAt) {
        return new DistanceEstimate(
                estimate.distanceKm(),
                estimate.unit(),
                estimate.source(),
                estimate.degraded(),
                estimate.detail(),
                attemptsMade,
                elapsedMillis(startedAt),
                estimate.at());
    }

    private DistanceClientConfig configSnapshot() {
        DistanceServiceProperties.Resilience resilience = properties.getResilience();
        return new DistanceClientConfig(
                properties.getBaseUrl(),
                properties.getConnectTimeout(),
                properties.getReadTimeout(),
                resilience.getRetry().getMaxAttempts(),
                resilience.getRetry().getWaitDuration(),
                resilience.getTimeout().getDuration(),
                resilience.getCircuitBreaker().getFailureRateThreshold(),
                resilience.getCircuitBreaker().getMinimumNumberOfCalls(),
                resilience.getCircuitBreaker().getSlidingWindowSize(),
                resilience.getCircuitBreaker().getWaitDurationInOpenState(),
                resilience.getCircuitBreaker().getPermittedNumberOfCallsInHalfOpenState(),
                resilience.getBulkhead().getMaxConcurrentCalls(),
                resilience.getBulkhead().getMaxWaitDuration(),
                resilience.getRateLimiter().getLimitForPeriod(),
                resilience.getRateLimiter().getLimitRefreshPeriod(),
                resilience.getRateLimiter().getTimeoutDuration());
    }

    private boolean isTransient(Throwable throwable) {
        Throwable cause = unwrap(throwable);
        return cause instanceof ResourceAccessException
                || cause instanceof HttpServerErrorException
                || cause instanceof TimeoutException
                || cause instanceof java.net.http.HttpTimeoutException
                || cause instanceof java.io.IOException;
    }

    private Throwable unwrap(Throwable throwable) {
        Throwable current = throwable;
        while ((current instanceof ExecutionException || current instanceof CompletionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = unwrap(throwable);
        while (current.getCause() != null && current.getCause() != current) {
            current = unwrap(current.getCause());
        }
        String message = current.getMessage();
        return message == null || message.isBlank() ? current.getClass().getSimpleName() : message;
    }

    private long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000L;
    }
}
