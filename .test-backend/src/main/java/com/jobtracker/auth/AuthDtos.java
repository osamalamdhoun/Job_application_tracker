package com.jobtracker.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}
    public record RegisterRequest(@NotBlank @Email @Size(max = 255) String email,
                                  @NotBlank @Size(min = 8, max = 72) String password,
                                  @NotBlank @Size(max = 255) String displayName) {}
    public record LoginRequest(@NotBlank @Email @Size(max = 255) String email,
                               @NotBlank @Size(max = 72) String password) {}
    public record RefreshRequest(@NotBlank @Size(max = 128) String refreshToken) {}
    public record TokenResponse(String accessToken, String tokenType, long expiresIn, String refreshToken) {}
    public record UserResponse(UUID id, String email, String displayName) {}
}
