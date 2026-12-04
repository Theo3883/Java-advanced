package org.vros.scenario.api;

import java.time.Instant;

/**
 * Domain event published by the scenario module once a new scenario has been persisted.
 */
public record ScenarioCreatedEvent(Long scenarioId, String name, Instant createdAt) {
}
