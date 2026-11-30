package com.pollpulse.election;

import java.time.LocalDateTime;
import java.util.List;

import com.pollpulse.election.state.ElectionStateFactory;

public record ElectionResponse(
        Long id,
        String title,
        String description,
        LocalDateTime startTime,
        LocalDateTime endTime,
        ElectionStatus status,
        BallotType ballotType,
        String eligibleDepartment,
        String eligibleBatch,
        String eligibleHall,
        String createdByName,
        LocalDateTime createdAt,
        long positionCount,
        List<ElectionStatus> allowedNextStatuses) {

    public static ElectionResponse from(Election election, long positionCount) {
        return new ElectionResponse(
                election.getId(),
                election.getTitle(),
                election.getDescription(),
                election.getStartTime(),
                election.getEndTime(),
                election.getStatus(),
                election.getBallotType(),
                election.getEligibleDepartment(),
                election.getEligibleBatch(),
                election.getEligibleHall(),
                election.getCreatedBy() == null ? null : election.getCreatedBy().getName(),
                election.getCreatedAt(),
                positionCount,
                ElectionStateFactory.forStatus(election.getStatus()).allowedNext().stream()
                        .sorted()
                        .toList());
    }
}
