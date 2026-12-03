package com.pollpulse.voting.validation;

import com.pollpulse.election.state.ElectionStateFactory;
import com.pollpulse.exception.ConflictException;

/** A vote may only be cast while the election's state allows voting. */
public class ElectionOpenHandler extends VoteValidationHandler {

    @Override
    protected void check(VoteContext context) {
        if (!ElectionStateFactory.forStatus(context.election().getStatus()).canVote()) {
            throw new ConflictException("Voting is not open for this election");
        }
    }
}
