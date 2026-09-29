package com.ridelink.driver_vehicle_service.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    static final String SECRET = "unit-test-secret-unit-test-secret-1234";

    static SecretKey key(String secret) {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void parse_WithValidToken_ShouldReturnClaims() {
        String token = Jwts.builder().subject("42").claim("role", "DRIVER").signWith(key(SECRET)).compact();

        Claims claims = new JwtService(SECRET).parse(token);

        assertEquals("42", claims.getSubject());
        assertEquals("DRIVER", claims.get("role"));
    }

    @Test
    void parse_WithTokenSignedByAnotherSecret_ShouldThrow() {
        String token = Jwts.builder().subject("42")
                .signWith(key("another-secret-another-secret-123456")).compact();

        assertThrows(JwtException.class, () -> new JwtService(SECRET).parse(token));
    }

    @Test
    void parse_WithExpiredToken_ShouldThrow() {
        String token = Jwts.builder().subject("42")
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(key(SECRET)).compact();

        assertThrows(JwtException.class, () -> new JwtService(SECRET).parse(token));
    }

    @Test
    void parse_WithGarbage_ShouldThrow() {
        assertThrows(JwtException.class, () -> new JwtService(SECRET).parse("not-a-jwt"));
    }

    @Test
    void constructor_WithShortSecret_ShouldFailFast() {
        assertThrows(IllegalStateException.class, () -> new JwtService("too-short"));
    }
}
