package org.vros.scenario.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Set;

@Data
public class ScenarioRequest {

    @NotBlank
    @Size(max = 200)
    private String name;

    private Set<Long> vehicleIds;
    private Set<Long> deliveryIds;
}
