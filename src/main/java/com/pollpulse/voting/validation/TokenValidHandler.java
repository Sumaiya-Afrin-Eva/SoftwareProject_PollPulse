package com.pollpulse.voting.validation;

import com.pollpulse.exception.ForbiddenOperationException;
import com.pollpulse.voting.TokenService;

/** The presented token must be the issued one and still inside its 30-minute window. */
public class TokenValidHandler extends VoteValidationHandler {

    private final TokenService tokenService;

    public TokenValidHandler(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void check(VoteContext context) {
        if (!tokenService.isValid(context.registry(), context.rawToken(), context.now())) {
            throw new ForbiddenOperationException("Ballot token is invalid or expired");
        }
    }
}
