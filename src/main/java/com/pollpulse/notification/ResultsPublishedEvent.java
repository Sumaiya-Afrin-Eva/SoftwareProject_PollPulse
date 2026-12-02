package com.pollpulse.notification;

/**
 * Published when an election's results become visible to voters.
 */
public record ResultsPublishedEvent(Long electionId) {
}
