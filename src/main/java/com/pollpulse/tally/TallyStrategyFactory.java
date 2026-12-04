package com.pollpulse.tally;

import com.pollpulse.election.BallotType;
import com.pollpulse.exception.BadRequestException;

/**
 * Chooses the counting rule for an election's ballot type.
 *
 * <p>Because the choice lives here, adding a new ballot type only adds a branch
 * (and a strategy) without touching {@link ResultService}.
 */
public final class TallyStrategyFactory {

    private static final TallyStrategy FIRST_PAST_THE_POST = new FirstPastThePostStrategy();

    private TallyStrategyFactory() {
    }

    public static TallyStrategy forBallotType(BallotType ballotType) {
        return switch (ballotType) {
            case SINGLE_CHOICE -> FIRST_PAST_THE_POST;
            case RANKED -> throw new BadRequestException("Ranked choice is not supported yet");
        };
    }
}
