package org.vros.scenario.domain;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "scenarios")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScenarioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "scenario_vehicles", joinColumns = @JoinColumn(name = "scenario_id"))
    @Column(name = "vehicle_id", nullable = false)
    @Builder.Default
    private Set<Long> vehicleIds = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "scenario_deliveries", joinColumns = @JoinColumn(name = "scenario_id"))
    @Column(name = "delivery_id", nullable = false)
    @Builder.Default
    private Set<Long> deliveryIds = new HashSet<>();
}
