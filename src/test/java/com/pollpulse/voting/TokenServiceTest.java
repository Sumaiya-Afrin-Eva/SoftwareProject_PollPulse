package com.pollpulse.voting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class TokenServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2030, 5, 1, 9, 0);

    private final TokenService tokenService = new TokenService();

    @Test
    void shouldNeverStoreTheRawTokenAsItsHash() {
        String raw = tokenService.generateRawToken();
        String stored = tokenService.hash(raw);

        assertNotEquals(raw, stored);
        assertEquals(43, raw.length(), "32 random bytes encode to 43 URL-safe characters");
        assertEquals(64, stored.length(), "sha256 hex is 64 characters");
    }

    @Test
    void shouldMatchOnlyTheIssuedToken() {
        String raw = tokenService.generateRawToken();
        String stored = tokenService.hash(raw);

        assertTrue(tokenService.matches(raw, stored));
        assertFalse(tokenService.matches(tokenService.generateRawToken(), stored));
    }

    @Test
    void shouldRejectToken_whenExpired() {
        String raw = tokenService.generateRawToken();
        VoterRegistry registry = new VoterRegistry(null, null);
        registry.setTokenHash(tokenService.hash(raw));
        registry.setTokenExpiry(NOW);

        assertTrue(tokenService.isValid(registry, raw, NOW.minusSeconds(1)));
        assertFalse(tokenService.isValid(registry, raw, NOW));
        assertFalse(tokenService.isValid(registry, raw, NOW.plusSeconds(1)));
    }
}
