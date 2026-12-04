package org.vros.delivery.api;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryInternalResponse {
    private Long id;
    private Long customerId;
    private String customerName;
    private double lat;
    private double lng;
    private int quantity;
    private Long assignedDriverId;
    private String assignedDriverName;
}
