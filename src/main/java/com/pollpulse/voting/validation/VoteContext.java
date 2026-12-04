package com.pollpulse.voting.validation;

import java.time.LocalDateTime;
import java.util.List;

import com.pollpulse.election.Election;
import com.pollpulse.user.User;
import com.pollpulse.voting.VoteChoice;
import com.pollpulse.voting.VoterRegistry;

/**
 * Everything one validation pass needs. The registry is allowed to be null so the
 * "not registered" rule can report it; every other handler runs only after that rule
 * has passed.
 */
public record VoteContext(
        Election election,
        User user,
        VoterRegistry registry,
        List<VoteChoice> choices,
        String rawToken,
        LocalDateTime now) {
}
