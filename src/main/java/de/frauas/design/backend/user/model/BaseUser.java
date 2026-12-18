package de.frauas.design.backend.user.model;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Base persistence entity for both regular {@link User}s and {@link Admin}s, mapped
 * with single-table inheritance (discriminated by the {@code role} column).
 * Holds shared credentials, registration/verification state, and account-lockout
 * bookkeeping (failed login attempts / lock expiry).
 */
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "role", discriminatorType = DiscriminatorType.STRING)
public abstract class BaseUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private boolean enabled = false;

    @Column(name = "registration_code")
    private String registrationCode;

    @Column(name = "registration_code_timeout")
    private Instant registrationCodeTimeout;

    @Column(name = "registration_used_moment")
    private Instant registrationUsedMoment;

    /** consecutive failed password attempts since last successful login. */
    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts = 0;

    /** if non-null and in the future, the account is temporarily locked. */
    @Column(name = "locked_until")
    private Instant lockedUntil;

    public BaseUser() {
    }

    /**
     * Returns the account's role, which is also its only OAuth2 scope.
     *
     * @return {@code "admin"} or {@code "user"}, matching the {@code role} discriminator column
     */
    public abstract String getRole();

    public Integer getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public String getEmail() {
        return this.email;
    }

    public String getPassword() {
        return this.password;
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public String getRegistrationCode() {
        return this.registrationCode;
    }

    public Instant getRegistrationCodeTimeout() {
        return this.registrationCodeTimeout;
    }

    public Instant getRegistrationUsedMoment() {
        return this.registrationUsedMoment;
    }

    public int getFailedLoginAttempts() {
        return this.failedLoginAttempts;
    }

    public Instant getLockedUntil() {
        return this.lockedUntil;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void setRegistrationCode(String registrationCode) {
        this.registrationCode = registrationCode;
    }

    public void setRegistrationCodeTimeout(Instant registrationCodeTimeout) {
        this.registrationCodeTimeout = registrationCodeTimeout;
    }

    public void setRegistrationUsedMoment(Instant registrationUsedMoment) {
        this.registrationUsedMoment = registrationUsedMoment;
    }

    public void setFailedLoginAttempts(int failedLoginAttempts) {
        this.failedLoginAttempts = failedLoginAttempts;
    }

    public void setLockedUntil(Instant lockedUntil) {
        this.lockedUntil = lockedUntil;
    }

    @Override
    public String toString() {
        return "BaseUser(id=" + this.getId() + ", name=" + this.getName() + ", email=" + this.getEmail() + ", enabled=" + this.isEnabled() + ", registrationCode=" + this.getRegistrationCode() + ", registrationCodeTimeout=" + this.getRegistrationCodeTimeout() + ", registrationUsedMoment=" + this.getRegistrationUsedMoment() + ", failedLoginAttempts=" + this.getFailedLoginAttempts() + ", lockedUntil=" + this.getLockedUntil() + ")";
    }
}
