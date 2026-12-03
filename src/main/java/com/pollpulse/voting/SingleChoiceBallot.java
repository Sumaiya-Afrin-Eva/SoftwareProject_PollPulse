package com.pollpulse.voting;

import java.util.List;

/** The only ballot type supported today: one candidate per position. */
public class SingleChoiceBallot implements Ballot {

    private final List<VoteChoice> choices;

    public SingleChoiceBallot(List<VoteChoice> choices) {
        this.choices = List.copyOf(choices);
    }

    @Override
    public List<VoteChoice> choices() {
        return choices;
    }
}
