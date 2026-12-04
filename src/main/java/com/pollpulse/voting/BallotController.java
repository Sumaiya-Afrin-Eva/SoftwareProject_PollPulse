package com.pollpulse.voting;

import java.time.LocalDateTime;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/elections/{electionId}")
public class BallotController {

    private final BallotTokenService ballotTokenService;
    private final VotingService votingService;

    public BallotController(BallotTokenService ballotTokenService, VotingService votingService) {
        this.ballotTokenService = ballotTokenService;
        this.votingService = votingService;
    }

    @PostMapping("/ballot-token")
    @PreAuthorize("hasRole('VOTER')")
    public BallotTokenResponse issueToken(Authentication authentication, @PathVariable Long electionId) {
        return ballotTokenService.issueToken(electionId, authentication.getName(), LocalDateTime.now());
    }

    @GetMapping("/ballot")
    @PreAuthorize("hasRole('VOTER')")
    public BallotResponse ballot(Authentication authentication, @PathVariable Long electionId) {
        return votingService.ballot(electionId, authentication.getName());
    }
}
