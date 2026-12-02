package com.pollpulse.candidate;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.pollpulse.audit.AuditAction;
import com.pollpulse.audit.AuditService;
import com.pollpulse.election.Election;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.ElectionStatus;
import com.pollpulse.election.EligibilityService;
import com.pollpulse.election.Position;
import com.pollpulse.election.PositionRepository;
import com.pollpulse.election.state.ElectionStateFactory;
import com.pollpulse.exception.BadRequestException;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.exception.ForbiddenOperationException;
import com.pollpulse.exception.PageResponse;
import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.notification.CandidateReviewedEvent;
import com.pollpulse.user.Role;
import com.pollpulse.user.RoleName;
import com.pollpulse.user.RoleRepository;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CandidateService {

    private static final String ENTITY_TYPE = "Candidate";

    private final CandidateRepository candidateRepository;
    private final PositionRepository positionRepository;
    private final ElectionRepository electionRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final EligibilityService eligibilityService;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;

    public CandidateService(
            CandidateRepository candidateRepository,
            PositionRepository positionRepository,
            ElectionRepository electionRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            EligibilityService eligibilityService,
            ApplicationEventPublisher eventPublisher,
            AuditService auditService) {
        this.candidateRepository = candidateRepository;
        this.positionRepository = positionRepository;
        this.electionRepository = electionRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.eligibilityService = eligibilityService;
        this.eventPublisher = eventPublisher;
        this.auditService = auditService;
    }

    @Transactional
    public CandidateResponse apply(String email, CandidateRequest request) {
        User user = findUser(email);
        Position position = findPosition(request.positionId());
        Election election = position.getElection();

        ensureNominationOpen(election);
        if (!eligibilityService.isEligible(user, election)) {
            throw new ForbiddenOperationException("You are not eligible for this election");
        }
        if (candidateRepository.existsByUserIdAndPositionElectionId(user.getId(), election.getId())) {
            throw new ConflictException("You are already a candidate in this election");
        }

        Candidate saved = candidateRepository.save(new Candidate(user, position, request.manifesto().trim()));
        grantCandidateRole(user);
        auditService.log(user, AuditAction.CANDIDATE_APPLIED, ENTITY_TYPE, saved.getId(),
                "Applied for position " + position.getId() + " in election " + election.getId());
        return CandidateResponse.from(saved);
    }

    @Transactional
    public CandidateResponse update(String email, Long id, CandidateUpdateRequest request) {
        Candidate candidate = findOwnCandidate(email, id);
        ensureNominationOpen(candidate.getPosition().getElection());

        candidate.setManifesto(request.manifesto().trim());
        // The manifesto text itself stays out of the audit trail.
        auditService.log(candidate.getUser(), AuditAction.CANDIDATE_UPDATED, ENTITY_TYPE, id,
                "Updated manifesto of candidate " + id);
        return CandidateResponse.from(candidate);
    }

    @Transactional
    public void withdraw(String email, Long id) {
        Candidate candidate = findOwnCandidate(email, id);
        ensureNominationOpen(candidate.getPosition().getElection());

        Long positionId = candidate.getPosition().getId();
        candidateRepository.delete(candidate);
        auditService.log(candidate.getUser(), AuditAction.CANDIDATE_WITHDRAWN, ENTITY_TYPE, id,
                "Withdrew candidate " + id + " from position " + positionId);
    }

    /**
     * Managers see every candidate. Everyone else sees approved candidates plus their
     * own entry, whatever its status.
     */
    @Transactional(readOnly = true)
    public List<CandidateResponse> listForPosition(Long positionId, String email, boolean canManage) {
        Position position = findPosition(positionId);
        if (position.getElection().getStatus() == ElectionStatus.DRAFT && !canManage) {
            // Same answer as the position and election endpoints give for drafts.
            throw new ResourceNotFoundException("Position not found");
        }
        Long viewerId = findUser(email).getId();
        return candidateRepository.findByPositionId(positionId).stream()
                .filter(candidate -> canManage
                        || candidate.getStatus() == CandidateStatus.APPROVED
                        || candidate.getUser().getId().equals(viewerId))
                .sorted(Comparator.comparing(Candidate::getId))
                .map(CandidateResponse::from)
                .toList();
    }

    /**
     * Approves or rejects a pending nomination and tells the candidate through a
     * {@link CandidateReviewedEvent}. {@code actorEmail} is the reviewing commissioner.
     */
    @Transactional
    public CandidateResponse review(String actorEmail, Long id, ReviewRequest request) {
        CandidateStatus decision = request.status();
        if (decision != CandidateStatus.APPROVED && decision != CandidateStatus.REJECTED) {
            throw new BadRequestException("Status must be APPROVED or REJECTED");
        }
        String remarks = request.remarks() == null || request.remarks().isBlank() ? null : request.remarks().trim();
        if (decision == CandidateStatus.REJECTED && remarks == null) {
            throw new BadRequestException("Remarks are required when rejecting a candidate");
        }

        Candidate candidate = candidateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found"));
        if (candidate.getStatus() != CandidateStatus.PENDING) {
            throw new ConflictException("Only pending candidates can be reviewed");
        }

        candidate.setStatus(decision);
        candidate.setRemarks(remarks);
        candidateRepository.save(candidate);
        // Only the new status goes into the details; the remarks may mention the person.
        auditService.log(findUser(actorEmail), AuditAction.CANDIDATE_REVIEWED, ENTITY_TYPE, id,
                "Candidate " + id + " reviewed: " + decision);
        eventPublisher.publishEvent(new CandidateReviewedEvent(
                candidate.getId(), candidate.getUser().getId(), decision, remarks));
        return CandidateResponse.from(candidate);
    }

    @Transactional(readOnly = true)
    public PageResponse<CandidateResponse> reviewQueue(Long electionId, CandidateStatus status, Pageable pageable) {
        if (!electionRepository.existsById(electionId)) {
            throw new ResourceNotFoundException("Election not found");
        }
        return PageResponse.from(candidateRepository
                .findByPositionElectionIdAndStatus(electionId, status, pageable)
                .map(CandidateResponse::from));
    }

    @Transactional(readOnly = true)
    public List<CandidateResponse> listMine(String email) {
        return candidateRepository.findByUserId(findUser(email).getId()).stream()
                .sorted(Comparator.comparing(Candidate::getId))
                .map(CandidateResponse::from)
                .toList();
    }

    private Candidate findOwnCandidate(String email, Long id) {
        User user = findUser(email);
        Candidate candidate = candidateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found"));
        if (!candidate.getUser().getId().equals(user.getId())) {
            throw new ForbiddenOperationException("You can only change your own candidacy");
        }
        return candidate;
    }

    private static void ensureNominationOpen(Election election) {
        if (!ElectionStateFactory.forStatus(election.getStatus()).canNominate()) {
            throw new ConflictException("Nominations are closed for this election");
        }
    }

    private void grantCandidateRole(User user) {
        boolean alreadyCandidate = user.getRoles().stream()
                .anyMatch(role -> role.getName() == RoleName.ROLE_CANDIDATE);
        if (alreadyCandidate) {
            return;
        }
        Role candidateRole = roleRepository.findByName(RoleName.ROLE_CANDIDATE)
                .orElseThrow(() -> new IllegalStateException("ROLE_CANDIDATE is missing"));
        // Copy into a new set: the user's current set may be immutable (e.g. Set.of).
        Set<Role> roles = new LinkedHashSet<>(user.getRoles());
        roles.add(candidateRole);
        user.setRoles(roles);
        userRepository.save(user);
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Position findPosition(Long positionId) {
        return positionRepository.findById(positionId)
                .orElseThrow(() -> new ResourceNotFoundException("Position not found"));
    }
}
