package org.vros.scenario.api;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScenarioResponse {
    private Long id;
    private String name;
    private Set<Long> vehicleIds;
    private Set<Long> deliveryIds;
}
