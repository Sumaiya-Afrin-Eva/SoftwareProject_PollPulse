package com.pollpulse.voting.validation;

import com.pollpulse.exception.ConflictException;

/** A voter gets exactly one ballot, so an already-used registry row is rejected. */
public class AlreadyVotedHandler extends VoteValidationHandler {

    @Override
    protected void check(VoteContext context) {
        if (context.registry().isHasVoted()) {
            throw new ConflictException("You have already voted in this election");
        }
    }
}
