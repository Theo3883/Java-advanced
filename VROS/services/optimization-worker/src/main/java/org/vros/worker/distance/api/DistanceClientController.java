package org.vros.worker.distance.api;

import org.vros.worker.distance.client.DistanceClient;
import org.vros.worker.distance.dto.BurstResult;
import org.vros.worker.distance.dto.DistanceClientStatus;
import org.vros.worker.distance.dto.DistanceEstimate;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Demo/operations surface for the resilient distance client.
 *
 * <p>The burst endpoint intentionally issues concurrent calls from the server so bulkhead and
 * rate-limiter rejections can be observed even from a browser that limits parallel fetches.</p>
 */
@RestController
@RequestMapping(path = {"/api/v1/distance", "/api/v1/worker/distance"}, produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class DistanceClientController {

    private final DistanceClient distanceClient;

    @GetMapping("/estimate")
    public DistanceEstimate estimate(
            @RequestParam(defaultValue = "44.4268") double fromLat,
            @RequestParam(defaultValue = "26.1025") double fromLng,
            @RequestParam(defaultValue = "46.7712") double toLat,
            @RequestParam(defaultValue = "23.6236") double toLng) {
        return distanceClient.estimate(fromLat, fromLng, toLat, toLng);
    }

    @GetMapping("/status")
    public DistanceClientStatus status() {
        return distanceClient.status();
    }

    @PostMapping("/resilience/toggle")
    public DistanceClientStatus toggleResilience(@RequestParam boolean enabled) {
        distanceClient.setResilienceEnabled(enabled);
        return distanceClient.status();
    }

    @PostMapping("/reset")
    public DistanceClientStatus reset() {
        distanceClient.reset();
        return distanceClient.status();
    }

    @PostMapping("/burst")
    public List<BurstResult> burst(
            @RequestParam(defaultValue = "10") int requests,
            @RequestParam(defaultValue = "10") int concurrency) throws Exception {
        int total = Math.max(1, Math.min(requests, 200));
        int workers = Math.max(1, Math.min(concurrency, total));
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        try {
            List<Future<BurstResult>> futures = new ArrayList<>(total);
            for (int index = 0; index < total; index++) {
                int requestIndex = index;
                futures.add(pool.submit(() -> {
                    try {
                        return new BurstResult(
                                requestIndex,
                                distanceClient.estimate(44.4268, 26.1025, 46.7712, 23.6236),
                                null);
                    } catch (RuntimeException ex) {
                        return new BurstResult(requestIndex, null, ex.getMessage());
                    }
                }));
            }
            List<BurstResult> results = new ArrayList<>(total);
            for (Future<BurstResult> future : futures) {
                results.add(future.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
