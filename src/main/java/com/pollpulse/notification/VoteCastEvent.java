package com.pollpulse.notification;

/**
 * Published after a ballot is stored, so the voter can be sent their receipt code.
 */
public record VoteCastEvent(Long electionId, Long userId, String receiptCode) {
}
