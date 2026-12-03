package org.vros.optimization.internal;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import org.vros.scenario.api.ScenarioCreatedEvent;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Consumes {@link ScenarioCreatedEvent}s from the scenario module and keeps track of scenarios
 * that have not been optimized yet. The listener is asynchronous and driven through the
 * persistent Spring Modulith event publication registry.
 */
@Component
public class ScenarioCreatedListener {

    private final Set<Long> pendingScenarioIds = ConcurrentHashMap.newKeySet();

    @ApplicationModuleListener
    public void onScenarioCreated(ScenarioCreatedEvent event) {
        pendingScenarioIds.add(event.scenarioId());
    }

    public boolean isPending(Long scenarioId) {
        return pendingScenarioIds.contains(scenarioId);
    }
}
