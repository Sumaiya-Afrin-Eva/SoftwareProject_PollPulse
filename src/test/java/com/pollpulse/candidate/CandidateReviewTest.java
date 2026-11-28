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
import com.pollpulse.exception.BadRequestException;
import com.pollpulse.exception.ConflictException;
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

@ExtendWith(MockitoExtension.class)
class CandidateReviewTest {

    private static final String COMMISSIONER_EMAIL = "commissioner@pollpulse.test";
    private static final LocalDateTime START = LocalDateTime.of(2030, 1, 10, 9, 0);

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private CandidateRepository candidateRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private PositionRepository positionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ElectionRepository electionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private UserRepository userRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private RoleRepository roleRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ApplicationEventPublisher eventPublisher;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private AuditService auditService;

    private CandidateService candidateService;

    @BeforeEach
    void setUp() {
        candidateService = new CandidateService(
                candidateRepository, positionRepository, electionRepository, userRepository, roleRepository,
                new EligibilityService(), eventPublisher, auditService);
    }

    @Test
    void shouldRejectRejection_whenRemarksAreMissing() {
        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> candidateService.review(COMMISSIONER_EMAIL, 5L,
                        new ReviewRequest(CandidateStatus.REJECTED, "   ")));

        assertEquals("Remarks are required when rejecting a candidate", exception.getMessage());
        verify(candidateRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void shouldRejectReview_whenCandidateIsNotPending() {
        Candidate approved = candidate();
        approved.setStatus(CandidateStatus.APPROVED);
        when(candidateRepository.findById(5L)).thenReturn(Optional.of(approved));

        assertThrows(ConflictException.class, () -> candidateService.review(COMMISSIONER_EMAIL, 5L,
                new ReviewRequest(CandidateStatus.REJECTED, "Changed our mind")));

        assertEquals(CandidateStatus.APPROVED, approved.getStatus());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    private static Candidate candidate() {
        User user = new User();
        user.setId(1L);
        user.setName("Campus Student");
        Election election = new Election("Council", null, START, START.plusHours(8), null);
        election.setStatus(ElectionStatus.SCHEDULED);
        return new Candidate(user, new Position(election, "President", 1), "Better study rooms");
    }
}
