package com.pollpulse.election;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import com.pollpulse.audit.AuditAction;
import com.pollpulse.audit.AuditService;
import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockMakers;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ElectionAuditTest {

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
    void shouldLogElectionCreatedOnce_whenElectionIsCreated() {
        User creator = new User();
        creator.setId(4L);
        creator.setName("Election Commissioner");
        creator.setEmail(EMAIL);
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(creator));
        when(electionRepository.save(any(Election.class))).thenAnswer(invocation -> {
            Election election = invocation.getArgument(0);
            ReflectionTestUtils.setField(election, "id", 21L);
            return election;
        });
        LocalDateTime start = NOW.plusDays(1);

        electionService.create(EMAIL,
                new ElectionRequest("Student Council", null, start, start.plusHours(8), null, null, null, null),
                NOW);

        verify(auditService, times(1)).log(
                eq(creator), eq(AuditAction.ELECTION_CREATED), eq("Election"), eq(21L), anyString());
        verifyNoMoreInteractions(auditService);
    }
}
