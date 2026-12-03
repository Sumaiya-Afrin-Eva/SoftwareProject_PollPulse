package com.pollpulse.voting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.time.LocalDateTime;
import java.util.List;

import com.pollpulse.election.BallotType;
import com.pollpulse.election.Election;
import org.junit.jupiter.api.Test;

class BallotFactoryTest {

    @Test
    void shouldReturnSingleChoiceBallot_whenElectionUsesSingleChoice() {
        Election election = new Election(
                "Student Council 2030", null,
                LocalDateTime.of(2030, 5, 1, 9, 0), LocalDateTime.of(2030, 5, 1, 17, 0), null);
        election.setBallotType(BallotType.SINGLE_CHOICE);
        BallotRequest request = new BallotRequest("token", List.of(new VoteChoice(1L, 2L)));

        Ballot ballot = BallotFactory.create(election, request);

        assertInstanceOf(SingleChoiceBallot.class, ballot);
        assertEquals(request.choices(), ballot.choices());
    }
}
