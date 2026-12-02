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
import com.pollpulse.exception.BadRequestException;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockMakers;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ElectionServiceTest {

    private static final String EMAIL = "commissioner@pollpulse.test";
    private static final LocalDateTime NOW = LocalDateTime.of(2030, 1, 1, 12, 0);

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ElectionRepository electionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private PositionRepository positionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private CandidateRepository candidateRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private UserRepository userRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private AuditService auditService;

    private ElectionService electionService;

    @BeforeEach
    void setUp() {
        electionService = new ElectionService(
                electionRepository, positionRepository, candidateRepository, userRepository, auditService);
    }

    @Test
    void shouldRejectElection_whenEndTimeIsBeforeStartTime() {
        LocalDateTime start = NOW.plusDays(2);
        ElectionRequest request = request("Student Council", start, start.minusHours(1));

        BadRequestException exception = assertThrows(BadRequestException.class,
                () -> electionService.create(EMAIL, request, NOW));

        assertEquals("End time must be after start time", exception.getMessage());
        verify(electionRepository, never()).save(any());
    }

    @Test
    void shouldThrowConflict_whenUpdatingNonDraftElection() {
        LocalDateTime start = NOW.plusDays(2);
        Election scheduled = new Election("Student Council", null, start, start.plusHours(8), null);
        scheduled.setStatus(ElectionStatus.SCHEDULED);
        when(electionRepository.findById(5L)).thenReturn(Optional.of(scheduled));

        assertThrows(ConflictException.class, () -> electionService.update(
                5L, request("Renamed Council", start, start.plusHours(8)), EMAIL, NOW));

        assertEquals("Student Council", scheduled.getTitle());
    }

    private static ElectionRequest request(String title, LocalDateTime start, LocalDateTime end) {
        return new ElectionRequest(title, null, start, end, null, null, null, null);
    }
}
