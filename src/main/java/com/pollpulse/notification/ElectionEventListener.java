package com.pollpulse.notification;

import java.util.List;

import com.pollpulse.election.ElectionRepository;
import com.pollpulse.election.EligibilityService;
import com.pollpulse.user.RoleName;
import com.pollpulse.user.User;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Observer for election events: tells every enabled, eligible voter when voting
 * opens or closes and when results are published.
 */
@Component
public class ElectionEventListener {

    private final ElectionRepository electionRepository;
    private final RecipientRepository recipientRepository;
    private final EligibilityService eligibilityService;
    private final NotificationService notificationService;

    public ElectionEventListener(
            ElectionRepository electionRepository,
            RecipientRepository recipientRepository,
            EligibilityService eligibilityService,
            NotificationService notificationService) {
        this.electionRepository = electionRepository;
        this.recipientRepository = recipientRepository;
        this.eligibilityService = eligibilityService;
        this.notificationService = notificationService;
    }

    @EventListener
    @Transactional
    public void onElectionStatusChanged(ElectionStatusChangedEvent event) {
        switch (event.newStatus()) {
            case OPEN -> notifyEligibleVoters(event.electionId(), NotificationType.ELECTION_OPENED,
                    "Voting is now open for %s.");
            case CLOSED -> notifyEligibleVoters(event.electionId(), NotificationType.ELECTION_CLOSED,
                    "Voting has closed for %s.");
            default -> {
                // Other phases are not announced to voters.
            }
        }
    }

    @EventListener
    @Transactional
    public void onResultsPublished(ResultsPublishedEvent event) {
        notifyEligibleVoters(event.electionId(), NotificationType.RESULTS_PUBLISHED,
                "Results for %s have been published.");
    }

    private void notifyEligibleVoters(Long electionId, NotificationType type, String messageFormat) {
        electionRepository.findById(electionId).ifPresent(election -> {
            List<User> voters = recipientRepository.findEnabledByRole(RoleName.ROLE_VOTER).stream()
                    .filter(voter -> eligibilityService.isEligible(voter, election))
                    .toList();
            notificationService.notifyUsers(voters, type, messageFormat.formatted(election.getTitle()));
        });
    }
}
