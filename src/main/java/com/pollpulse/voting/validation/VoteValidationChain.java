package com.pollpulse.voting.validation;

import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.election.PositionRepository;
import com.pollpulse.voting.TokenService;
import org.springframework.stereotype.Component;

/**
 * Assembles the vote-validation links in the order a ballot must satisfy them:
 * election open, voter registered, not already voted, token valid, ballot content.
 *
 * <p>The chain hides the individual rules from the vote facade. Adding a rule means
 * writing one handler and inserting it here; reordering is a one-line change; each
 * link stays independently testable.
 */
@Component
public class VoteValidationChain {

    private final VoteValidationHandler first;

    public VoteValidationChain(
            PositionRepository positionRepository,
            CandidateRepository candidateRepository,
            TokenService tokenService) {
        VoteValidationHandler electionOpen = new ElectionOpenHandler();
        VoteValidationHandler voterRegistered = new VoterRegisteredHandler();
        VoteValidationHandler alreadyVoted = new AlreadyVotedHandler();
        VoteValidationHandler tokenValid = new TokenValidHandler(tokenService);
        VoteValidationHandler ballotContent = new BallotContentHandler(
                positionRepository, candidateRepository);

        electionOpen.setNext(voterRegistered)
                .setNext(alreadyVoted)
                .setNext(tokenValid)
                .setNext(ballotContent);
        this.first = electionOpen;
    }

    public void validate(VoteContext context) {
        first.handle(context);
    }
}
