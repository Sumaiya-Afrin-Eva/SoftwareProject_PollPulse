package com.pollpulse.voting;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VoterRegistryRepository extends JpaRepository<VoterRegistry, Long> {

    Optional<VoterRegistry> findByElectionIdAndUserId(Long electionId, Long userId);

    boolean existsByElectionIdAndUserId(Long electionId, Long userId);

    long countByElectionId(Long electionId);

    long countByElectionIdAndHasVotedTrue(Long electionId);

    Page<VoterRegistry> findByElectionId(Long electionId, Pageable pageable);

    /**
     * Takes a row-level write lock so two concurrent ballots for the same voter
     * cannot both get past the "has this voter already voted?" check.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from VoterRegistry r where r.election.id = :electionId and r.user.id = :userId")
    Optional<VoterRegistry> findForUpdate(@Param("electionId") Long electionId, @Param("userId") Long userId);
}
