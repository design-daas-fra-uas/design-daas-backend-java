package de.frauas.design.backend.auth.service;

import de.frauas.design.backend.auth.repository.AccessTokenRepository;
import de.frauas.design.backend.auth.repository.LoginAttemptRepository;
import de.frauas.design.backend.auth.repository.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * Scheduled job that purges expired tokens from both the {@code refresh_tokens}
 * and {@code access_tokens} tables.
 *
 * <p>Without this job the tables grow without bound because expired tokens
 * are never removed.</p>
 *
 * <p>The job runs daily at 03:00 (in the JVM's default time zone). The schedule is
 * configurable via the {@code app.token.cleanup.cron} property.</p>
 */
@Service
public class TokenCleanupService {
    private static final Logger log = LoggerFactory.getLogger(TokenCleanupService.class);

    private final RefreshTokenRepository refreshTokenRepository;
    private final AccessTokenRepository accessTokenRepository;
    private final LoginAttemptRepository loginAttemptRepository;
    private final Clock clock;

    public TokenCleanupService(
            RefreshTokenRepository refreshTokenRepository,
            AccessTokenRepository accessTokenRepository,
            LoginAttemptRepository loginAttemptRepository,
            Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.accessTokenRepository = accessTokenRepository;
        this.loginAttemptRepository = loginAttemptRepository;
        this.clock = clock;
    }

    /**
     * Deletes all refresh tokens and access tokens whose {@code expiresAt}
     * timestamp is strictly before {@code now}.
     *
     * <p>Default schedule: daily at 03:00 (cron {@code "0 0 3 * * *"}).
     * Override with {@code app.token.cleanup.cron} in {@code application.yml}.</p>
     */
    @Scheduled(cron = "${app.token.cleanup.cron:0 0 3 * * *}")
    @Transactional
    public void purgeExpiredTokens() {
        Instant now = Instant.now(clock);
        int deletedRefreshTokens = refreshTokenRepository.deleteExpired(now);
        int deletedAccessTokens = accessTokenRepository.deleteExpired(now);
        int deletedAttempts = loginAttemptRepository.deleteStale(now.minus(AccountLockoutService.WINDOW), now);
        log.info(
                "Token cleanup completed — removed {} refresh token(s), {} access token(s) and {} login counter(s) expired before {}",
                deletedRefreshTokens,
                deletedAccessTokens,
                deletedAttempts,
                now);
    }
}
