package com.pollpulse.voting;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

import com.pollpulse.audit.HashUtil;
import org.springframework.stereotype.Component;

/**
 * Creates, hashes and validates the one-time ballot token.
 *
 * <p>Only the SHA-256 hash of a token is ever stored, so a database leak does not
 * hand anyone a usable ballot. Comparison goes through
 * {@link MessageDigest#isEqual} so a wrong token cannot be guessed byte by byte
 * from the response time.
 */
@Component
public class TokenService {

    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /** 32 random bytes, Base64 URL encoded without padding (43 characters). */
    public String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** The value stored in {@code voter_registry.token_hash}. */
    public String hash(String raw) {
        return HashUtil.sha256Hex(raw);
    }

    /** Constant-time comparison of a presented token against a stored hash. */
    public boolean matches(String raw, String storedHash) {
        if (raw == null || storedHash == null) {
            return false;
        }
        byte[] expected = hash(raw).getBytes(StandardCharsets.UTF_8);
        byte[] actual = storedHash.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }

    /**
     * True only when the registry holds a token hash, that token has not expired,
     * and the presented raw token is the one that was issued.
     */
    public boolean isValid(VoterRegistry registry, String rawToken, LocalDateTime now) {
        if (registry == null || rawToken == null || rawToken.isBlank()) {
            return false;
        }
        String storedHash = registry.getTokenHash();
        LocalDateTime expiry = registry.getTokenExpiry();
        if (storedHash == null || expiry == null) {
            return false;
        }
        // "Not expired" means the expiry instant has not been reached yet.
        if (!now.isBefore(expiry)) {
            return false;
        }
        return matches(rawToken, storedHash);
    }
}
