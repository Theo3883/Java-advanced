package org.vros.distance.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HaversineCalculatorTest {

    private final HaversineCalculator calculator = new HaversineCalculator();

    @Test
    void computesKnownInterCityDistance() {
        // Bucharest -> Cluj-Napoca is roughly 324 km as the crow flies.
        double distance = calculator.distanceKm(44.4268, 26.1025, 46.7712, 23.6236);

        assertThat(distance).isBetween(300.0, 340.0);
    }

    @Test
    void samePointIsZero() {
        assertThat(calculator.distanceKm(44.4268, 26.1025, 44.4268, 26.1025)).isZero();
    }

    @Test
    void isSymmetric() {
        double forward = calculator.distanceKm(44.4268, 26.1025, 46.7712, 23.6236);
        double backward = calculator.distanceKm(46.7712, 23.6236, 44.4268, 26.1025);

        assertThat(forward).isEqualTo(backward);
    }
}
