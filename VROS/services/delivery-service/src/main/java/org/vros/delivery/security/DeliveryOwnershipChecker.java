package org.vros.delivery.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.vros.delivery.domain.DeliveryRepository;

@Component("ownershipChecker")
@RequiredArgsConstructor
public class DeliveryOwnershipChecker {

    private final DeliveryRepository repository;

    public boolean isDeliveryOwner(Authentication authentication, Long deliveryId) {
        String subject = subject(authentication);
        return subject != null && deliveryId != null && repository.findById(deliveryId)
                .map(delivery -> subject.equals(delivery.getCustomerUserSubject()))
                .orElse(false);
    }

    public boolean isDeliveryDriver(Authentication authentication, Long deliveryId) {
        String subject = subject(authentication);
        return subject != null && deliveryId != null && repository.findById(deliveryId)
                .map(delivery -> subject.equals(delivery.getAssignedDriverUserSubject()))
                .orElse(false);
    }

    public boolean isCustomerOwner(Authentication authentication, Long customerId) {
        String subject = subject(authentication);
        return subject != null && customerId != null && repository.findByCustomerIdOrderByTimestampDesc(customerId)
                .stream()
                .anyMatch(delivery -> subject.equals(delivery.getCustomerUserSubject()));
    }

    private String subject(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof Jwt jwt
                ? jwt.getSubject()
                : null;
    }
}
