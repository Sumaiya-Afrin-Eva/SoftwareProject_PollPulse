package com.pollpulse.voting;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import com.pollpulse.audit.AuditAction;
import com.pollpulse.audit.AuditService;
import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.state.ElectionStateFactory;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.exception.ForbiddenOperationException;
import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issues a fresh, single-use ballot token to an eligible voter.
 *
 * <p>The raw token is returned once and never stored. Requesting a new token
 * overwrites the old hash, which invalidates the previous token immediately.
 */
@Service
public class BallotTokenService {

    private static final int VALIDITY_MINUTES = 30;
    private static final String ENTITY_TYPE = "Election";

    private final ElectionRepository electionRepository;
    private final UserRepository userRepository;
    private final VoterRegistryRepository voterRegistryRepository;
    private final TokenService tokenService;
    private final AuditService auditService;

    public BallotTokenService(
            ElectionRepository electionRepository,
            UserRepository userRepository,
            VoterRegistryRepository voterRegistryRepository,
            TokenService tokenService,
            AuditService auditService) {
        this.electionRepository = electionRepository;
        this.userRepository = userRepository;
        this.voterRegistryRepository = voterRegistryRepository;
        this.tokenService = tokenService;
        this.auditService = auditService;
    }

    @Transactional
    public BallotTokenResponse issueToken(Long electionId, String email, LocalDateTime now) {
        Election election = electionRepository.findById(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found"));
        if (!ElectionStateFactory.forStatus(election.getStatus()).canVote()) {
            throw new ConflictException("Voting is not open for this election");
        }

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        VoterRegistry registry = voterRegistryRepository
                .findByElectionIdAndUserId(electionId, user.getId())
                .orElseThrow(() -> new ForbiddenOperationException(
                        "You are not registered to vote in this election"));
        if (registry.isHasVoted()) {
            throw new ConflictException("You have already voted in this election");
        }

        String rawToken = tokenService.generateRawToken();
        LocalDateTime expiresAt = now.plusMinutes(VALIDITY_MINUTES).truncatedTo(ChronoUnit.MILLIS);

        // Overwriting the hash is what invalidates any previously issued token.
        registry.setTokenHash(tokenService.hash(rawToken));
        registry.setTokenExpiry(expiresAt);
        voterRegistryRepository.save(registry);

        auditService.log(user, AuditAction.BALLOT_TOKEN_ISSUED, ENTITY_TYPE, electionId,
                "Issued one-time ballot token expiring at " + expiresAt);
        return new BallotTokenResponse(rawToken, expiresAt);
    }
}
