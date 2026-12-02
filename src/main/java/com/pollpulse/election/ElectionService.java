package com.pollpulse.election;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

import com.pollpulse.audit.AuditAction;
import com.pollpulse.audit.AuditService;
import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.election.state.ElectionStateFactory;
import com.pollpulse.exception.BadRequestException;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.exception.PageResponse;
import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ElectionService {

    /** Statuses that voters and candidates may see; DRAFT is for managers only. */
    private static final EnumSet<ElectionStatus> PUBLIC_STATUSES =
            EnumSet.complementOf(EnumSet.of(ElectionStatus.DRAFT));

    private static final String ENTITY_TYPE = "Election";

    private final ElectionRepository electionRepository;
    private final PositionRepository positionRepository;
    private final CandidateRepository candidateRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public ElectionService(
            ElectionRepository electionRepository,
            PositionRepository positionRepository,
            CandidateRepository candidateRepository,
            UserRepository userRepository,
            AuditService auditService) {
        this.electionRepository = electionRepository;
        this.positionRepository = positionRepository;
        this.candidateRepository = candidateRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public ElectionResponse create(String email, ElectionRequest request, LocalDateTime now) {
        validateTimes(request, now);
        User creator = findUser(email);

        Election election = new Election(
                request.title().trim(),
                request.description(),
                request.startTime(),
                request.endTime(),
                creator);
        applyDetails(election, request);
        Election saved = electionRepository.save(election);
        auditService.log(creator, AuditAction.ELECTION_CREATED, ENTITY_TYPE, saved.getId(),
                "Created election " + saved.getId());
        return ElectionResponse.from(saved, 0);
    }

    @Transactional
    public ElectionResponse update(Long id, ElectionRequest request, String email, LocalDateTime now) {
        Election election = findElection(id);
        ensureEditable(election);
        validateTimes(request, now);

        election.setTitle(request.title().trim());
        election.setDescription(request.description());
        election.setStartTime(request.startTime());
        election.setEndTime(request.endTime());
        applyDetails(election, request);
        auditService.log(findUser(email), AuditAction.ELECTION_UPDATED, ENTITY_TYPE, id,
                "Updated election " + id);
        return toResponse(election);
    }

    @Transactional
    public void delete(Long id, String email) {
        Election election = findElection(id);
        ensureEditable(election);

        List<Position> positions = positionRepository.findByElectionId(id);
        positions.forEach(position ->
                candidateRepository.deleteAll(candidateRepository.findByPositionId(position.getId())));
        positionRepository.deleteAll(positions);
        electionRepository.delete(election);
        auditService.log(findUser(email), AuditAction.ELECTION_DELETED, ENTITY_TYPE, id,
                "Deleted election " + id + " with " + positions.size() + " positions");
    }

    @Transactional(readOnly = true)
    public ElectionResponse get(Long id, boolean canManage) {
        Election election = findElection(id);
        if (election.getStatus() == ElectionStatus.DRAFT && !canManage) {
            // Drafts are reported as missing so voters cannot discover them.
            throw new ResourceNotFoundException("Election not found");
        }
        return toResponse(election);
    }

    @Transactional(readOnly = true)
    public PageResponse<ElectionResponse> list(ElectionStatus status, Pageable pageable, boolean canManage) {
        Page<Election> page;
        if (status == ElectionStatus.DRAFT && !canManage) {
            page = Page.empty(pageable);
        } else if (status != null) {
            page = electionRepository.findByStatus(status, pageable);
        } else if (canManage) {
            page = electionRepository.findAll(pageable);
        } else {
            page = electionRepository.findByStatusIn(PUBLIC_STATUSES, pageable);
        }
        return PageResponse.from(page.map(this::toResponse));
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Election findElection(Long id) {
        return electionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found"));
    }

    private static void ensureEditable(Election election) {
        if (!ElectionStateFactory.forStatus(election.getStatus()).canEdit()) {
            throw new ConflictException("Only draft elections can be changed");
        }
    }

    private static void validateTimes(ElectionRequest request, LocalDateTime now) {
        if (!request.startTime().isAfter(now)) {
            throw new BadRequestException("Start time must be in the future");
        }
        if (!request.endTime().isAfter(request.startTime())) {
            throw new BadRequestException("End time must be after start time");
        }
    }

    private static void applyDetails(Election election, ElectionRequest request) {
        election.setBallotType(request.ballotTypeOrDefault());
        election.setEligibleDepartment(blankToNull(request.eligibleDepartment()));
        election.setEligibleBatch(blankToNull(request.eligibleBatch()));
        election.setEligibleHall(blankToNull(request.eligibleHall()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ElectionResponse toResponse(Election election) {
        return ElectionResponse.from(election, positionRepository.countByElectionId(election.getId()));
    }
}
