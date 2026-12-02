package com.pollpulse.election;

public record PositionResponse(
        Long id,
        Long electionId,
        String title,
        int maxWinners,
        long candidateCount) {

    public static PositionResponse from(Position position, long candidateCount) {
        return new PositionResponse(
                position.getId(),
                position.getElection().getId(),
                position.getTitle(),
                position.getMaxWinners(),
                candidateCount);
    }
}
