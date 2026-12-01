package com.jobtracker.auth;

import com.jobtracker.auth.AuthDtos.*;
import com.jobtracker.domain.User;
import com.jobtracker.repository.UserRepository;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService auth;
    private final CurrentUser currentUser;
    private final UserRepository users;
    public AuthController(AuthService auth, CurrentUser currentUser, UserRepository users) {
        this.auth = auth; this.currentUser = currentUser; this.users = users;
    }
    @PostMapping("/auth/register") @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(@Valid @RequestBody RegisterRequest request) { return auth.register(request); }
    @PostMapping("/auth/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) { return auth.login(request); }
    @PostMapping("/auth/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) { return auth.refresh(request.refreshToken()); }
    @PostMapping("/auth/logout") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest request) { auth.logout(request.refreshToken()); }
    @GetMapping("/me") @PreAuthorize("isAuthenticated()") @SecurityRequirement(name = "bearerAuth")
    public UserResponse me() {
        User user = users.findById(currentUser.id()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials or token."));
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName());
    }
}
