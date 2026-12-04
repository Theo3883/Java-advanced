package org.vros.scenario.api;

import lombok.*;
import org.vros.delivery.api.Delivery;
import org.vros.fleet.api.Vehicle;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"vehicles", "deliveries"})
public class Scenario {

    private Long id;
    private String name;
    @Builder.Default
    private Set<Vehicle> vehicles = new HashSet<>();
    @Builder.Default
    private Set<Delivery> deliveries = new HashSet<>();
}
