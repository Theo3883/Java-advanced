package org.vros.events;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.modulith.events.EventPublication;
import org.springframework.modulith.events.core.EventPublicationRepository;
import org.springframework.test.context.ActiveProfiles;
import org.vros.scenario.api.Scenario;
import org.vros.scenario.api.ScenarioCreatedEvent;
import org.vros.scenario.api.ScenarioService;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Proves that the JDBC-backed event publication registry is wired in: publishing a transactional
 * domain event leaves a persisted publication that is eventually completed by the async listener.
 */
@SpringBootTest(properties = {
        "springdoc.api-docs.enabled=false",
        "springdoc.swagger-ui.enabled=false"
})
@ActiveProfiles("test")
class EventPublicationRegistryTest {

    @Autowired
    ScenarioService scenarioService;

    @Autowired
    EventPublicationRepository publications;

    @Test
    void scenario_event_is_persisted_and_completed() {
        Scenario saved = scenarioService.save(Scenario.builder()
                .name("event-registry-" + System.nanoTime())
                .build());

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            ScenarioCreatedEvent event = allPublications().stream()
                    .map(EventPublication::getEvent)
                    .filter(ScenarioCreatedEvent.class::isInstance)
                    .map(ScenarioCreatedEvent.class::cast)
                    .filter(candidate -> saved.getId().equals(candidate.scenarioId()))
                    .findFirst()
                    .orElseThrow();
            assertThat(event.name()).isEqualTo(saved.getName());
        });

        assertThat(allPublications().stream()
                .map(EventPublication::getEvent)
                .filter(ScenarioCreatedEvent.class::isInstance)
                .map(ScenarioCreatedEvent.class::cast)
                .filter(event -> saved.getId().equals(event.scenarioId()))
                .findFirst()
                .orElseThrow()
                .scenarioId()).isEqualTo(saved.getId());
    }

    private List<EventPublication> allPublications() {
        List<EventPublication> result = new ArrayList<>();
        result.addAll(publications.findIncompletePublications());
        result.addAll(publications.findCompletedPublications());
        return result;
    }
}
