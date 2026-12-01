package com.jobtracker.auth;

import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component("currentUser")
public class CurrentUser {
    public UUID id() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (!(principal instanceof Jwt jwt)) throw new IllegalStateException("JWT authentication required");
        return UUID.fromString(jwt.getSubject());
    }
    public boolean isOwner(UUID userId) {
        return userId != null && userId.equals(id());
    }
}
