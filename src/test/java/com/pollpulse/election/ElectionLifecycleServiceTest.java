package com.pollpulse.election;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.pollpulse.audit.AuditAction;
import com.pollpulse.audit.AuditService;
import com.pollpulse.notification.ElectionStatusChangedEvent;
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
import org.springframework.transaction.support.TransactionOperations;

@ExtendWith(MockitoExtension.class)
class ElectionLifecycleServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2030, 1, 10, 9, 0);

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ElectionRepository electionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private PositionRepository positionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ApplicationEventPublisher eventPublisher;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private UserRepository userRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private AuditService auditService;

    private ElectionLifecycleService electionLifecycleService;

    @BeforeEach
    void setUp() {
        electionLifecycleService = new ElectionLifecycleService(
                electionRepository,
                positionRepository,
                userRepository,
                List.of(),
                eventPublisher,
                TransactionOperations.withoutTransaction(),
                auditService);
    }

    @Test
    void shouldPublishStatusChangedEvent_whenStatusChanges() {
        Election draft = election(1L, ElectionStatus.DRAFT);
        User commissioner = new User();
        commissioner.setId(9L);
        when(electionRepository.findById(1L)).thenReturn(Optional.of(draft));
        when(positionRepository.countByElectionId(1L)).thenReturn(2L);
        when(userRepository.findByEmailIgnoreCase("commissioner@pollpulse.test")).thenReturn(Optional.of(commissioner));

        electionLifecycleService.changeStatus(1L, ElectionStatus.SCHEDULED, "commissioner@pollpulse.test");

        assertEquals(ElectionStatus.SCHEDULED, draft.getStatus());
        verify(electionRepository).save(draft);
        verify(auditService).log(commissioner, AuditAction.ELECTION_STATUS_CHANGED, "Election", 1L,
                "DRAFT -> SCHEDULED");
        verify(eventPublisher).publishEvent(
                new ElectionStatusChangedEvent(1L, ElectionStatus.DRAFT, ElectionStatus.SCHEDULED));
    }

    @Test
    void shouldOpenAndCloseDueElections_whenAdvancingAtFixedTime() {
        Election dueToOpen = election(1L, ElectionStatus.SCHEDULED);
        Election dueToClose = election(2L, ElectionStatus.OPEN);
        when(electionRepository.findByStatusAndStartTimeLessThanEqual(ElectionStatus.SCHEDULED, NOW))
                .thenReturn(List.of(dueToOpen));
        when(electionRepository.findByStatusAndEndTimeLessThanEqual(ElectionStatus.OPEN, NOW))
                .thenReturn(List.of(dueToClose));
        when(electionRepository.findById(1L)).thenReturn(Optional.of(dueToOpen));
        when(electionRepository.findById(2L)).thenReturn(Optional.of(dueToClose));

        electionLifecycleService.advanceElections(NOW);

        assertEquals(ElectionStatus.OPEN, dueToOpen.getStatus());
        assertEquals(ElectionStatus.CLOSED, dueToClose.getStatus());
        verify(eventPublisher).publishEvent(
                new ElectionStatusChangedEvent(1L, ElectionStatus.SCHEDULED, ElectionStatus.OPEN));
        verify(eventPublisher).publishEvent(
                new ElectionStatusChangedEvent(2L, ElectionStatus.OPEN, ElectionStatus.CLOSED));
    }

    private static Election election(Long id, ElectionStatus status) {
        Election election = new Election("Council " + id, null, NOW.minusHours(1), NOW.plusHours(1), null);
        ReflectionTestUtils.setField(election, "id", id);
        election.setStatus(status);
        return election;
    }
}
