package de.frauas.design.backend.auth.service;

import de.frauas.design.backend.auth.exception.AccountLockedException;
import de.frauas.design.backend.auth.repository.LoginAttemptRepository;
import de.frauas.design.backend.shared.util.LogMasking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

/**
 * The lockout policy of the password grant: failed logins are counted per account <b>and client
 * address</b>, and the pair is locked for a while after too many failures in a row.
 *
 * <p>Counting per account alone would let anyone lock the admin out by typing wrong passwords
 * (a denial of service), so a lock only stops the address that caused it. Guessing from many
 * addresses is slowed down by the rate limit per address and the cost of BCrypt, not by locking
 * the account. The counter is one SQL statement, so parallel attempts are all counted.</p>
 */
@Component
public class AccountLockoutService {
    private static final Logger log = LoggerFactory.getLogger(AccountLockoutService.class);

    /** Lock the pair after this many failed attempts inside the window. */
    static final int MAX_FAILED_ATTEMPTS = 5;

    /** How long failures are counted, and how long a lock lasts. */
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final LoginAttemptRepository repository;
    private final LoginAttemptStore store;
    private final Clock clock;

    public AccountLockoutService(LoginAttemptRepository repository, LoginAttemptStore store, Clock clock) {
        this.repository = repository;
        this.store = store;
        this.clock = clock;
    }

    /** Throws {@link AccountLockedException} while this account is locked for this address. */
    public void assertNotLocked(String email, String clientIp) {
        Instant now = Instant.now(clock);
        repository
                .findBySubjectHashAndClientIp(subject(email), clientIp)
                .filter(a -> a.getLockedUntil() != null && a.getLockedUntil().isAfter(now))
                .ifPresent(a -> {
                    log.warn(
                            "assertNotLocked — login attempt while locked user={} ip={}",
                            LogMasking.maskEmail(email),
                            clientIp);
                    throw new AccountLockedException();
                });
    }

    /**
     * Counts a failed login (also for an unknown e-mail, so the answer does not tell whether the
     * account exists) and locks the pair at {@link #MAX_FAILED_ATTEMPTS}.
     */
    public void recordFailedAttempt(String email, String clientIp) {
        Instant now = Instant.now(clock);
        Instant cutoff = now.minus(WINDOW);
        Instant until = now.plus(WINDOW);
        try {
            store.countFailure(subject(email), clientIp, now, cutoff, MAX_FAILED_ATTEMPTS, until);
        } catch (DataIntegrityViolationException e) {
            // two first failures at the same moment: the counter exists now
            store.countFailure(subject(email), clientIp, now, cutoff, MAX_FAILED_ATTEMPTS, until);
        }
        log.warn("recordFailedAttempt — failed login user={} ip={}", LogMasking.maskEmail(email), clientIp);
    }

    /** Forgets the failures of this pair after a successful login. */
    @Transactional
    public void resetOnSuccess(String email, String clientIp) {
        repository.deleteForPair(subject(email), clientIp);
    }

    private static String subject(String email) {
        return TokenHasher.sha256(email.trim().toLowerCase(Locale.ROOT));
    }
}
