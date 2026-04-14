package com.opcd.user.service;

import com.opcd.user.config.JwtProperties;
import com.opcd.user.entity.Role;
import com.opcd.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        var properties = new JwtProperties(
                "test-secret-key-that-is-at-least-256-bits-long-for-hmac-sha-testing",
                900000,   // 15 min access token
                604800000 // 7 days refresh token
        );
        jwtService = new JwtService(properties);
    }

    @Test
    void generateToken_shouldCreateValidToken() {
        var user = createUser(1L, "test@mail.com", Role.USER);

        var token = jwtService.generateToken(user);

        assertThat(token).isNotBlank();
        assertThat(jwtService.isValid(token)).isTrue();
    }

    @Test
    void getEmail_shouldReturnSubjectFromToken() {
        var user = createUser(1L, "test@mail.com", Role.USER);

        var token = jwtService.generateToken(user);

        assertThat(jwtService.getEmail(token)).isEqualTo("test@mail.com");
    }

    @Test
    void parseToken_shouldContainRoleClaim() {
        var user = createUser(1L, "admin@mail.com", Role.ADMIN);

        var token = jwtService.generateToken(user);
        var claims = jwtService.parseToken(token);

        assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
        assertThat(claims.get("userId", Long.class)).isEqualTo(1L);
    }

    @Test
    void isValid_shouldReturnFalseForInvalidToken() {
        assertThat(jwtService.isValid("invalid.token.here")).isFalse();
    }

    @Test
    void isValid_shouldReturnFalseForTamperedToken() {
        var user = createUser(1L, "test@mail.com", Role.USER);
        var token = jwtService.generateToken(user);

        var tampered = token.substring(0, token.length() - 5) + "XXXXX";

        assertThat(jwtService.isValid(tampered)).isFalse();
    }

    @Test
    void isValid_shouldReturnFalseForExpiredToken() {
        var properties = new JwtProperties(
                "test-secret-key-that-is-at-least-256-bits-long-for-hmac-sha-testing",
                -1000, // Already expired
                604800000
        );
        var expiredJwtService = new JwtService(properties);
        var user = createUser(1L, "test@mail.com", Role.USER);

        var token = expiredJwtService.generateToken(user);

        assertThat(jwtService.isValid(token)).isFalse();
    }

    @Test
    void tokenFromDifferentSecret_shouldBeInvalid() {
        var otherProperties = new JwtProperties(
                "another-secret-key-that-is-at-least-256-bits-long-for-hmac-sha-other",
                900000,
                604800000
        );
        var otherJwtService = new JwtService(otherProperties);
        var user = createUser(1L, "test@mail.com", Role.USER);

        var token = otherJwtService.generateToken(user);

        assertThat(jwtService.isValid(token)).isFalse();
    }

    @Test
    void generateRefreshToken_shouldReturnUUID() {
        var token = jwtService.generateRefreshToken();
        assertThat(token).isNotBlank();
        assertThat(token).matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }

    @Test
    void getRefreshTokenExpirationMs_shouldReturnConfiguredValue() {
        assertThat(jwtService.getRefreshTokenExpirationMs()).isEqualTo(604800000);
    }

    private User createUser(Long id, String email, Role role) {
        var user = new User(email, "password", "Test", role);
        try {
            var idField = User.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(user, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return user;
    }
}
