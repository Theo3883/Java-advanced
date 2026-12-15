package org.vros.distance.api;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.vros.distance.service.FaultInjectionService;
import org.vros.distance.domain.FaultMode;
import org.vros.distance.domain.HaversineCalculator;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Validated
@RestController
@RequestMapping(path = "/api/v1/distance", produces = MediaType.APPLICATION_JSON_VALUE)
public class DistanceController {

    public static final String SOURCE = "HAVERSINE";

    private final HaversineCalculator calculator;
    private final FaultInjectionService faults;
    private final Counter estimates;

    public DistanceController(
            HaversineCalculator calculator,
            FaultInjectionService faults,
            MeterRegistry registry) {
        this.calculator = calculator;
        this.faults = faults;
        this.estimates = Counter.builder("vros.distance.estimates")
                .description("Distance estimates calculated by the service")
                .register(registry);
    }

    @GetMapping
    public DistanceEstimateResponse estimate(
            @RequestParam @DecimalMin("-90") @DecimalMax("90") double fromLat,
            @RequestParam @DecimalMin("-180") @DecimalMax("180") double fromLng,
            @RequestParam @DecimalMin("-90") @DecimalMax("90") double toLat,
            @RequestParam @DecimalMin("-180") @DecimalMax("180") double toLng) {
        return calculate(fromLat, fromLng, toLat, toLng);
    }

    @PostMapping(path = "/estimate", consumes = MediaType.APPLICATION_JSON_VALUE)
    public DistanceEstimateResponse estimate(@Valid @RequestBody DistanceEstimateRequest request) {
        return calculate(request.fromLat(), request.fromLng(), request.toLat(), request.toLng());
    }

    @GetMapping("/fault")
    public FaultStatus faultStatus() {
        return new FaultStatus(faults.mode(), faults.slowDelayMs());
    }

    @PutMapping(path = "/fault", consumes = MediaType.APPLICATION_JSON_VALUE)
    public FaultStatus configureFault(@RequestBody FaultConfig config) {
        faults.configure(config.mode(), config.slowDelayMs());
        return faultStatus();
    }

    @PostMapping("/fault/reset")
    public FaultStatus resetFault() {
        faults.reset();
        return faultStatus();
    }

    private DistanceEstimateResponse calculate(double fromLat, double fromLng, double toLat, double toLng) {
        faults.apply();
        long startedAt = System.nanoTime();
        double distanceKm = calculator.distanceKm(fromLat, fromLng, toLat, toLng);
        long elapsedMicros = TimeUnit.NANOSECONDS.toMicros(System.nanoTime() - startedAt);
        estimates.increment();
        return new DistanceEstimateResponse(
                fromLat, fromLng, toLat, toLng, distanceKm, "km", SOURCE, elapsedMicros, Instant.now());
    }
}
