package com.pollpulse.voting;

import com.pollpulse.election.BallotType;
import com.pollpulse.election.Election;
import com.pollpulse.exception.BadRequestException;

/**
 * Turns a request into the ballot type the election asks for.
 *
 * <p>Keeping construction in one place means a new counting rule is one new branch
 * here, not a change spread through the vote facade.
 */
public final class BallotFactory {

    private BallotFactory() {
    }

    public static Ballot create(Election election, BallotRequest request) {
        return switch (election.getBallotType()) {
            case SINGLE_CHOICE -> new SingleChoiceBallot(request.choices());
            case RANKED -> throw new BadRequestException("Ranked ballots are not supported yet");
        };
    }
}
