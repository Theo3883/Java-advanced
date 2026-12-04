package org.vros.delivery.client;

public record CustomerInfo(
        Long id,
        String name,
        String email,
        String phone,
        String address,
        Double lat,
        Double lng,
        Long userId,
        String userSubject) {
}
