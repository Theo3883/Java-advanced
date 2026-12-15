package org.vros.customer.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.vros.customer.domain.CustomerRepository;

@Component("ownershipChecker")
@RequiredArgsConstructor
public class CustomerOwnershipChecker {

    private final CustomerRepository repository;

    public boolean isCustomerOwner(Authentication authentication, Long customerId) {
        String subject = subject(authentication);
        if (subject == null || customerId == null) {
            return false;
        }
        return repository.findById(customerId)
                .map(customer -> subject.equals(customer.getUserSubject()))
                .orElse(false);
    }

    private String subject(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof Jwt jwt
                ? jwt.getSubject()
                : null;
    }
}
