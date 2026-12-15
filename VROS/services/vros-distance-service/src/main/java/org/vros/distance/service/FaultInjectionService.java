package org.vros.distance.service;

import org.vros.distance.domain.DistanceFaultException;
import org.vros.distance.domain.FaultMode;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Runtime switch used by the demo dashboard to make the remote service fail, hang or disappear.
 *
 * <p>The mode is intentionally process-local and in-memory. It is a test/demo aid, not part of
 * the business contract.</p>
 */
@Service
public class FaultInjectionService {

    private final AtomicReference<FaultMode> mode = new AtomicReference<>(FaultMode.NONE);
    private final AtomicLong slowDelayMs;
    private final Counter injectedFaults;

    public FaultInjectionService(DistanceFaultProperties properties, MeterRegistry registry) {
        this.slowDelayMs = new AtomicLong(properties.getSlowDelayMs());
        this.injectedFaults = Counter.builder("vros.distance.faults.injected")
                .description("Number of requests that were deliberately failed or delayed")
                .register(registry);
    }

    public FaultMode mode() {
        return mode.get();
    }

    public long slowDelayMs() {
        return slowDelayMs.get();
    }

    public void configure(FaultMode newMode, Long newSlowDelayMs) {
        mode.set(newMode == null ? FaultMode.NONE : newMode);
        if (newSlowDelayMs != null) {
            slowDelayMs.set(Math.max(0, newSlowDelayMs));
        }
    }

    public void reset() {
        mode.set(FaultMode.NONE);
    }

    /**
     * Applies the configured fault. Called before calculating a distance.
     */
    public void apply() {
        FaultMode current = mode.get();
        switch (current) {
            case NONE -> {
                // normal path
            }
            case SLOW -> {
                injectedFaults.increment();
                sleep(slowDelayMs.get());
            }
            case ERROR -> {
                injectedFaults.increment();
                throw new DistanceFaultException(
                        "Injected distance-service failure (mode=ERROR)", HttpStatus.INTERNAL_SERVER_ERROR);
            }
            case UNAVAILABLE -> {
                injectedFaults.increment();
                throw new DistanceFaultException(
                        "Injected distance-service unavailability (mode=UNAVAILABLE)",
                        HttpStatus.SERVICE_UNAVAILABLE);
            }
        }
    }

    private void sleep(long millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new DistanceFaultException(
                    "Interrupted while injecting slow response", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }
}
