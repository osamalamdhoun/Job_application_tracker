package com.jobtracker;

import java.net.URI;
import java.net.http.*;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthIntegrationTests {
    @Container static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
    @LocalServerPort int port;
    @Autowired JwtEncoder encoder;
    private final HttpClient client = HttpClient.newHttpClient();

    @Test void registrationLoginRotationLogoutAndIsolation() throws Exception {
        var unauthenticated = get("/api/me", null);
        assertThat(unauthenticated.statusCode()).isEqualTo(401);

        var a = post("/api/auth/register", "{\"email\":\"a@example.com\",\"password\":\"password123\",\"displayName\":\"Alice\"}");
        var b = post("/api/auth/register", "{\"email\":\"b@example.com\",\"password\":\"password123\",\"displayName\":\"Bob\"}");
        assertThat(a.statusCode()).isEqualTo(201);
        assertThat(b.statusCode()).isEqualTo(201);
        String accessA = value(a.body(), "accessToken");
        String accessB = value(b.body(), "accessToken");
        assertThat(get("/api/me", accessA).body()).contains("a@example.com").doesNotContain("b@example.com");
        assertThat(get("/api/me", accessB).body()).contains("b@example.com").doesNotContain("a@example.com");

        assertThat(post("/api/auth/login", "{\"email\":\"a@example.com\",\"password\":\"wrongpassword\"}").statusCode()).isEqualTo(401);
        assertThat(post("/api/auth/login", "{\"email\":\"missing@example.com\",\"password\":\"wrongpassword\"}").statusCode()).isEqualTo(401);
        var login = post("/api/auth/login", "{\"email\":\"a@example.com\",\"password\":\"password123\"}");
        assertThat(login.statusCode()).isEqualTo(200);
        String refresh = value(login.body(), "refreshToken");
        var rotated = post("/api/auth/refresh", tokenJson(refresh));
        assertThat(rotated.statusCode()).isEqualTo(200);
        assertThat(post("/api/auth/refresh", tokenJson(refresh)).statusCode()).isEqualTo(401);
        String newRefresh = value(rotated.body(), "refreshToken");
        assertThat(newRefresh).isNotEqualTo(refresh);
        assertThat(post("/api/auth/logout", tokenJson(newRefresh)).statusCode()).isEqualTo(204);
        assertThat(post("/api/auth/refresh", tokenJson(newRefresh)).statusCode()).isEqualTo(401);

        Instant old = Instant.now().minusSeconds(3600);
        String expired = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
            JwtClaimsSet.builder().issuer("job-application-tracker").subject("00000000-0000-0000-0000-000000000001").issuedAt(old).expiresAt(old.plusSeconds(900)).build())).getTokenValue();
        assertThat(get("/api/me", expired).statusCode()).isEqualTo(401);
        assertThat(post("/api/auth/register", "{\"email\":\"invalid\",\"password\":\"short\",\"displayName\":\"X\"}").statusCode()).isEqualTo(400);
    }
    private HttpResponse<String> post(String path, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
    private HttpResponse<String> get(String path, String token) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token != null) builder.header("Authorization", "Bearer " + token);
        return client.send(builder.GET().build(), HttpResponse.BodyHandlers.ofString());
    }
    private String tokenJson(String token) { return "{\"refreshToken\":\"" + token + "\"}"; }
    private String value(String json, String key) {
        var matcher = java.util.regex.Pattern.compile("\"" + key + "\":\"([^\"]+)\"").matcher(json);
        if (!matcher.find()) throw new AssertionError("Missing " + key + " in " + json);
        return matcher.group(1);
    }
}
