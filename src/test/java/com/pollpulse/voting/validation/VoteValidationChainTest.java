package com.pollpulse.voting.validation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.pollpulse.candidate.Candidate;
import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.candidate.CandidateStatus;
import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionStatus;
import com.pollpulse.election.Position;
import com.pollpulse.election.PositionRepository;
import com.pollpulse.exception.BadRequestException;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.exception.ForbiddenOperationException;
import com.pollpulse.user.User;
import com.pollpulse.voting.TokenService;
import com.pollpulse.voting.VoteChoice;
import com.pollpulse.voting.VoterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockMakers;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VoteValidationChainTest {

    private static final long ELECTION_ID = 20L;
    private static final long POSITION_ID = 30L;
    private static final long OTHER_POSITION_ID = 31L;
    private static final long CANDIDATE_ID = 40L;
    private static final String TOKEN = "raw-ballot-token";
    private static final LocalDateTime NOW = LocalDateTime.of(2030, 5, 1, 9, 0);

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private PositionRepository positionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private CandidateRepository candidateRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private TokenService tokenService;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private Election election;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private Position position;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private Position otherPosition;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private Candidate candidate;

    private User voter;
    private VoterRegistry registry;
    private VoteValidationChain chain;

    @BeforeEach
    void setUp() {
        chain = new VoteValidationChain(positionRepository, candidateRepository, tokenService);

        voter = new User();
        voter.setId(1L);
        voter.setName("Campus Voter");
        voter.setEmail("voter@pollpulse.test");
        voter.setPasswordHash("not-a-real-hash");
        registry = new VoterRegistry(election, voter);
    }

    @Test
    void shouldReject_whenElectionIsNotOpen() {
        when(election.getStatus()).thenReturn(ElectionStatus.CLOSED);

        ConflictException exception = assertThrows(ConflictException.class,
                () -> chain.validate(context(List.of(choice()))));

        assertEquals("Voting is not open for this election", exception.getMessage());
    }

    @Test
    void shouldReject_whenVoterIsNotRegistered() {
        when(election.getStatus()).thenReturn(ElectionStatus.OPEN);

        ForbiddenOperationException exception = assertThrows(ForbiddenOperationException.class,
                () -> chain.validate(new VoteContext(
                        election, voter, null, List.of(choice()), TOKEN, NOW)));

        assertEquals("You are not registered to vote in this election", exception.getMessage());
    }

    @Test
    void shouldReject_whenVoterHasAlreadyVoted() {
        when(election.getStatus()).thenReturn(ElectionStatus.OPEN);
        registry.setHasVoted(true);

        ConflictException exception = assertThrows(ConflictException.class,
                () -> chain.validate(context(List.of(choice()))));

        assertEquals("You have already voted in this election", exception.getMessage());
    }

    @Test
    void shouldReject_whenTokenIsInvalidOrExpired() {
        when(election.getStatus()).thenReturn(ElectionStatus.OPEN);
        when(tokenService.isValid(registry, TOKEN, NOW)).thenReturn(false);

        ForbiddenOperationException exception = assertThrows(ForbiddenOperationException.class,
                () -> chain.validate(context(List.of(choice()))));

        assertEquals("Ballot token is invalid or expired", exception.getMessage());
    }

    @Test
    void shouldRejectCandidate_whenNotApprovedOrFromAnotherPosition() {
        openElectionWithValidToken();
        stubPositionInElection();

        when(candidateRepository.findById(CANDIDATE_ID)).thenReturn(Optional.of(candidate));
        when(candidate.getPosition()).thenReturn(otherPosition, position);
        when(candidate.getStatus()).thenReturn(CandidateStatus.PENDING);
        when(otherPosition.getId()).thenReturn(OTHER_POSITION_ID);

        // The candidate stands for a different position than the one chosen.
        assertThrows(BadRequestException.class,
                () -> chain.validate(context(List.of(choice()))));

        // The candidate stands for the chosen position but is not approved.
        assertThrows(BadRequestException.class,
                () -> chain.validate(context(List.of(choice()))));
    }

    @Test
    void shouldReject_whenTheSamePositionAppearsTwice() {
        openElectionWithValidToken();
        stubPositionInElection();
        stubApprovedCandidate();

        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> chain.validate(context(List.of(choice(), choice()))));

        assertEquals("A ballot may vote for each position only once", exception.getMessage());
    }

    @Test
    void shouldPass_whenEveryRuleHolds() {
        openElectionWithValidToken();
        stubPositionInElection();
        stubApprovedCandidate();

        assertDoesNotThrow(() -> chain.validate(context(List.of(choice()))));
    }

    private void openElectionWithValidToken() {
        when(election.getStatus()).thenReturn(ElectionStatus.OPEN);
        when(tokenService.isValid(registry, TOKEN, NOW)).thenReturn(true);
    }

    private void stubPositionInElection() {
        when(election.getId()).thenReturn(ELECTION_ID);
        when(position.getId()).thenReturn(POSITION_ID);
        when(position.getElection()).thenReturn(election);
        when(positionRepository.findById(POSITION_ID)).thenReturn(Optional.of(position));
    }

    private void stubApprovedCandidate() {
        when(candidateRepository.findById(CANDIDATE_ID)).thenReturn(Optional.of(candidate));
        when(candidate.getPosition()).thenReturn(position);
        when(candidate.getStatus()).thenReturn(CandidateStatus.APPROVED);
    }

    private VoteContext context(List<VoteChoice> choices) {
        return new VoteContext(election, voter, registry, choices, TOKEN, NOW);
    }

    private static VoteChoice choice() {
        return new VoteChoice(POSITION_ID, CANDIDATE_ID);
    }
}
