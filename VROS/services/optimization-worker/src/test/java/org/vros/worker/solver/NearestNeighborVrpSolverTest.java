package org.vros.worker.solver;

import org.junit.jupiter.api.Test;
import org.vros.contracts.optimization.DeliverySpec;
import org.vros.contracts.optimization.OptimizationRequestEvent;
import org.vros.contracts.optimization.OptimizationResultEvent;
import org.vros.contracts.optimization.VehicleSpec;
import org.vros.worker.distance.client.DistanceClient;
import org.vros.worker.distance.dto.DistanceClientStatus;
import org.vros.worker.distance.dto.DistanceEstimate;
import org.vros.worker.distance.config.DistanceServiceProperties;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class NearestNeighborVrpSolverTest {

    @Test
    void usesTheRemoteDistanceClientWhenEnabled() {
        AtomicInteger remoteCalls = new AtomicInteger();
        DistanceClient distanceClient = new StubDistanceClient(remoteCalls);
        DistanceServiceProperties properties = new DistanceServiceProperties();
        NearestNeighborVrpSolver solver = new NearestNeighborVrpSolver(distanceClient, properties);

        OptimizationResultEvent result = solver.solve(request(), null);

        assertThat(result.routes()).hasSize(1);
        assertThat(result.routes().get(0).stops()).hasSize(2);
        assertThat(result.totalDistanceKm()).isGreaterThan(0.0);
        assertThat(remoteCalls.get()).isGreaterThan(0);
    }

    @Test
    void canBypassTheRemoteServiceForLocalBenchmarks() {
        AtomicInteger remoteCalls = new AtomicInteger();
        DistanceClient distanceClient = new StubDistanceClient(remoteCalls);
        DistanceServiceProperties properties = new DistanceServiceProperties();
        properties.setSolverEnabled(false);
        NearestNeighborVrpSolver solver = new NearestNeighborVrpSolver(distanceClient, properties);

        OptimizationResultEvent result = solver.solve(request(), null);

        assertThat(result.routes()).hasSize(1);
        assertThat(remoteCalls.get()).isZero();
    }

    private OptimizationRequestEvent request() {
        return new OptimizationRequestEvent(
                OptimizationRequestEvent.CURRENT_SCHEMA_VERSION,
                UUID.randomUUID(),
                1L,
                "test",
                List.of(new VehicleSpec(1L, "van", 10, 0.0, 0.0)),
                List.of(
                        new DeliverySpec(1L, 1L, 1, 0.0, 1.0),
                        new DeliverySpec(2L, 1L, 1, 0.0, 2.0)),
                Instant.now());
    }

    private static final class StubDistanceClient implements DistanceClient {

        private final AtomicInteger calls;

        private StubDistanceClient(AtomicInteger calls) {
            this.calls = calls;
        }

        @Override
        public DistanceEstimate estimate(double fromLat, double fromLng, double toLat, double toLng) {
            calls.incrementAndGet();
            return new DistanceEstimate(
                    HaversineDistance.between(fromLat, fromLng, toLat, toLng),
                    "km",
                    "STUB",
                    false,
                    null,
                    1,
                    0,
                    Instant.now());
        }

        @Override
        public DistanceClientStatus status() {
            return null;
        }

        @Override
        public void setResilienceEnabled(boolean enabled) {
        }

        @Override
        public void reset() {
        }
    }
}
