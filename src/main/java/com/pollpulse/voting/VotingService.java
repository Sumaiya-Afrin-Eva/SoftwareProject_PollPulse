package com.pollpulse.voting;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import com.pollpulse.audit.AuditAction;
import com.pollpulse.audit.AuditService;
import com.pollpulse.candidate.Candidate;
import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.candidate.CandidateStatus;
import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.Position;
import com.pollpulse.election.PositionRepository;
import com.pollpulse.election.state.ElectionStateFactory;
import com.pollpulse.exception.BadRequestException;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.exception.ForbiddenOperationException;
import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.notification.VoteCastEvent;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import com.pollpulse.voting.validation.VoteContext;
import com.pollpulse.voting.validation.VoteValidationChain;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Facade for the whole "cast a ballot" procedure.
 *
 * <p>The controller only supplies the voter and the time; this method owns the lock,
 * validation, ballot construction, hash chain, registry update, audit and event.
 * Keeping the steps together is what makes "one voter, one anonymous ballot" hold.
 */
@Service
public class VotingService {

    private static final int RECEIPT_LENGTH = 10;
    private static final char[] RECEIPT_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String ENTITY_TYPE = "Election";

    private final ElectionLockRepository electionLockRepository;
    private final ElectionRepository electionRepository;
    private final UserRepository userRepository;
    private final VoterRegistryRepository voterRegistryRepository;
    private final PositionRepository positionRepository;
    private final CandidateRepository candidateRepository;
    private final VoteRepository voteRepository;
    private final VoteValidationChain voteValidationChain;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;

    public VotingService(
            ElectionLockRepository electionLockRepository,
            ElectionRepository electionRepository,
            UserRepository userRepository,
            VoterRegistryRepository voterRegistryRepository,
            PositionRepository positionRepository,
            CandidateRepository candidateRepository,
            VoteRepository voteRepository,
            VoteValidationChain voteValidationChain,
            AuditService auditService,
            ApplicationEventPublisher eventPublisher) {
        this.electionLockRepository = electionLockRepository;
        this.electionRepository = electionRepository;
        this.userRepository = userRepository;
        this.voterRegistryRepository = voterRegistryRepository;
        this.positionRepository = positionRepository;
        this.candidateRepository = candidateRepository;
        this.voteRepository = voteRepository;
        this.voteValidationChain = voteValidationChain;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public VoteReceiptResponse castVote(
            String email, Long electionId, BallotRequest request, LocalDateTime now) {
        // (a) serialise ballots of this election
        Election election = electionLockRepository.lockById(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found"));

        // (b) lock the voter's registry row so a double submit cannot both pass
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        VoterRegistry registry = voterRegistryRepository.findForUpdate(electionId, user.getId())
                .orElse(null);

        // (c) all eligibility, token and ballot-content rules
        voteValidationChain.validate(new VoteContext(
                election, user, registry, request.choices(), request.token(), now));

        // (d) build the ballot type the election asked for
        Ballot ballot = BallotFactory.create(election, request);

        // (e) chain head: the last vote of this election, or its genesis value
        String previousHash = voteRepository.findTopByElectionIdOrderByIdDesc(electionId)
                .map(Vote::getVoteHash)
                .orElse(VoteChainService.GENESIS_PREFIX + electionId);
        LocalDateTime castAt = now.truncatedTo(ChronoUnit.MILLIS);

        // (f) one anonymous row per choice, each linking to the previous hash
        for (VoteChoice choice : ballot.choices()) {
            Position position = positionRepository.findById(choice.positionId())
                    .orElseThrow(() -> new BadRequestException(
                            "Position does not belong to this election"));
            Candidate candidate = candidateRepository.findById(choice.candidateId())
                    .orElseThrow(() -> new BadRequestException(
                            "Candidate does not belong to the selected position"));
            String voteHash = VoteHashService.compute(
                    previousHash, electionId, position.getId(), candidate.getId(), castAt);
            voteRepository.save(new Vote(election, position, candidate, voteHash, previousHash, castAt));
            previousHash = voteHash;
        }

        // (g) burn the token and keep only the receipt code
        String receiptCode = generateReceiptCode();
        registry.setHasVoted(true);
        registry.setTokenHash(null);
        registry.setTokenExpiry(null);
        registry.setReceiptCode(receiptCode);
        voterRegistryRepository.save(registry);

        // (h) audit the event without any candidate information
        auditService.log(user, AuditAction.VOTE_CAST, ENTITY_TYPE, electionId, "Ballot cast");
        // (i) the notification event carries no choices either
        eventPublisher.publishEvent(new VoteCastEvent(electionId, user.getId(), receiptCode));

        // (j)
        return new VoteReceiptResponse(receiptCode, castAt);
    }

    /** The ballot a registered voter may fill in while the election is open. */
    @Transactional(readOnly = true)
    public BallotResponse ballot(Long electionId, String email) {
        Election election = electionRepository.findById(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found"));
        if (!ElectionStateFactory.forStatus(election.getStatus()).canVote()) {
            throw new ConflictException("Voting is not open for this election");
        }

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        voterRegistryRepository.findByElectionIdAndUserId(electionId, user.getId())
                .orElseThrow(() -> new ForbiddenOperationException(
                        "You are not registered to vote in this election"));

        List<BallotResponse.BallotPosition> positions =
                positionRepository.findByElectionId(electionId).stream()
                        .map(position -> new BallotResponse.BallotPosition(
                                position.getId(),
                                position.getTitle(),
                                candidateRepository
                                        .findByPositionIdAndStatus(position.getId(), CandidateStatus.APPROVED)
                                        .stream()
                                        .map(candidate -> new BallotResponse.BallotCandidate(
                                                candidate.getId(),
                                                candidate.getUser().getName(),
                                                candidate.getManifesto()))
                                        .toList()))
                        .toList();

        return new BallotResponse(election.getId(), election.getTitle(), positions);
    }

    private static String generateReceiptCode() {
        char[] code = new char[RECEIPT_LENGTH];
        for (int index = 0; index < code.length; index++) {
            code[index] = RECEIPT_ALPHABET[SECURE_RANDOM.nextInt(RECEIPT_ALPHABET.length)];
        }
        return new String(code);
    }
}
