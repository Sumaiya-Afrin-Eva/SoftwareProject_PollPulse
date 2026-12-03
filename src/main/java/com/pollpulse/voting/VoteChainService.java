package com.pollpulse.voting;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recomputes an election's vote chain from its genesis hash, in id order, and
 * reports the first row that does not match.
 */
@Service
public class VoteChainService {

    static final String GENESIS_PREFIX = "GENESIS-";

    private final VoteRepository voteRepository;

    public VoteChainService(VoteRepository voteRepository) {
        this.voteRepository = voteRepository;
    }

    @Transactional(readOnly = true)
    public VoteChainVerification verify(Long electionId) {
        String previousHash = GENESIS_PREFIX + electionId;
        List<Vote> votes = voteRepository.findByElectionIdOrderByIdAsc(electionId);
        int checked = 0;

        for (Vote vote : votes) {
            String expected = VoteHashService.compute(
                    previousHash,
                    electionId,
                    vote.getPosition().getId(),
                    vote.getCandidate().getId(),
                    vote.getCastAt());
            if (!expected.equals(vote.getVoteHash()) || !previousHash.equals(vote.getPreviousHash())) {
                return new VoteChainVerification(false, vote.getId(), checked);
            }
            previousHash = vote.getVoteHash();
            checked++;
        }
        return new VoteChainVerification(true, null, checked);
    }
}
