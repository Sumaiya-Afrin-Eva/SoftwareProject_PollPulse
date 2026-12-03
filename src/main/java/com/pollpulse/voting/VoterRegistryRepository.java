package com.pollpulse.voting;

import java.util.List;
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

    /**
     * Turnout per department. One query returns both counts, so the breakdown is a
     * single pass over the registry instead of one query per group.
     */
    @Query("""
            select r.user.department as label,
                   count(r) as registered,
                   sum(case when r.hasVoted = true then 1 else 0 end) as voted
              from VoterRegistry r
             where r.election.id = :electionId
             group by r.user.department
            """)
    List<GroupCount> countTurnoutByDepartment(@Param("electionId") Long electionId);

    /** Turnout per batch; the same shape as the department query. */
    @Query("""
            select r.user.batch as label,
                   count(r) as registered,
                   sum(case when r.hasVoted = true then 1 else 0 end) as voted
              from VoterRegistry r
             where r.election.id = :electionId
             group by r.user.batch
            """)
    List<GroupCount> countTurnoutByBatch(@Param("electionId") Long electionId);

    /** One grouped turnout row: the department or batch label and its two counts. */
    interface GroupCount {

        String getLabel();

        long getRegistered();

        long getVoted();
    }
}
