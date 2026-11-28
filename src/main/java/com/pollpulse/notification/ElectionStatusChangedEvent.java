package com.pollpulse.notification;

import com.pollpulse.election.ElectionStatus;

/**
 * Published when an election moves to a new status. Listeners (Observer pattern)
 * react to it without the election code knowing who is listening.
 */
public record ElectionStatusChangedEvent(Long electionId, ElectionStatus oldStatus, ElectionStatus newStatus) {
}
