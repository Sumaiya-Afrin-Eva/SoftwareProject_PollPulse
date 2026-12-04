package com.pollpulse.voting.validation;

import com.pollpulse.exception.ForbiddenOperationException;

/** Only a user who appears in the election's voter registry may vote. */
public class VoterRegisteredHandler extends VoteValidationHandler {

    @Override
    protected void check(VoteContext context) {
        if (context.registry() == null) {
            throw new ForbiddenOperationException("You are not registered to vote in this election");
        }
    }
}
