package org.vros.delivery.api;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryResponse {
    private Long id;
    private Long customerId;
    private String customerName;
    private Long assignedDriverId;
    private String assignedDriverName;
    private int quantity;
    private String notes;
    private LocalDateTime timestamp;
}
