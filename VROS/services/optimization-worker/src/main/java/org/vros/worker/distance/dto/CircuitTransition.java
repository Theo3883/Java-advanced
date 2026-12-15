package org.vros.worker.distance.dto;

import java.time.Instant;

public record CircuitTransition(Instant at, String fromState, String toState) {
}
