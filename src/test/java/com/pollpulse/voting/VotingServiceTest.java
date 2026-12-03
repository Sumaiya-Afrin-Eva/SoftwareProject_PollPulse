package com.pollpulse.voting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import com.pollpulse.audit.AuditAction;
import com.pollpulse.audit.AuditService;
import com.pollpulse.candidate.Candidate;
import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.ElectionStatus;
import com.pollpulse.election.Position;
import com.pollpulse.election.PositionRepository;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.notification.VoteCastEvent;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import com.pollpulse.voting.validation.VoteContext;
import com.pollpulse.voting.validation.VoteValidationChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockMakers;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class VotingServiceTest {

    private static final long ELECTION_ID = 50L;
    private static final long VOTER_ID = 7L;
    private static final long POSITION_A_ID = 60L;
    private static final long POSITION_B_ID = 61L;
    private static final long CANDIDATE_A_ID = 70L;
    private static final long CANDIDATE_B_ID = 71L;
    private static final String EMAIL = "voter@pollpulse.test";
    private static final String TOKEN = "raw-ballot-token";
    private static final LocalDateTime NOW = LocalDateTime.of(2030, 5, 1, 9, 0, 15, 123_000_000);

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ElectionLockRepository electionLockRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ElectionRepository electionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private UserRepository userRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private VoterRegistryRepository voterRegistryRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private PositionRepository positionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private CandidateRepository candidateRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private VoteRepository voteRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private VoteValidationChain voteValidationChain;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private AuditService auditService;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ApplicationEventPublisher eventPublisher;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private Position positionA;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private Position positionB;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private Candidate candidateA;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private Candidate candidateB;

    private VotingService votingService;
    private Election election;
    private User voter;
    private VoterRegistry registry;

    @BeforeEach
    void setUp() {
        votingService = new VotingService(
                electionLockRepository,
                electionRepository,
                userRepository,
                voterRegistryRepository,
                positionRepository,
                candidateRepository,
                voteRepository,
                voteValidationChain,
                auditService,
                eventPublisher);

        election = new Election("Student Council 2030", null, NOW, NOW.plusHours(8), null);
        election.setStatus(ElectionStatus.OPEN);

        voter = new User();
        voter.setId(VOTER_ID);
        voter.setName("Campus Voter");
        voter.setEmail(EMAIL);
        voter.setPasswordHash("not-a-real-hash");

        registry = new VoterRegistry(election, voter);
        registry.setTokenHash("stored-hash");
        registry.setTokenExpiry(NOW.plusMinutes(30));

        when(electionLockRepository.lockById(ELECTION_ID)).thenReturn(Optional.of(election));
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(voter));
        when(voterRegistryRepository.findForUpdate(ELECTION_ID, VOTER_ID))
                .thenReturn(Optional.of(registry));
    }

    @Test
    void shouldMarkVoterAndSaveOneVotePerChoice_whenBallotIsValid() {
        stubTwoChoices();
        when(voteRepository.findTopByElectionIdOrderByIdDesc(ELECTION_ID)).thenReturn(Optional.empty());

        VoteReceiptResponse receipt = votingService.castVote(EMAIL, ELECTION_ID, twoChoiceRequest(), NOW);

        assertTrue(registry.isHasVoted());
        assertNull(registry.getTokenHash());
        assertNull(registry.getTokenExpiry());
        assertEquals(10, receipt.receiptCode().length());
        assertEquals(NOW.truncatedTo(ChronoUnit.MILLIS), receipt.castAt());

        verify(voteRepository, times(2)).save(any(Vote.class));
        verify(voterRegistryRepository).save(registry);
        verify(eventPublisher).publishEvent(any(VoteCastEvent.class));

        ArgumentCaptor<String> details = ArgumentCaptor.forClass(String.class);
        verify(auditService).log(
                eq(voter), eq(AuditAction.VOTE_CAST), eq("Election"), eq(ELECTION_ID), details.capture());
        assertEquals("Ballot cast", details.getValue());
    }

    @Test
    void shouldSaveNothing_whenValidationChainRejectsTheBallot() {
        doThrow(new ConflictException("Voting is not open for this election"))
                .when(voteValidationChain).validate(any(VoteContext.class));

        assertThrows(ConflictException.class,
                () -> votingService.castVote(EMAIL, ELECTION_ID, twoChoiceRequest(), NOW));

        verify(voteRepository, never()).save(any());
        verify(voterRegistryRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void shouldLinkEachVoteHashToThePreviousHash() {
        stubTwoChoices();
        when(voteRepository.findTopByElectionIdOrderByIdDesc(ELECTION_ID)).thenReturn(Optional.empty());
        ArgumentCaptor<Vote> captor = ArgumentCaptor.forClass(Vote.class);

        votingService.castVote(EMAIL, ELECTION_ID, twoChoiceRequest(), NOW);

        verify(voteRepository, times(2)).save(captor.capture());
        List<Vote> votes = captor.getAllValues();
        String genesis = "GENESIS-" + ELECTION_ID;
        LocalDateTime castAt = NOW.truncatedTo(ChronoUnit.MILLIS);

        assertEquals(genesis, votes.get(0).getPreviousHash());
        assertEquals(
                VoteHashService.compute(genesis, ELECTION_ID, POSITION_A_ID, CANDIDATE_A_ID, castAt),
                votes.get(0).getVoteHash());
        assertEquals(votes.get(0).getVoteHash(), votes.get(1).getPreviousHash());
        assertEquals(
                VoteHashService.compute(
                        votes.get(0).getVoteHash(), ELECTION_ID, POSITION_B_ID, CANDIDATE_B_ID, castAt),
                votes.get(1).getVoteHash());
    }

    private void stubTwoChoices() {
        when(positionA.getId()).thenReturn(POSITION_A_ID);
        when(positionB.getId()).thenReturn(POSITION_B_ID);
        when(positionRepository.findById(POSITION_A_ID)).thenReturn(Optional.of(positionA));
        when(positionRepository.findById(POSITION_B_ID)).thenReturn(Optional.of(positionB));
        when(candidateA.getId()).thenReturn(CANDIDATE_A_ID);
        when(candidateB.getId()).thenReturn(CANDIDATE_B_ID);
        when(candidateRepository.findById(CANDIDATE_A_ID)).thenReturn(Optional.of(candidateA));
        when(candidateRepository.findById(CANDIDATE_B_ID)).thenReturn(Optional.of(candidateB));
    }

    private static BallotRequest twoChoiceRequest() {
        return new BallotRequest(TOKEN, List.of(
                new VoteChoice(POSITION_A_ID, CANDIDATE_A_ID),
                new VoteChoice(POSITION_B_ID, CANDIDATE_B_ID)));
    }
}
