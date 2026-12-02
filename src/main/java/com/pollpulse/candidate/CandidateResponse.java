package com.pollpulse.candidate;

import java.time.LocalDateTime;

public record CandidateResponse(
        Long id,
        Long userId,
        String userName,
        Long positionId,
        String positionTitle,
        Long electionId,
        String manifesto,
        CandidateStatus status,
        String remarks,
        LocalDateTime createdAt) {

    public static CandidateResponse from(Candidate candidate) {
        return new CandidateResponse(
                candidate.getId(),
                candidate.getUser().getId(),
                candidate.getUser().getName(),
                candidate.getPosition().getId(),
                candidate.getPosition().getTitle(),
                candidate.getPosition().getElection().getId(),
                candidate.getManifesto(),
                candidate.getStatus(),
                candidate.getRemarks(),
                candidate.getCreatedAt());
    }
}
