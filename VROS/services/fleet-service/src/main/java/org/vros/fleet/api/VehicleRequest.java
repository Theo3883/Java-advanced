package org.vros.fleet.api;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class VehicleRequest {

    @NotBlank
    @Size(max = 100)
    private String name;

    @Min(1)
    private int capacity;

    private boolean available = true;

    private Long depotId;
    private Long driverId;
}
