package com.pollpulse.election;

import java.time.LocalDateTime;
import java.util.List;

import com.pollpulse.election.state.ElectionStateFactory;
import com.pollpulse.exception.ConflictException;
import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.notification.ElectionStatusChangedEvent;
import com.pollpulse.notification.ResultsPublishedEvent;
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
    private final List<ElectionPublishGuard> publishGuards;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionOperations transactionOperations;

    public ElectionLifecycleService(
            ElectionRepository electionRepository,
            PositionRepository positionRepository,
            List<ElectionPublishGuard> publishGuards,
            ApplicationEventPublisher eventPublisher,
            TransactionOperations transactionOperations) {
        this.electionRepository = electionRepository;
        this.positionRepository = positionRepository;
        this.publishGuards = publishGuards;
        this.eventPublisher = eventPublisher;
        this.transactionOperations = transactionOperations;
    }

    /**
     * Moves an election to {@code newStatus}. {@code actorEmail} is null when the
     * scheduler makes the change; it is kept for the audit feature.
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

    private void advance(Long electionId, ElectionStatus newStatus) {
        try {
            transactionOperations.executeWithoutResult(status -> changeStatus(electionId, newStatus, null));
        } catch (RuntimeException exception) {
            logger.warn("Could not move election {} to {}: {}", electionId, newStatus, exception.getMessage());
        }
    }
}
