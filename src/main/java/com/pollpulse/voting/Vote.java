package com.pollpulse.voting;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import com.pollpulse.candidate.Candidate;
import com.pollpulse.election.Election;
import com.pollpulse.election.Position;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * A cast ballot. Deliberately anonymous: it keeps no link to the voter, only the
 * hash chain that makes later tampering detectable. Immutable - every field is
 * set in the constructor and there are no setters.
 */
@Entity
@Table(
        name = "votes",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_votes_vote_hash",
                columnNames = "vote_hash"))
public class Vote {

    private static final int HASH_LENGTH = 64;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "election_id", nullable = false)
    private Election election;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "position_id", nullable = false)
    private Position position;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false)
    private Candidate candidate;

    @Column(name = "vote_hash", nullable = false, length = HASH_LENGTH)
    private String voteHash;

    @Column(name = "previous_hash", nullable = false, length = HASH_LENGTH)
    private String previousHash;

    @Column(name = "cast_at", nullable = false, updatable = false)
    private LocalDateTime castAt;

    protected Vote() {
        // Required by JPA.
    }

    public Vote(Election election, Position position, Candidate candidate,
                String voteHash, String previousHash, LocalDateTime castAt) {
        this.election = election;
        this.position = position;
        this.candidate = candidate;
        this.voteHash = voteHash;
        this.previousHash = previousHash;
        // The chain must read back exactly what it hashed, so millisecond precision
        // is enforced here as well as in the service that computes the hash.
        this.castAt = castAt.truncatedTo(ChronoUnit.MILLIS);
    }

    public Long getId() {
        return id;
    }

    public Election getElection() {
        return election;
    }

    public Position getPosition() {
        return position;
    }

    public Candidate getCandidate() {
        return candidate;
    }

    public String getVoteHash() {
        return voteHash;
    }

    public String getPreviousHash() {
        return previousHash;
    }

    public LocalDateTime getCastAt() {
        return castAt;
    }
}
