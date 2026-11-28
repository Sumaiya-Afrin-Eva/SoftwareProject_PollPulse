package com.pollpulse.election;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import com.pollpulse.audit.AuditService;
import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockMakers;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PositionServiceTest {

    private static final String EMAIL = "commissioner@pollpulse.test";
    private static final LocalDateTime START = LocalDateTime.of(2030, 1, 10, 9, 0);

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private PositionRepository positionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ElectionRepository electionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private CandidateRepository candidateRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private UserRepository userRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private AuditService auditService;

    private PositionService positionService;

    @BeforeEach
    void setUp() {
        positionService = new PositionService(
                positionRepository, electionRepository, candidateRepository, userRepository, auditService);
    }

    @Test
    void shouldRejectPosition_whenTitleIsDuplicatedInSameElection() {
        when(electionRepository.findById(1L)).thenReturn(Optional.of(election(1L, ElectionStatus.DRAFT)));
        when(positionRepository.existsByElectionIdAndTitleIgnoreCase(1L, "President")).thenReturn(true);

        assertThrows(ConflictException.class,
                () -> positionService.create(1L, new PositionRequest("  President ", 1), EMAIL));
        verify(positionRepository, never()).save(any());
    }

    @Test
    void shouldRejectChange_whenElectionIsNoLongerDraft() {
        Position position = new Position(election(2L, ElectionStatus.SCHEDULED), "Treasurer", 1);
        when(positionRepository.findById(7L)).thenReturn(Optional.of(position));

        assertThrows(ConflictException.class,
                () -> positionService.update(7L, new PositionRequest("Finance Secretary", 2), EMAIL));
        assertEquals("Treasurer", position.getTitle());
        assertEquals(1, position.getMaxWinners());
    }

    private static Election election(Long id, ElectionStatus status) {
        Election election = new Election("Council " + id, null, START, START.plusHours(8), null);
        ReflectionTestUtils.setField(election, "id", id);
        election.setStatus(status);
        return election;
    }
}
