package com.pollpulse.voting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import com.pollpulse.audit.AuditService;
import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.ElectionStatus;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockMakers;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BallotTokenServiceTest {

    private static final long ELECTION_ID = 11L;
    private static final long VOTER_ID = 5L;
    private static final String EMAIL = "voter@pollpulse.test";
    private static final LocalDateTime NOW = LocalDateTime.of(2030, 5, 1, 9, 0);

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ElectionRepository electionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private UserRepository userRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private VoterRegistryRepository voterRegistryRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private AuditService auditService;

    private final TokenService tokenService = new TokenService();

    private BallotTokenService ballotTokenService;
    private VoterRegistry registry;

    @BeforeEach
    void setUp() {
        ballotTokenService = new BallotTokenService(
                electionRepository, userRepository, voterRegistryRepository, tokenService, auditService);

        User voter = new User();
        voter.setId(VOTER_ID);
        voter.setName("Campus Voter");
        voter.setEmail(EMAIL);
        voter.setPasswordHash("not-a-real-hash");

        Election election = new Election("Student Council 2030", null, NOW, NOW.plusHours(8), voter);
        election.setStatus(ElectionStatus.OPEN);
        registry = new VoterRegistry(election, voter);

        when(electionRepository.findById(ELECTION_ID)).thenReturn(Optional.of(election));
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(voter));
        when(voterRegistryRepository.findByElectionIdAndUserId(ELECTION_ID, VOTER_ID))
                .thenReturn(Optional.of(registry));
    }

    @Test
    void shouldInvalidateThePreviousToken_whenANewOneIsIssued() {
        BallotTokenResponse first = ballotTokenService.issueToken(ELECTION_ID, EMAIL, NOW);
        assertTrue(tokenService.matches(first.token(), registry.getTokenHash()));

        BallotTokenResponse second = ballotTokenService.issueToken(ELECTION_ID, EMAIL, NOW.plusMinutes(5));

        assertFalse(tokenService.matches(first.token(), registry.getTokenHash()),
                "the old token must stop working as soon as a new one is issued");
        assertTrue(tokenService.matches(second.token(), registry.getTokenHash()));
        assertEquals(NOW.plusMinutes(5).plusMinutes(30), second.expiresAt());
        assertEquals(second.expiresAt(), registry.getTokenExpiry());
    }
}
