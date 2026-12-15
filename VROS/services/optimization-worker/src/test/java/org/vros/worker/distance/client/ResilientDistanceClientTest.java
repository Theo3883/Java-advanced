package org.vros.worker.distance.client;

import org.vros.worker.distance.config.DistanceServiceProperties;
import org.vros.worker.distance.dto.DistanceEstimate;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResilientDistanceClientTest {

    private enum Behavior {
        SUCCESS, ERROR, UNAVAILABLE, SLOW
    }

    private HttpServer server;
    private ExecutorService serverExecutor;
    private final AtomicReference<Behavior> behavior = new AtomicReference<>(Behavior.SUCCESS);
    private final AtomicInteger failuresRemaining = new AtomicInteger();
    private final AtomicInteger requestCount = new AtomicInteger();
    private final CountDownLatch slowRequestStarted = new CountDownLatch(1);

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/distance", this::handle);
        serverExecutor = Executors.newCachedThreadPool();
        server.setExecutor(serverExecutor);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        serverExecutor.shutdownNow();
    }

    @Test
    void remoteSuccessIsNotDegraded() {
        ResilientDistanceClient client = client(properties -> {
        });
        try {
            DistanceEstimate estimate = client.estimate(44.4268, 26.1025, 46.7712, 23.6236);

            assertThat(estimate.degraded()).isFalse();
            assertThat(estimate.source()).isEqualTo("HAVERSINE");
            assertThat(estimate.attempts()).isEqualTo(1);
            assertThat(estimate.distanceKm()).isBetween(300.0, 340.0);
        } finally {
            client.shutdown();
        }
    }

    @Test
    void retriesTransientFailures() {
        failuresRemaining.set(2);
        ResilientDistanceClient client = client(properties ->
                properties.getResilience().getRetry().setMaxAttempts(3));
        try {
            DistanceEstimate estimate = client.estimate(44.4268, 26.1025, 46.7712, 23.6236);

            assertThat(estimate.degraded()).isFalse();
            assertThat(estimate.attempts()).isEqualTo(3);
            assertThat(requestCount.get()).isEqualTo(3);
            assertThat(client.status().retryAttempts()).isEqualTo(2);
        } finally {
            client.shutdown();
        }
    }

    @Test
    void fallsBackWhenServiceIsUnavailable() {
        behavior.set(Behavior.UNAVAILABLE);
        ResilientDistanceClient client = client(properties ->
                properties.getResilience().getRetry().setMaxAttempts(2));
        try {
            DistanceEstimate estimate = client.estimate(44.4268, 26.1025, 46.7712, 23.6236);

            assertThat(estimate.degraded()).isTrue();
            assertThat(estimate.source()).isEqualTo("LOCAL_FALLBACK");
            assertThat(estimate.attempts()).isEqualTo(2);
            assertThat(estimate.detail()).contains("503");
            assertThat(estimate.distanceKm()).isBetween(300.0, 340.0);
        } finally {
            client.shutdown();
        }
    }

    @Test
    void fallsBackWhenTheCallIsTooSlow() {
        behavior.set(Behavior.SLOW);
        ResilientDistanceClient client = client(properties -> {
            properties.setReadTimeout(Duration.ofMillis(120));
            properties.getResilience().getTimeout().setDuration(Duration.ofMillis(150));
            properties.getResilience().getRetry().setMaxAttempts(1);
        });
        try {
            DistanceEstimate estimate = client.estimate(44.4268, 26.1025, 46.7712, 23.6236);

            assertThat(estimate.degraded()).isTrue();
            assertThat(estimate.source()).isEqualTo("LOCAL_FALLBACK");
            assertThat(estimate.elapsedMs()).isLessThan(1000);
        } finally {
            client.shutdown();
        }
    }

    @Test
    void circuitBreakerOpensAndRecovers() throws Exception {
        behavior.set(Behavior.ERROR);
        ResilientDistanceClient client = client(properties -> {
            DistanceServiceProperties.CircuitBreaker breaker = properties.getResilience().getCircuitBreaker();
            breaker.setMinimumNumberOfCalls(2);
            breaker.setSlidingWindowSize(2);
            breaker.setFailureRateThreshold(50);
            breaker.setWaitDurationInOpenState(Duration.ofMillis(100));
            breaker.setPermittedNumberOfCallsInHalfOpenState(1);
            properties.getResilience().getRetry().setMaxAttempts(1);
        });
        try {
            client.estimate(44.4268, 26.1025, 46.7712, 23.6236);
            client.estimate(44.4268, 26.1025, 46.7712, 23.6236);
            assertThat(client.status().circuitBreakerState()).isEqualTo("OPEN");

            behavior.set(Behavior.SUCCESS);
            Thread.sleep(150);
            DistanceEstimate recovered = client.estimate(44.4268, 26.1025, 46.7712, 23.6236);

            assertThat(recovered.degraded()).isFalse();
            assertThat(client.status().circuitBreakerState()).isEqualTo("CLOSED");
            List<String> transitions = client.status().transitions().stream()
                    .map(transition -> transition.fromState() + "->" + transition.toState())
                    .toList();
            assertThat(transitions).contains("CLOSED->OPEN", "OPEN->HALF_OPEN", "HALF_OPEN->CLOSED");
        } finally {
            client.shutdown();
        }
    }

    @Test
    void bulkheadRejectsConcurrentCallsWithoutBlockingTheCaller() throws Exception {
        behavior.set(Behavior.SLOW);
        ResilientDistanceClient client = client(properties -> {
            properties.getResilience().getBulkhead().setMaxConcurrentCalls(1);
            properties.getResilience().getBulkhead().setMaxWaitDuration(Duration.ZERO);
            properties.getResilience().getRateLimiter().setLimitForPeriod(100);
            properties.getResilience().getCircuitBreaker().setMinimumNumberOfCalls(100);
            properties.getResilience().getTimeout().setDuration(Duration.ofSeconds(2));
            properties.setReadTimeout(Duration.ofSeconds(2));
        });
        ExecutorService caller = Executors.newSingleThreadExecutor();
        try {
            Future<DistanceEstimate> first = caller.submit(
                    () -> client.estimate(44.4268, 26.1025, 46.7712, 23.6236));
            assertThat(slowRequestStarted.await(2, TimeUnit.SECONDS)).isTrue();

            long startedAt = System.nanoTime();
            DistanceEstimate rejected = client.estimate(44.4268, 26.1025, 46.7712, 23.6236);
            long elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L;

            assertThat(rejected.degraded()).isTrue();
            assertThat(rejected.detail().toLowerCase()).contains("bulkhead");
            assertThat(elapsedMs).isLessThan(500);
            assertThat(first.get(3, TimeUnit.SECONDS).degraded()).isFalse();
        } finally {
            caller.shutdownNow();
            client.shutdown();
        }
    }

    @Test
    void rateLimiterRejectsExcessCalls() {
        ResilientDistanceClient client = client(properties -> {
            DistanceServiceProperties.RateLimiter limiter = properties.getResilience().getRateLimiter();
            limiter.setLimitForPeriod(1);
            limiter.setLimitRefreshPeriod(Duration.ofSeconds(10));
            limiter.setTimeoutDuration(Duration.ZERO);
            properties.getResilience().getRetry().setMaxAttempts(1);
        });
        try {
            DistanceEstimate first = client.estimate(44.4268, 26.1025, 46.7712, 23.6236);
            DistanceEstimate second = client.estimate(44.4268, 26.1025, 46.7712, 23.6236);

            assertThat(first.degraded()).isFalse();
            assertThat(second.degraded()).isTrue();
            assertThat(second.attempts()).isZero();
            assertThat(second.detail().toLowerCase()).contains("ratelimiter");
        } finally {
            client.shutdown();
        }
    }

    @Test
    void disablingResiliencePropagatesTheRemoteFailure() {
        behavior.set(Behavior.ERROR);
        ResilientDistanceClient client = client(properties -> properties.getResilience().setEnabled(false));
        try {
            assertThat(client.status().resilienceEnabled()).isFalse();
            assertThatThrownBy(() -> client.estimate(44.4268, 26.1025, 46.7712, 23.6236))
                    .isInstanceOf(DistanceServiceUnavailableException.class)
                    .hasMessageContaining("resilience is disabled");
        } finally {
            client.shutdown();
        }
    }

    private ResilientDistanceClient client(Consumer<DistanceServiceProperties> customizer) {
        DistanceServiceProperties properties = new DistanceServiceProperties();
        properties.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        properties.setConnectTimeout(Duration.ofMillis(300));
        properties.setReadTimeout(Duration.ofMillis(500));
        properties.getResilience().getRetry().setMaxAttempts(1);
        properties.getResilience().getRetry().setWaitDuration(Duration.ofMillis(10));
        properties.getResilience().getTimeout().setDuration(Duration.ofSeconds(1));
        properties.getResilience().getCircuitBreaker().setMinimumNumberOfCalls(100);
        properties.getResilience().getCircuitBreaker().setSlidingWindowSize(100);
        properties.getResilience().getBulkhead().setMaxConcurrentCalls(10);
        properties.getResilience().getRateLimiter().setLimitForPeriod(100);
        properties.getResilience().getRateLimiter().setLimitRefreshPeriod(Duration.ofSeconds(1));
        customizer.accept(properties);
        return new ResilientDistanceClient(properties, new SimpleMeterRegistry());
    }

    private void handle(HttpExchange exchange) throws IOException {
        requestCount.incrementAndGet();
        if (failuresRemaining.getAndUpdate(value -> Math.max(0, value - 1)) > 0) {
            respond(exchange, 500);
            return;
        }
        switch (behavior.get()) {
            case ERROR -> respond(exchange, 500);
            case UNAVAILABLE -> respond(exchange, 503);
            case SLOW -> {
                slowRequestStarted.countDown();
                sleep(400);
                respond(exchange, 200);
            }
            case SUCCESS -> respond(exchange, 200);
        }
    }

    private void respond(HttpExchange exchange, int status) throws IOException {
        byte[] body = """
                {"distanceKm":324.512,"unit":"km","source":"HAVERSINE","elapsedMicros":10}
                """.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(body);
        }
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
