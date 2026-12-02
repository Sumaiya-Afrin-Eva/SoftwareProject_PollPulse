package com.pollpulse.candidate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import com.pollpulse.audit.AuditService;
import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.ElectionStatus;
import com.pollpulse.election.EligibilityService;
import com.pollpulse.election.Position;
import com.pollpulse.election.PositionRepository;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.exception.ForbiddenOperationException;
import com.pollpulse.user.RoleRepository;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockMakers;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class CandidateServiceTest {

    private static final String OWNER_EMAIL = "owner@pollpulse.test";
    private static final String OTHER_EMAIL = "other@pollpulse.test";
    private static final LocalDateTime START = LocalDateTime.of(2030, 1, 10, 9, 0);

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private CandidateRepository candidateRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private PositionRepository positionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private UserRepository userRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private RoleRepository roleRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ElectionRepository electionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ApplicationEventPublisher eventPublisher;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private AuditService auditService;

    private CandidateService candidateService;
    private User owner;
    private User other;

    @BeforeEach
    void setUp() {
        candidateService = new CandidateService(
                candidateRepository, positionRepository, electionRepository, userRepository, roleRepository,
                new EligibilityService(), eventPublisher, auditService);
        owner = newUser(1L, OWNER_EMAIL);
        other = newUser(2L, OTHER_EMAIL);
    }

    @Test
    void shouldRejectSecondCandidacy_whenUserAlreadyRunsInSameElection() {
        Position position = position(10L, election(3L, ElectionStatus.SCHEDULED));
        when(userRepository.findByEmailIgnoreCase(OWNER_EMAIL)).thenReturn(Optional.of(owner));
        when(positionRepository.findById(10L)).thenReturn(Optional.of(position));
        when(candidateRepository.existsByUserIdAndPositionElectionId(1L, 3L)).thenReturn(true);

        ConflictException exception = assertThrows(ConflictException.class,
                () -> candidateService.apply(OWNER_EMAIL, new CandidateRequest(10L, "Second attempt")));

        assertEquals("You are already a candidate in this election", exception.getMessage());
        verify(candidateRepository, never()).save(any());
    }

    @Test
    void shouldRejectEdit_whenUserIsNotOwner() {
        Candidate candidate = new Candidate(owner, position(10L, election(3L, ElectionStatus.SCHEDULED)), "Original");
        when(userRepository.findByEmailIgnoreCase(OTHER_EMAIL)).thenReturn(Optional.of(other));
        when(candidateRepository.findById(5L)).thenReturn(Optional.of(candidate));

        assertThrows(ForbiddenOperationException.class,
                () -> candidateService.update(OTHER_EMAIL, 5L, new CandidateUpdateRequest("Changed by someone else")));

        assertEquals("Original", candidate.getManifesto());
    }

    @Test
    void shouldRejectNomination_whenElectionIsOpen() {
        Position position = position(10L, election(3L, ElectionStatus.OPEN));
        when(userRepository.findByEmailIgnoreCase(OWNER_EMAIL)).thenReturn(Optional.of(owner));
        when(positionRepository.findById(10L)).thenReturn(Optional.of(position));

        ConflictException exception = assertThrows(ConflictException.class,
                () -> candidateService.apply(OWNER_EMAIL, new CandidateRequest(10L, "Too late")));

        assertEquals("Nominations are closed for this election", exception.getMessage());
        verify(candidateRepository, never()).save(any());
    }

    private static Election election(Long id, ElectionStatus status) {
        Election election = new Election("Council " + id, null, START, START.plusHours(8), null);
        ReflectionTestUtils.setField(election, "id", id);
        election.setStatus(status);
        return election;
    }

    private static Position position(Long id, Election election) {
        Position position = new Position(election, "President", 1);
        ReflectionTestUtils.setField(position, "id", id);
        return position;
    }

    private static User newUser(Long id, String email) {
        User user = new User();
        user.setId(id);
        user.setName("User " + id);
        user.setEmail(email);
        return user;
    }
}
