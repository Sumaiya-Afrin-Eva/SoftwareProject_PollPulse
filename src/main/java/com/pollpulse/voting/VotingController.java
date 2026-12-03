package com.pollpulse.voting;

import java.time.LocalDateTime;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/elections/{electionId}")
public class VotingController {

    private final VotingService votingService;
    private final VoteChainService voteChainService;

    public VotingController(VotingService votingService, VoteChainService voteChainService) {
        this.votingService = votingService;
        this.voteChainService = voteChainService;
    }

    @PostMapping("/vote")
    @PreAuthorize("hasRole('VOTER')")
    public ResponseEntity<VoteReceiptResponse> castVote(
            Authentication authentication,
            @PathVariable Long electionId,
            @Valid @RequestBody BallotRequest request) {
        VoteReceiptResponse receipt = votingService.castVote(
                authentication.getName(), electionId, request, LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CREATED).body(receipt);
    }

    @GetMapping("/votes/verify")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMMISSIONER')")
    public VoteChainVerification verify(@PathVariable Long electionId) {
        return voteChainService.verify(electionId);
    }
}
