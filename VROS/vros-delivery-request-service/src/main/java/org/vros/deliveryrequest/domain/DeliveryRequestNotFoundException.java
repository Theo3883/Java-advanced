package org.vros.deliveryrequest.domain;

public class DeliveryRequestNotFoundException extends RuntimeException {

    public DeliveryRequestNotFoundException(Long id) {
        super("Delivery request " + id + " was not found");
    }
}
