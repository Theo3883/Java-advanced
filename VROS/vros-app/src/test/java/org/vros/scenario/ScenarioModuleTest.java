package org.vros.scenario;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.PublishedEvents;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.vros.delivery.api.Delivery;
import org.vros.delivery.api.DeliveryService;
import org.vros.fleet.api.VehicleService;
import org.vros.scenario.api.Scenario;
import org.vros.scenario.api.ScenarioCreatedEvent;
import org.vros.scenario.api.ScenarioService;
import org.vros.scenario.internal.port.ScenarioRepository;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ApplicationModuleTest(mode = ApplicationModuleTest.BootstrapMode.STANDALONE)
class ScenarioModuleTest {

    @MockitoBean
    ScenarioRepository scenarioRepository;

    @MockitoBean
    DeliveryService deliveryService;

    @MockitoBean
    VehicleService vehicleService;

    @Autowired
    ScenarioService scenarioService;

    @Test
    void saves_scenario_through_delivery_api_and_publishes_event(PublishedEvents events) {

        when(deliveryService.findById(7L)).thenReturn(Optional.of(Delivery.builder().id(7L).build()));
        when(scenarioRepository.save(any(Scenario.class))).thenAnswer(invocation -> {
            Scenario scenario = invocation.getArgument(0);
            scenario.setId(42L);
            return scenario;
        });

        Scenario saved = scenarioService.save(Scenario.builder()
                .name("Morning run")
                .deliveries(Set.of(Delivery.builder().id(7L).build()))
                .build());

        assertThat(saved.getId()).isEqualTo(42L);
        verify(deliveryService).findById(7L);

        assertThat(events.ofType(ScenarioCreatedEvent.class)
                .matching(event -> event.scenarioId().equals(42L)))
                .hasSize(1);
    }
}
