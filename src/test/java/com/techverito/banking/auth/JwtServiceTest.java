package com.techverito.banking.auth;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET = "test-only-secret-key-that-is-long-enough-for-hs256-signing";

    private final JwtService jwtService = new JwtService(SECRET, 60_000L);

    @Test
    void generatedTokenRoundTripsUsernameAndRole() {
        String token = jwtService.generateToken("alice", "ADMIN");

        assertEquals("alice", jwtService.extractUsername(token));
        assertEquals("ADMIN", jwtService.extractRole(token));
        assertTrue(jwtService.isTokenValid(token, "alice"));
    }

    @Test
    void tokenForDifferentUserIsInvalid() {
        String token = jwtService.generateToken("alice", "USER");

        assertFalse(jwtService.isTokenValid(token, "bob"));
    }

    @Test
    void malformedTokenIsInvalid() {
        assertFalse(jwtService.isTokenValid("not-a-jwt", "alice"));
    }

    @Test
    void tamperedTokenIsInvalid() {
        String token = jwtService.generateToken("alice", "USER");
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertFalse(jwtService.isTokenValid(tampered, "alice"));
    }

    @Test
    void expiredTokenIsInvalid() {
        String expired = Jwts.builder()
                .subject("alice")
                .claim("role", "USER")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000L))
                .expiration(new Date(System.currentTimeMillis() - 60_000L))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();

        assertFalse(jwtService.isTokenValid(expired, "alice"));
    }
}
