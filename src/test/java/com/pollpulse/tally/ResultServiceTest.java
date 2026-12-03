package com.pollpulse.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.util.List;

import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.PositionRepository;
import com.pollpulse.voting.VoteRepository;
import com.pollpulse.voting.VoterRegistryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockMakers;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ResultServiceTest {

    private static final long ELECTION_ID = 5L;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ElectionRepository electionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private PositionRepository positionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private CandidateRepository candidateRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private VoteRepository voteRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private VoterRegistryRepository voterRegistryRepository;

    @Test
    void shouldComputeTurnoutPercentage_whenRegisteredAndVotedCountsDiffer() {
        ResultService resultService = new ResultService(
                electionRepository,
                positionRepository,
                candidateRepository,
                voteRepository,
                voterRegistryRepository);
        when(electionRepository.existsById(ELECTION_ID)).thenReturn(true);
        when(voterRegistryRepository.countByElectionId(ELECTION_ID)).thenReturn(8L);
        when(voterRegistryRepository.countByElectionIdAndHasVotedTrue(ELECTION_ID)).thenReturn(5L);
        when(voterRegistryRepository.countTurnoutByDepartment(ELECTION_ID)).thenReturn(List.of());
        when(voterRegistryRepository.countTurnoutByBatch(ELECTION_ID)).thenReturn(List.of());

        TurnoutResponse turnout = resultService.turnout(ELECTION_ID);

        assertEquals(8, turnout.registered());
        assertEquals(5, turnout.voted());
        assertEquals(62.5, turnout.percentage());
    }
}
