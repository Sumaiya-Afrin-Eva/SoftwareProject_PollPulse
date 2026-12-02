package com.pollpulse.election;

import java.time.LocalDateTime;
import java.util.List;

import com.pollpulse.audit.AuditAction;
import com.pollpulse.audit.AuditService;
import com.pollpulse.election.state.ElectionStateFactory;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.notification.ElectionStatusChangedEvent;
import com.pollpulse.notification.ResultsPublishedEvent;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

@Service
public class ElectionLifecycleService {

    private static final Logger logger = LoggerFactory.getLogger(ElectionLifecycleService.class);

    private final ElectionRepository electionRepository;
    private final PositionRepository positionRepository;
    private final UserRepository userRepository;
    private final List<ElectionPublishGuard> publishGuards;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionOperations transactionOperations;
    private final AuditService auditService;

    public ElectionLifecycleService(
            ElectionRepository electionRepository,
            PositionRepository positionRepository,
            UserRepository userRepository,
            List<ElectionPublishGuard> publishGuards,
            ApplicationEventPublisher eventPublisher,
            TransactionOperations transactionOperations,
            AuditService auditService) {
        this.electionRepository = electionRepository;
        this.positionRepository = positionRepository;
        this.userRepository = userRepository;
        this.publishGuards = publishGuards;
        this.eventPublisher = eventPublisher;
        this.transactionOperations = transactionOperations;
        this.auditService = auditService;
    }

    /**
     * Moves an election to {@code newStatus}. {@code actorEmail} is null when the
     * scheduler makes the change, and the audit record then has no actor.
     */
    @Transactional
    public void changeStatus(Long electionId, ElectionStatus newStatus, String actorEmail) {
        Election election = electionRepository.findById(electionId)
                .orElseThrow(() -> new ResourceNotFoundException("Election not found"));
        ElectionStatus oldStatus = election.getStatus();

        ElectionStateFactory.forStatus(oldStatus).transitionTo(newStatus);
        if (newStatus == ElectionStatus.SCHEDULED && positionRepository.countByElectionId(electionId) == 0) {
            throw new ConflictException("Add at least one position before scheduling the election");
        }
        if (newStatus == ElectionStatus.PUBLISHED) {
            publishGuards.forEach(guard -> guard.verifyBeforePublish(election));
        }

        election.setStatus(newStatus);
        electionRepository.save(election);
        auditService.log(findActor(actorEmail), AuditAction.ELECTION_STATUS_CHANGED, "Election", electionId,
                oldStatus + " -> " + newStatus);
        eventPublisher.publishEvent(new ElectionStatusChangedEvent(electionId, oldStatus, newStatus));
        if (newStatus == ElectionStatus.PUBLISHED) {
            eventPublisher.publishEvent(new ResultsPublishedEvent(electionId));
        }
    }

    /**
     * Opens scheduled elections whose start time has come and closes open elections
     * whose end time has come. Each election changes in its own transaction, so one
     * failure does not stop the others.
     */
    public void advanceElections(LocalDateTime now) {
        electionRepository.findByStatusAndStartTimeLessThanEqual(ElectionStatus.SCHEDULED, now)
                .forEach(election -> advance(election.getId(), ElectionStatus.OPEN));
        electionRepository.findByStatusAndEndTimeLessThanEqual(ElectionStatus.OPEN, now)
                .forEach(election -> advance(election.getId(), ElectionStatus.CLOSED));
    }

    private User findActor(String actorEmail) {
        if (actorEmail == null) {
            return null;
        }
        return userRepository.findByEmailIgnoreCase(actorEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void advance(Long electionId, ElectionStatus newStatus) {
        try {
            transactionOperations.executeWithoutResult(status -> changeStatus(electionId, newStatus, null));
        } catch (RuntimeException exception) {
            logger.warn("Could not move election {} to {}: {}", electionId, newStatus, exception.getMessage());
        }
    }
}
