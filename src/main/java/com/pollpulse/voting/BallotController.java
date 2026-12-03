package com.pollpulse.voting;

import java.time.LocalDateTime;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/elections/{electionId}")
public class BallotController {

    private final BallotTokenService ballotTokenService;

    public BallotController(BallotTokenService ballotTokenService) {
        this.ballotTokenService = ballotTokenService;
    }

    @PostMapping("/ballot-token")
    @PreAuthorize("hasRole('VOTER')")
    public BallotTokenResponse issueToken(Authentication authentication, @PathVariable Long electionId) {
        return ballotTokenService.issueToken(electionId, authentication.getName(), LocalDateTime.now());
    }
}
