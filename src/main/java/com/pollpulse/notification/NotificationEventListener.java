package com.pollpulse.notification;

import com.pollpulse.candidate.Candidate;
import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.candidate.CandidateStatus;
import com.pollpulse.election.ElectionRepository;
import com.pollpulse.user.UserRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Observer side of the notification events: turns domain events into notifications.
 * The election status listeners are added in the election lifecycle feature.
 */
@Component
public class NotificationEventListener {

    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final CandidateRepository candidateRepository;
    private final ElectionRepository electionRepository;

    public NotificationEventListener(
            NotificationService notificationService,
            UserRepository userRepository,
            CandidateRepository candidateRepository,
            ElectionRepository electionRepository) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
        this.candidateRepository = candidateRepository;
        this.electionRepository = electionRepository;
    }

    @EventListener
    @Transactional
    public void onCandidateReviewed(CandidateReviewedEvent event) {
        if (event.status() == CandidateStatus.PENDING) {
            return;
        }
        String nomination = candidateRepository.findById(event.candidateId())
                .map(NotificationEventListener::describe)
                .orElse("Your nomination");

        userRepository.findById(event.userId()).ifPresent(user -> {
            if (event.status() == CandidateStatus.APPROVED) {
                notificationService.notifyUser(user, NotificationType.CANDIDATE_APPROVED,
                        nomination + " has been approved.");
            } else {
                String remarks = event.remarks() == null || event.remarks().isBlank()
                        ? ""
                        : " Remarks: " + event.remarks().trim();
                notificationService.notifyUser(user, NotificationType.CANDIDATE_REJECTED,
                        nomination + " was rejected." + remarks);
            }
        });
    }

    @EventListener
    @Transactional
    public void onVoteCast(VoteCastEvent event) {
        String election = electionRepository.findById(event.electionId())
                .map(found -> " in " + found.getTitle())
                .orElse("");

        userRepository.findById(event.userId()).ifPresent(user ->
                notificationService.notifyUser(user, NotificationType.VOTE_RECEIPT,
                        "Your vote" + election + " was recorded. Receipt code: " + event.receiptCode()));
    }

    private static String describe(Candidate candidate) {
        return "Your nomination for " + candidate.getPosition().getTitle()
                + " in " + candidate.getPosition().getElection().getTitle();
    }
}
