package org.vros.scenario.api;

import org.vros.scenario.domain.ScenarioEntity;

public final class ScenarioMapper {

    private ScenarioMapper() {
    }

    public static ScenarioResponse toResponse(ScenarioEntity scenario) {
        return ScenarioResponse.builder()
                .id(scenario.getId())
                .name(scenario.getName())
                .vehicleIds(scenario.getVehicleIds())
                .deliveryIds(scenario.getDeliveryIds())
                .build();
    }
}
