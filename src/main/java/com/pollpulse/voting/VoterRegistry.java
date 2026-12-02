package com.pollpulse.voting;

import java.time.LocalDateTime;

import com.pollpulse.election.Election;
import com.pollpulse.user.User;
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
 * One row per eligible voter per election. It holds the one-time ballot token
 * and the receipt code, so the {@link Vote} table can stay fully anonymous.
 */
@Entity
@Table(
        name = "voter_registry",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_voter_registry_election_user",
                columnNames = {"election_id", "user_id"}))
public class VoterRegistry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "election_id", nullable = false)
    private Election election;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** SHA-256 of the one-time ballot token; the raw token is never stored. */
    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @Column(name = "token_expiry")
    private LocalDateTime tokenExpiry;

    @Column(name = "has_voted", nullable = false)
    private boolean hasVoted;

    /** Short code the voter keeps so they can look their own ballot up later. */
    @Column(name = "receipt_code", length = 20)
    private String receiptCode;

    protected VoterRegistry() {
        // Required by JPA.
    }

    public VoterRegistry(Election election, User user) {
        this.election = election;
        this.user = user;
    }

    public Long getId() {
        return id;
    }

    public Election getElection() {
        return election;
    }

    public User getUser() {
        return user;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    public LocalDateTime getTokenExpiry() {
        return tokenExpiry;
    }

    public void setTokenExpiry(LocalDateTime tokenExpiry) {
        this.tokenExpiry = tokenExpiry;
    }

    public boolean isHasVoted() {
        return hasVoted;
    }

    public void setHasVoted(boolean hasVoted) {
        this.hasVoted = hasVoted;
    }

    public String getReceiptCode() {
        return receiptCode;
    }

    public void setReceiptCode(String receiptCode) {
        this.receiptCode = receiptCode;
    }
}
