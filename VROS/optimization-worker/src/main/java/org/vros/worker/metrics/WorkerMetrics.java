package org.vros.worker.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Worker-level Micrometer meters.
 *
 * <p>Two views of the work are exposed:</p>
 * <ul>
 *   <li>{@code vros.optimization.solve.duration} is the end-to-end asynchronous task
 *       (quantity: 100, including retries and simulated delay).</li>
 *   <li>{@code vros.optimization.algorithm.duration} and
 *       {@code vros.optimization.algorithm.invocations} describe the solver itself, so
 *       algorithm performance is not hidden by retry backoff or Kafka latency.</li>
 * </ul>
 */
@Component
public class WorkerMetrics {

    private final MeterRegistry registry;
    private final Counter submitted;
    private final Counter completed;
    private final Counter progressEvents;
    private final Timer solveDuration;
    private final AtomicInteger inflight = new AtomicInteger();

    public WorkerMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.submitted = Counter.builder("vros.optimization.jobs.submitted")
                .description("Requests accepted by the worker")
                .register(registry);
        this.completed = Counter.builder("vros.optimization.jobs.completed")
                .description("Optimization jobs that produced a result")
                .register(registry);
        this.progressEvents = Counter.builder("vros.optimization.progress.events")
                .description("Progress events published to Kafka")
                .register(registry);
        this.solveDuration = Timer.builder("vros.optimization.solve.duration")
                .description("End-to-end solver task duration, including retries")
                .publishPercentiles(0.5, 0.95, 0.99)
                .publishPercentileHistogram()
                .register(registry);
        Gauge.builder("vros.optimization.inflight", inflight, AtomicInteger::get)
                .description("Solver tasks currently executing")
                .register(registry);
    }

    public void jobSubmitted() {
        submitted.increment();
    }

    public void jobCompleted(long durationMillis) {
        completed.increment();
        solveDuration.record(Duration.ofMillis(durationMillis));
    }

    public void jobFailed(String reason) {
        Counter.builder("vros.optimization.jobs.failed")
                .description("Optimization jobs that failed")
                .tag("reason", reason == null ? "unknown" : reason)
                .register(registry)
                .increment();
    }

    public void jobRetried() {
        Counter.builder("vros.optimization.jobs.retried")
                .description("Solver or listener retries")
                .register(registry)
                .increment();
    }

    public void jobDeadLettered() {
        Counter.builder("vros.optimization.jobs.dead_lettered")
                .description("Requests routed to the dead-letter topic")
                .register(registry)
                .increment();
    }

    public void progressPublished() {
        progressEvents.increment();
    }

    public void inflightStarted() {
        inflight.incrementAndGet();
    }

    public void inflightFinished() {
        inflight.decrementAndGet();
    }

    /**
     * Starts the algorithm timer. The returned sample must be passed to
     * {@link #algorithmFinished(Timer.Sample, String, int, boolean)}, which records both the
     * invocation counter and the duration.
     */
    public Timer.Sample algorithmStarted(String algorithm, int deliveries) {
        return Timer.start(registry);
    }

    /**
     * Counts the invocation and records its duration. Kept separate from the end-to-end timer
     * so retries do not distort the algorithm latency percentiles. The outcome tag is only
     * known here (success or failure), which is why the counter is incremented at completion.
     */
    public void algorithmFinished(Timer.Sample sample, String algorithm, int deliveries, boolean success) {
        String outcome = success ? "success" : "failure";
        String size = sizeBucket(deliveries);
        Counter.builder("vros.optimization.algorithm.invocations")
                .description("Number of times the optimization algorithm was invoked")
                .tag("algorithm", algorithm)
                .tag("size", size)
                .tag("outcome", outcome)
                .register(registry)
                .increment();
        sample.stop(Timer.builder("vros.optimization.algorithm.duration")
                .description("Execution time of the optimization algorithm")
                .tag("algorithm", algorithm)
                .tag("size", size)
                .tag("outcome", outcome)
                .publishPercentiles(0.5, 0.95, 0.99)
                .publishPercentileHistogram()
                .register(registry));
    }

    /**
     * Low-cardinality problem-size bucket. Raw delivery counts would create one time series
     * per scenario size, which is not desirable in a metrics backend.
     */
    public static String sizeBucket(int deliveries) {
        if (deliveries <= 0) {
            return "empty";
        }
        if (deliveries <= 25) {
            return "small";
        }
        if (deliveries <= 100) {
            return "medium";
        }
        return "large";
    }
}
