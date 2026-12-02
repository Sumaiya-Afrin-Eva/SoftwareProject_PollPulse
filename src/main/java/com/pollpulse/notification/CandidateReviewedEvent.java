package com.pollpulse.notification;

import com.pollpulse.candidate.CandidateStatus;

/**
 * Published when a commissioner approves or rejects a nomination.
 */
public record CandidateReviewedEvent(Long candidateId, Long userId, CandidateStatus status, String remarks) {
}
