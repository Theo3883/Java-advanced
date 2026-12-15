package org.vros.delivery.client;

public record DriverInfo(
        Long id,
        String name,
        String email,
        String phone,
        String userSubject) {
}
