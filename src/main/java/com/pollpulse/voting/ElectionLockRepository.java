package com.pollpulse.voting;

import java.util.Optional;

import com.pollpulse.election.Election;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Locks a single election row to serialise ballot writes for that election.
 * Extends {@link Repository} on purpose: only the lock query is exposed, so this
 * interface cannot be used to read or modify elections.
 */
public interface ElectionLockRepository extends Repository<Election, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Election e where e.id = :id")
    Optional<Election> lockById(@Param("id") Long id);
}
