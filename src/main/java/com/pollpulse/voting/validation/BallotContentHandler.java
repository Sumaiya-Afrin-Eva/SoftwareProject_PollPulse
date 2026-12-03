package com.pollpulse.voting.validation;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.pollpulse.candidate.Candidate;
import com.pollpulse.candidate.CandidateRepository;
import com.pollpulse.candidate.CandidateStatus;
import com.pollpulse.election.Position;
import com.pollpulse.election.PositionRepository;
import com.pollpulse.exception.BadRequestException;
import com.pollpulse.voting.VoteChoice;

/**
 * Checks that the ballot itself makes sense: at least one choice, no position twice,
 * and every chosen position/candidate pair belongs to this election and is approved.
 * Leaving a position unvoted is allowed.
 */
public class BallotContentHandler extends VoteValidationHandler {

    private final PositionRepository positionRepository;
    private final CandidateRepository candidateRepository;

    public BallotContentHandler(
            PositionRepository positionRepository, CandidateRepository candidateRepository) {
        this.positionRepository = positionRepository;
        this.candidateRepository = candidateRepository;
    }

    @Override
    protected void check(VoteContext context) {
        List<VoteChoice> choices = context.choices();
        if (choices == null || choices.isEmpty()) {
            throw new BadRequestException("A ballot must contain at least one choice");
        }

        Set<Long> seenPositions = new HashSet<>();
        for (VoteChoice choice : choices) {
            if (choice == null || choice.positionId() == null || choice.candidateId() == null) {
                throw new BadRequestException("A ballot choice must name a position and a candidate");
            }
            if (!seenPositions.add(choice.positionId())) {
                throw new BadRequestException("A ballot may vote for each position only once");
            }

            Position position = positionRepository.findById(choice.positionId())
                    .orElseThrow(() -> new BadRequestException(
                            "Position does not belong to this election"));
            if (!position.getElection().getId().equals(context.election().getId())) {
                throw new BadRequestException("Position does not belong to this election");
            }

            Candidate candidate = candidateRepository.findById(choice.candidateId())
                    .orElseThrow(() -> new BadRequestException(
                            "Candidate does not belong to the selected position"));
            if (!candidate.getPosition().getId().equals(choice.positionId())) {
                throw new BadRequestException("Candidate does not belong to the selected position");
            }
            if (candidate.getStatus() != CandidateStatus.APPROVED) {
                throw new BadRequestException("Candidate is not approved for this election");
            }
        }
    }
}
