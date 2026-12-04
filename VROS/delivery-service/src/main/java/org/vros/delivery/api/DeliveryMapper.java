package org.vros.delivery.api;

import org.vros.delivery.domain.DeliveryEntity;

public final class DeliveryMapper {

    private DeliveryMapper() {
    }

    public static DeliveryResponse toResponse(DeliveryEntity delivery) {
        return DeliveryResponse.builder()
                .id(delivery.getId())
                .customerId(delivery.getCustomerId())
                .customerName(delivery.getCustomerName())
                .assignedDriverId(delivery.getAssignedDriverId())
                .assignedDriverName(delivery.getAssignedDriverName())
                .quantity(delivery.getQuantity())
                .notes(delivery.getNotes())
                .timestamp(delivery.getTimestamp())
                .build();
    }
}
