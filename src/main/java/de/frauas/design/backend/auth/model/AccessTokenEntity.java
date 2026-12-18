package de.frauas.design.backend.auth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Persisted record for every issued JWT access token.
 * Enables revocation: {@code TokenRevocationValidator} looks up the jti claim on every
 * authenticated request and rejects it if {@code revoked=true} (or the record is missing).
 * <p>
 * Mirrors the PHP oauth2_access_token table.
 */
@Entity
@Table(name = "access_tokens")
public class AccessTokenEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * JWT ID (jti) claim – the primary lookup key.
     */
    @Column(name = "jti", nullable = false, unique = true, length = 200)
    private String jti;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    /**
     * The single OAuth2 scope granted to this token (each user has exactly one role/scope).
     */
    @Column(name = "scope", nullable = false, length = 20)
    private String scope;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked", nullable = false)
    private boolean revoked = false;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    public AccessTokenEntity() {
    }

    /**
     * Marks this token as revoked (e.g. on logout).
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

    public String getJti() {
        return this.jti;
    }

    public Integer getUserId() {
        return this.userId;
    }

    public String getScope() {
        return this.scope;
    }

    public Instant getIssuedAt() {
        return this.issuedAt;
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

    public void setJti(String jti) {
        this.jti = jti;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public void setScope(String scope) {
        this.scope = scope;
    }

    public void setIssuedAt(Instant issuedAt) {
        this.issuedAt = issuedAt;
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
