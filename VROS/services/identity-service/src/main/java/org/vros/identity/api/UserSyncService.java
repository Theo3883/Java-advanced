package org.vros.identity.api;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.vros.identity.domain.UserEntity;
import org.vros.identity.domain.UserRepository;
import org.vros.platform.exception.ConflictException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserSyncService {

    private final UserRepository repository;

    @Transactional
    public UserEntity sync(Jwt jwt) {
        if (jwt == null) {
            throw new IllegalArgumentException("A valid JWT is required");
        }
        String subject = jwt.getSubject();
        return repository.findByKeycloakSubject(subject)
                .orElseGet(() -> repository.save(UserEntity.builder()
                        .keycloakSubject(subject)
                        .email(email(jwt, subject))
                        .displayName(displayName(jwt, subject))
                        .enabled(true)
                        .build()));
    }

    private String email(Jwt jwt, String subject) {
        String email = jwt.getClaimAsString("email");
        return email == null || email.isBlank() ? subject + "@keycloak.local" : email;
    }

    private String displayName(Jwt jwt, String subject) {
        String name = jwt.getClaimAsString("name");
        return name == null || name.isBlank() ? "User " + subject.substring(0, Math.min(8, subject.length())) : name;
    }

    public UserEntity get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ConflictException("User " + id + " not found"));
    }
}
