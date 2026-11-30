package com.pollpulse.election;

import java.time.LocalDateTime;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Opens and closes elections on time. This is the outermost caller, so it is the
 * only place that reads the clock.
 */
@Component
public class ElectionScheduler {

    private final ElectionLifecycleService electionLifecycleService;

    public ElectionScheduler(ElectionLifecycleService electionLifecycleService) {
        this.electionLifecycleService = electionLifecycleService;
    }

    @Scheduled(fixedRate = 60_000, initialDelay = 60_000)
    public void advanceElections() {
        electionLifecycleService.advanceElections(LocalDateTime.now());
    }
}
