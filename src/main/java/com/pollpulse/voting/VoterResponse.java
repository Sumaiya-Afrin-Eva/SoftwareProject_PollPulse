package com.pollpulse.voting;

/**
 * A registered voter as shown to administrators. It deliberately carries no
 * information about how the voter voted.
 */
public record VoterResponse(
        Long userId,
        String name,
        String email,
        String department,
        String batch,
        String hall,
        boolean hasVoted) {

    static VoterResponse from(VoterRegistry registry) {
        var user = registry.getUser();
        return new VoterResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getDepartment(),
                user.getBatch(),
                user.getHall(),
                registry.isHasVoted());
    }
}
