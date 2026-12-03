package com.pollpulse.voting;

import java.time.LocalDateTime;

/**
 * The one and only time the raw ballot token leaves the server. The stored value is
 * its hash, so this response cannot be reproduced later.
 */
public record BallotTokenResponse(String token, LocalDateTime expiresAt) {
}
