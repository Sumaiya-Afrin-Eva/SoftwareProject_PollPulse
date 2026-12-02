package com.pollpulse.voting;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VoteRepository extends JpaRepository<Vote, Long> {

    /** The last ballot in the chain; its hash is the chain head. */
    Optional<Vote> findTopByElectionIdOrderByIdDesc(Long electionId);

    List<Vote> findByElectionIdOrderByIdAsc(Long electionId);

    long countByElectionId(Long electionId);

    long countByPositionId(Long positionId);

    long countByPositionIdAndCandidateId(Long positionId, Long candidateId);
}
