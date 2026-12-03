package com.pollpulse.voting;

import java.util.List;

/** The choices a voter submitted, independent of the election's counting rule. */
public interface Ballot {

    List<VoteChoice> choices();
}
