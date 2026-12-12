package org.vros.fleet.api;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DepotResponse {
    private Long id;
    private String name;
    private double lat;
    private double lng;
}
