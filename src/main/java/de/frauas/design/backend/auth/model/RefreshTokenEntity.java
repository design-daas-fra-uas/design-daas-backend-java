package de.frauas.design.backend.auth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Persisted record for every issued opaque refresh token.
 *
 * <p>Supports rotation/revocation: a token is looked up (by its hash) during the refresh grant and
 * then marked revoked once it has been consumed or explicitly logged out.</p>
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshTokenEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** SHA-256 (hex) of the token handed to the client; the token itself is never stored. */
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    /**
     * All tokens that come from one login share a family. A token that is used a second time
     * after it was rotated means someone copied it, so the whole family is revoked.
     */
    @Column(name = "family_id", nullable = false, length = 36)
    private String familyId;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    /**
     * The single OAuth2 scope granted to this token (each user has exactly one role/scope).
     */
    @Column(name = "scope", nullable = false, length = 20)
    private String scope;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    /**
     * True once this token has been consumed/rotated or explicitly revoked.
     */
    @Column(name = "revoked", nullable = false)
    private boolean revoked = false;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    public RefreshTokenEntity() {
    }

    /**
     * Marks this token as consumed/revoked (e.g. on rotation or logout).
     */
    public void revoke() {
        if (!this.revoked) {
            this.revoked = true;
            this.revokedAt = Instant.now();
        }
    }

    public Long getId() {
        return this.id;
    }

    public String getTokenHash() {
        return this.tokenHash;
    }

    public String getFamilyId() {
        return this.familyId;
    }

    public Integer getUserId() {
        return this.userId;
    }

    public String getScope() {
        return this.scope;
    }

    public Instant getCreatedAt() {
        return this.createdAt;
    }

    public Instant getExpiresAt() {
        return this.expiresAt;
    }

    public boolean isRevoked() {
        return this.revoked;
    }

    public Instant getRevokedAt() {
        return this.revokedAt;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    public void setFamilyId(String familyId) {
        this.familyId = familyId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public void setScope(String scope) {
        this.scope = scope;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public void setRevoked(boolean revoked) {
        this.revoked = revoked;
    }

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }
}
