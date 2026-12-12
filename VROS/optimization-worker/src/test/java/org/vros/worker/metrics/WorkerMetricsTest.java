package org.vros.worker.metrics;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WorkerMetricsTest {

    @Test
    void algorithmInvocationsAndDurationAreRecordedPerInvocation() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        WorkerMetrics metrics = new WorkerMetrics(registry);

        Timer.Sample first = metrics.algorithmStarted("GREEDY_NEAREST_NEIGHBOR", 10);
        metrics.algorithmFinished(first, "GREEDY_NEAREST_NEIGHBOR", 10, true);

        Timer.Sample second = metrics.algorithmStarted("GREEDY_NEAREST_NEIGHBOR", 200);
        metrics.algorithmFinished(second, "GREEDY_NEAREST_NEIGHBOR", 200, false);

        assertThat(registry.get("vros.optimization.algorithm.invocations")
                .tags("algorithm", "GREEDY_NEAREST_NEIGHBOR", "outcome", "success", "size", "small")
                .counter()
                .count()).isEqualTo(1.0);
        assertThat(registry.get("vros.optimization.algorithm.invocations")
                .tags("algorithm", "GREEDY_NEAREST_NEIGHBOR", "outcome", "failure", "size", "large")
                .counter()
                .count()).isEqualTo(1.0);
        assertThat(registry.find("vros.optimization.algorithm.duration")
                .tags("algorithm", "GREEDY_NEAREST_NEIGHBOR", "outcome", "success", "size", "small")
                .timer().count()).isEqualTo(1L);
        assertThat(registry.find("vros.optimization.algorithm.duration")
                .tags("algorithm", "GREEDY_NEAREST_NEIGHBOR", "outcome", "failure", "size", "large")
                .timer().count()).isEqualTo(1L);
    }

    @Test
    void problemSizeBucketsAreLowCardinality() {
        assertThat(WorkerMetrics.sizeBucket(0)).isEqualTo("empty");
        assertThat(WorkerMetrics.sizeBucket(25)).isEqualTo("small");
        assertThat(WorkerMetrics.sizeBucket(26)).isEqualTo("medium");
        assertThat(WorkerMetrics.sizeBucket(100)).isEqualTo("medium");
        assertThat(WorkerMetrics.sizeBucket(101)).isEqualTo("large");
    }
}
