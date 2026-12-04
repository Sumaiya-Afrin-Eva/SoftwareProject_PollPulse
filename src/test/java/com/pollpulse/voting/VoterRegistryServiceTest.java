package com.pollpulse.voting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.pollpulse.audit.AuditService;
import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.EligibilityService;
import com.pollpulse.exception.BadRequestException;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockMakers;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class VoterRegistryServiceTest {

    private static final long ELECTION_ID = 7L;
    private static final String ADMIN_EMAIL = "admin@pollpulse.test";
    private static final LocalDateTime START = LocalDateTime.of(2030, 5, 1, 9, 0);

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private VoterRegistryRepository voterRegistryRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private ElectionRepository electionRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private UserRepository userRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private VoterUserRepository voterUserRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private EligibilityService eligibilityService;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private AuditService auditService;

    private final CsvVoterParser csvVoterParser = new CsvVoterParser();

    private VoterRegistryService voterRegistryService;
    private Election election;

    @BeforeEach
    void setUp() {
        voterRegistryService = new VoterRegistryService(
                voterRegistryRepository,
                electionRepository,
                userRepository,
                voterUserRepository,
                eligibilityService,
                csvVoterParser,
                auditService);

        User admin = newUser(1L, "Election Admin", ADMIN_EMAIL);
        election = new Election("Student Council 2030", null, START, START.plusHours(8), admin);
        when(electionRepository.findById(ELECTION_ID)).thenReturn(Optional.of(election));
        when(userRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(admin));
    }

    @Test
    void shouldSkipVoter_whenAlreadyRegistered() {
        User voter = newUser(2L, "Campus Voter", "voter@pollpulse.test");
        when(userRepository.findByEmailIgnoreCase("voter@pollpulse.test")).thenReturn(Optional.of(voter));
        when(eligibilityService.isEligible(voter, election)).thenReturn(true);
        when(voterRegistryRepository.existsByElectionIdAndUserId(ELECTION_ID, voter.getId())).thenReturn(true);

        ImportReport report = voterRegistryService.importVoters(ELECTION_ID, csv("voter@pollpulse.test"), ADMIN_EMAIL);

        assertEquals(0, report.imported());
        assertEquals(1, report.duplicates());
        assertTrue(report.notFound().isEmpty());
        verify(voterRegistryRepository, never()).save(any());
    }

    @Test
    void shouldReportEmail_whenUserDoesNotExist() {
        when(userRepository.findByEmailIgnoreCase("ghost@pollpulse.test")).thenReturn(Optional.empty());

        ImportReport report = voterRegistryService.importVoters(ELECTION_ID, csv("ghost@pollpulse.test"), ADMIN_EMAIL);

        assertEquals(List.of("ghost@pollpulse.test"), report.notFound());
        assertEquals(0, report.imported());
        assertEquals(0, report.duplicates());
        verify(voterRegistryRepository, never()).save(any());
    }

    @Test
    void shouldReportEmail_whenUserIsNotEligible() {
        User voter = newUser(3L, "Other Department", "other@pollpulse.test");
        voter.setDepartment("EEE");
        when(userRepository.findByEmailIgnoreCase("other@pollpulse.test")).thenReturn(Optional.of(voter));
        when(eligibilityService.isEligible(voter, election)).thenReturn(false);

        ImportReport report = voterRegistryService.importVoters(ELECTION_ID, csv("other@pollpulse.test"), ADMIN_EMAIL);

        assertEquals(List.of("other@pollpulse.test"), report.ineligible());
        assertEquals(0, report.imported());
        verify(voterRegistryRepository, never()).save(any());
    }

    @Test
    void shouldRejectCsv_whenHeaderIsNotEmail() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "voters.csv", "text/csv", "name\nCampus Voter\n".getBytes(StandardCharsets.UTF_8));

        assertThrows(BadRequestException.class,
                () -> voterRegistryService.importVoters(ELECTION_ID, file, ADMIN_EMAIL));

        verify(voterRegistryRepository, never()).save(any());
    }

    private static MockMultipartFile csv(String... emails) {
        StringBuilder content = new StringBuilder("email\n");
        for (String email : emails) {
            content.append(email).append('\n');
        }
        return new MockMultipartFile(
                "file", "voters.csv", "text/csv", content.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static User newUser(Long id, String name, String email) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setEmail(email);
        user.setPasswordHash("not-a-real-hash");
        user.setDepartment("CSE");
        user.setBatch("2022");
        user.setHall("North Hall");
        return user;
    }
}
