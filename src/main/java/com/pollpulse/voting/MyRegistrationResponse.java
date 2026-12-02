package com.pollpulse.voting;

/** Whether the signed-in user is registered to vote in one election. */
public record MyRegistrationResponse(boolean registered) {
}
