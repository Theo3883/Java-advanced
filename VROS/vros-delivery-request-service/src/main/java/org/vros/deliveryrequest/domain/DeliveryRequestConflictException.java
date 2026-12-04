package org.vros.deliveryrequest.domain;

public class DeliveryRequestConflictException extends RuntimeException {

    public DeliveryRequestConflictException(String message) {
        super(message);
    }
}
