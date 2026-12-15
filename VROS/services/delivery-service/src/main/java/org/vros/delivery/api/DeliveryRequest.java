package org.vros.delivery.api;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DeliveryRequest {

    @NotNull
    private Long customerId;

    private Long assignedDriverId;

    @Min(1)
    private int quantity;

    private String notes;

    private LocalDateTime timestamp;
}
