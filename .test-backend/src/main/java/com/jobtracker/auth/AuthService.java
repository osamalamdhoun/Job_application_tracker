package com.jobtracker.auth;

import com.jobtracker.auth.AuthDtos.*;
import com.jobtracker.domain.RefreshToken;
import com.jobtracker.domain.User;
import com.jobtracker.repository.RefreshTokenRepository;
import com.jobtracker.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private static final String DUMMY_HASH = "$2a$10$7EqJtq98hPqEX7fNZaFWoO5uXEkQdQtAXU3VvWvTCpRBd5p3bBvnO";
    private final UserRepository users;
    private final RefreshTokenRepository tokens;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository users, RefreshTokenRepository tokens, PasswordEncoder passwords, JwtEncoder encoder) {
        this.users = users; this.tokens = tokens; this.passwords = passwords; this.encoder = encoder;
    }

    @Transactional
    public TokenResponse register(RegisterRequest input) {
        String email = normalize(input.email());
        checkPasswordBytes(input.password());
        if (users.findByEmail(email).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered.");
        User user = new User();
        user.setEmail(email); user.setPasswordHash(passwords.encode(input.password())); user.setDisplayName(input.displayName().trim());
        users.saveAndFlush(user);
        return issue(user);
    }

    @Transactional
    public TokenResponse login(LoginRequest input) {
        String email = normalize(input.email());
        User user = users.findByEmail(email).orElse(null);
        boolean tooLong = input.password().getBytes(StandardCharsets.UTF_8).length > 72;
        boolean matches = passwords.matches(tooLong ? "invalid" : input.password(), user == null ? DUMMY_HASH : user.getPasswordHash());
        if (user == null || !matches || input.password().getBytes(StandardCharsets.UTF_8).length > 72)
            throw unauthorized();
        return issue(user);
    }

    @Transactional
    public TokenResponse refresh(String raw) {
        RefreshToken token = tokens.findLockedByTokenHash(hash(raw)).orElseThrow(AuthService::unauthorized);
        Instant now = Instant.now();
        if (token.getRevokedAt() != null || !token.getExpiresAt().isAfter(now)) throw unauthorized();
        token.setRevokedAt(now);
        return issue(token.getUser());
    }

    @Transactional
    public void logout(String raw) {
        tokens.findLockedByTokenHash(hash(raw)).ifPresent(token -> {
            if (token.getRevokedAt() == null) token.setRevokedAt(Instant.now());
        });
    }

    private TokenResponse issue(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("job-application-tracker")
            .subject(user.getId().toString()).issuedAt(now).expiresAt(now.plus(15, ChronoUnit.MINUTES)).build();
        String jwt = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken token = new RefreshToken(); token.setUser(user); token.setTokenHash(hash(raw));
        token.setExpiresAt(now.plus(30, ChronoUnit.DAYS)); tokens.save(token);
        return new TokenResponse(jwt, "Bearer", 900, raw);
    }

    private static String normalize(String email) { return email.trim().toLowerCase(Locale.ROOT); }
    private static void checkPasswordBytes(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at most 72 UTF-8 bytes.");
    }
    private static ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials or token.");
    }
    private static String hash(String raw) {
        try { return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
