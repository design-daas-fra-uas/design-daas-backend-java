package de.frauas.design.backend.auth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Failed password logins of one account from one client address.
 *
 * <p>The lock belongs to the pair, not to the account: someone who types the wrong password for
 * the admin five times from their own address is locked out, but the admin logging in from
 * elsewhere is not. The account is identified by the hash of its e-mail, so unknown accounts are
 * counted the same way (the answer does not tell whether an account exists).</p>
 */
@Entity
@Table(
        name = "login_attempts",
        uniqueConstraints = @UniqueConstraint(columnNames = {"subject_hash", "client_ip"}))
public class LoginAttemptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** SHA-256 (hex) of the lower-case e-mail that was tried. */
    @Column(name = "subject_hash", nullable = false, length = 64)
    private String subjectHash;

    @Column(name = "client_ip", nullable = false, length = 45)
    private String clientIp;

    @Column(name = "failures", nullable = false)
    private int failures;

    /** Time of the first failure of the current counting window. */
    @Column(name = "window_start", nullable = false)
    private Instant windowStart;

    /** If in the future, logins of this pair are refused. */
    @Column(name = "locked_until")
    private Instant lockedUntil;

    public LoginAttemptEntity() {
    }

    public LoginAttemptEntity(String subjectHash, String clientIp, Instant now) {
        this.subjectHash = subjectHash;
        this.clientIp = clientIp;
        this.failures = 1;
        this.windowStart = now;
    }

    public Long getId() {
        return this.id;
    }

    public String getSubjectHash() {
        return this.subjectHash;
    }

    public String getClientIp() {
        return this.clientIp;
    }

    public int getFailures() {
        return this.failures;
    }

    public Instant getWindowStart() {
        return this.windowStart;
    }

    public Instant getLockedUntil() {
        return this.lockedUntil;
    }
}
