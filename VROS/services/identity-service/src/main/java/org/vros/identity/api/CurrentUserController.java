package org.vros.identity.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.vros.identity.domain.UserEntity;
import org.vros.platform.client.ServiceClient;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class CurrentUserController {

    private final UserSyncService userSyncService;
    private final ServiceClient customerClient;

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        UserEntity user = userSyncService.sync(jwt);
        return new UserResponse(user.getId(), user.getKeycloakSubject(), user.getEmail(), user.getDisplayName());
    }

    @PostMapping("/me/customer-profile")
    @PreAuthorize("hasRole('CUSTOMER')")
    public CustomerProfileResponse createMyProfile(@AuthenticationPrincipal Jwt jwt,
                                                   @Valid @RequestBody CustomerProfileRequest request) {
        UserEntity user = userSyncService.sync(jwt);
        CustomerProfileRequestWithIdentity body = new CustomerProfileRequestWithIdentity(
                request.getName(), user.getEmail(), request.getPhone(), request.getAddress(),
                request.getLat(), request.getLng(), user.getId(), user.getKeycloakSubject());
        return customerClient.post("/internal/customers/upsert", body, CustomerProfileResponse.class, null);
    }

    private record CustomerProfileRequestWithIdentity(
            String name,
            String email,
            String phone,
            String address,
            Double lat,
            Double lng,
            Long userId,
            String userSubject) {
    }
}
