package org.vros.deliveryrequest.api;

import org.vros.deliveryrequest.domain.DeliveryRequestEntity;
import org.vros.deliveryrequest.domain.DeliveryRequestStatus;

import java.time.Instant;

public record DeliveryRequestResponse(
        Long id,
        Long customerId,
        int quantity,
        double latitude,
        double longitude,
        String notes,
        DeliveryRequestStatus status,
        Instant createdAt,
        Instant updatedAt) {

    public static DeliveryRequestResponse from(DeliveryRequestEntity entity) {
        return new DeliveryRequestResponse(
                entity.getId(),
                entity.getCustomerId(),
                entity.getQuantity(),
                entity.getLatitude(),
                entity.getLongitude(),
                entity.getNotes(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
