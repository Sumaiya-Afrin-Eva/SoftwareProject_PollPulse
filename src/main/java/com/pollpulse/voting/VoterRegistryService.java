package com.pollpulse.voting;

import java.util.ArrayList;
import java.util.List;

import com.pollpulse.audit.AuditAction;
import com.pollpulse.audit.AuditService;
import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.ElectionStatus;
import com.pollpulse.election.EligibilityService;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.exception.PageResponse;
import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.user.RoleName;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Decides who may vote in an election and keeps the voter registry.
 *
 * <p>The registry only links a user to an election. No row here ever names a
 * candidate, which keeps the {@link Vote} table anonymous.
 */
@Service
public class VoterRegistryService {

    private static final String ENTITY_TYPE = "Election";

    private final VoterRegistryRepository voterRegistryRepository;
    private final ElectionRepository electionRepository;
    private final UserRepository userRepository;
    private final VoterUserRepository voterUserRepository;
    private final EligibilityService eligibilityService;
    private final CsvVoterParser csvVoterParser;
    private final AuditService auditService;

    public VoterRegistryService(
            VoterRegistryRepository voterRegistryRepository,
            ElectionRepository electionRepository,
            UserRepository userRepository,
            VoterUserRepository voterUserRepository,
            EligibilityService eligibilityService,
            CsvVoterParser csvVoterParser,
            AuditService auditService) {
        this.voterRegistryRepository = voterRegistryRepository;
        this.electionRepository = electionRepository;
        this.userRepository = userRepository;
        this.voterUserRepository = voterUserRepository;
        this.eligibilityService = eligibilityService;
        this.csvVoterParser = csvVoterParser;
        this.auditService = auditService;
    }

    /** Registers every eligible email from the uploaded CSV. */
    @Transactional
    public ImportReport importVoters(Long electionId, MultipartFile file, String actorEmail) {
        Election election = findElection(electionId);
        ensureRegistrationOpen(election);
        User actor = findUser(actorEmail);
        List<String> emails = csvVoterParser.parse(file);

        List<String> notFound = new ArrayList<>();
        List<String> ineligible = new ArrayList<>();
        int imported = 0;
        int duplicates = 0;

        for (String email : emails) {
            User voter = userRepository.findByEmailIgnoreCase(email).orElse(null);
            if (voter == null || !voter.isEnabled()) {
                notFound.add(email);
                continue;
            }
            if (!eligibilityService.isEligible(voter, election)) {
                ineligible.add(email);
                continue;
            }
            if (voterRegistryRepository.existsByElectionIdAndUserId(electionId, voter.getId())) {
                duplicates++;
                continue;
            }
            voterRegistryRepository.save(new VoterRegistry(election, voter));
            imported++;
        }

        auditService.log(actor, AuditAction.VOTER_IMPORTED, ENTITY_TYPE, electionId,
                "Imported " + imported + " voters, skipped " + duplicates + " duplicates, "
                        + notFound.size() + " not found, " + ineligible.size() + " ineligible");
        return new ImportReport(imported, duplicates, notFound, ineligible);
    }

    /** Registers every enabled, eligible user holding ROLE_VOTER. */
    @Transactional
    public ImportReport autoRegister(Long electionId, String actorEmail) {
        Election election = findElection(electionId);
        ensureRegistrationOpen(election);
        User actor = findUser(actorEmail);

        List<String> ineligible = new ArrayList<>();
        int imported = 0;
        int duplicates = 0;

        for (User voter : voterUserRepository.findEnabledByRole(RoleName.ROLE_VOTER)) {
            if (!eligibilityService.isEligible(voter, election)) {
                ineligible.add(voter.getEmail());
                continue;
            }
            if (voterRegistryRepository.existsByElectionIdAndUserId(electionId, voter.getId())) {
                duplicates++;
                continue;
            }
            voterRegistryRepository.save(new VoterRegistry(election, voter));
            imported++;
        }

        auditService.log(actor, AuditAction.VOTER_AUTO_REGISTERED, ENTITY_TYPE, electionId,
                "Auto-registered " + imported + " voters, skipped " + duplicates + " duplicates, "
                        + ineligible.size() + " ineligible");
        return new ImportReport(imported, duplicates, List.of(), ineligible);
    }

    @Transactional(readOnly = true)
    public PageResponse<VoterResponse> list(Long electionId, Pageable pageable) {
        findElection(electionId);
        Page<VoterRegistry> page = voterRegistryRepository.findByElectionId(electionId, pageable);
        return PageResponse.from(page.map(VoterResponse::from));
    }

    @Transactional(readOnly = true)
    public MyRegistrationResponse myRegistration(Long electionId, String email) {
        findElection(electionId);
        return userRepository.findByEmailIgnoreCase(email)
                .map(user -> new MyRegistrationResponse(
                        voterRegistryRepository.existsByElectionIdAndUserId(electionId, user.getId())))
                .orElseGet(() -> new MyRegistrationResponse(false));
    }

    private Election findElection(Long electionId) {
        return electionRepository.findById(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found"));
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private static void ensureRegistrationOpen(Election election) {
        if (election.getStatus() != ElectionStatus.DRAFT
                && election.getStatus() != ElectionStatus.SCHEDULED) {
            throw new ConflictException(
                    "Voters can only be registered while the election is draft or scheduled");
        }
    }
}
