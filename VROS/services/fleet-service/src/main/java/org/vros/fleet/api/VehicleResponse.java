package org.vros.fleet.api;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VehicleResponse {
    private Long id;
    private String name;
    private int capacity;
    private boolean available;
    private Long depotId;
    private String depotName;
    private double depotLat;
    private double depotLng;
    private Long driverId;
    private String driverName;
}
