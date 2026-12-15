package org.vros.identity.api;

import java.time.Instant;

public record UserResponse(
        Long id,
        String keycloakSubject,
        String email,
        String displayName) {
}
