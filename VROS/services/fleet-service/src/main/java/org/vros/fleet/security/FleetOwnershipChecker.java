package org.vros.fleet.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.vros.fleet.domain.VehicleRepository;

@Component("ownershipChecker")
@RequiredArgsConstructor
public class FleetOwnershipChecker {

    private final VehicleRepository vehicleRepository;

    public boolean isVehicleDriver(Authentication authentication, Long vehicleId) {
        String subject = subject(authentication);
        if (subject == null || vehicleId == null) {
            return false;
        }
        return vehicleRepository.findById(vehicleId)
                .map(vehicle -> vehicle.getDriver())
                .filter(java.util.Objects::nonNull)
                .map(driver -> subject.equals(driver.getUserSubject()))
                .orElse(false);
    }

    private String subject(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof Jwt jwt
                ? jwt.getSubject()
                : null;
    }
}
