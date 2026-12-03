package de.frauas.design.backend.auth.service;

import de.frauas.design.backend.auth.exception.AccountLockedException;
import de.frauas.design.backend.auth.model.LoginAttemptEntity;
import de.frauas.design.backend.auth.repository.LoginAttemptRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static java.time.Clock.systemUTC;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccountLockoutService")
class AccountLockoutServiceTest {

    private static final String EMAIL = "User@Example.com";
    private static final String IP = "203.0.113.7";
    private static final String SUBJECT = TokenHasher.sha256("user@example.com");

    @Mock
    LoginAttemptRepository repository;

    @Mock
    LoginAttemptStore store;

    AccountLockoutService accountLockoutService;

    @BeforeEach
    void setUp() {
        accountLockoutService = new AccountLockoutService(repository, store, systemUTC());
    }

    private LoginAttemptEntity lockedUntil(Instant until) {
        LoginAttemptEntity entity = new LoginAttemptEntity(SUBJECT, IP, Instant.now());
        ReflectionTestUtils.setField(entity, "lockedUntil", until);
        return entity;
    }

    @Test
    @DisplayName("assertNotLocked is a no-op without a counter")
    void assertNotLocked_noCounter_doesNotThrow() {
        when(repository.findBySubjectHashAndClientIp(SUBJECT, IP)).thenReturn(Optional.empty());

        assertThatCode(() -> accountLockoutService.assertNotLocked(EMAIL, IP)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("assertNotLocked throws while the lock of this account and address is active")
    void assertNotLocked_locked_throws() {
        when(repository.findBySubjectHashAndClientIp(SUBJECT, IP))
                .thenReturn(Optional.of(lockedUntil(Instant.now().plusSeconds(60))));

        assertThatThrownBy(() -> accountLockoutService.assertNotLocked(EMAIL, IP))
                .isInstanceOf(AccountLockedException.class);
    }

    @Test
    @DisplayName("assertNotLocked lets the account in again once the lock has expired")
    void assertNotLocked_expiredLock_doesNotThrow() {
        when(repository.findBySubjectHashAndClientIp(SUBJECT, IP))
                .thenReturn(Optional.of(lockedUntil(Instant.now().minusSeconds(1))));

        assertThatCode(() -> accountLockoutService.assertNotLocked(EMAIL, IP)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("the account is identified by the hash of its lower-case e-mail, never stored in clear")
    void recordFailedAttempt_usesTheHashOfTheEmail() {
        accountLockoutService.recordFailedAttempt(EMAIL, IP);

        verify(store)
                .countFailure(
                        eq(SUBJECT),
                        eq(IP),
                        any(Instant.class),
                        any(Instant.class),
                        eq(AccountLockoutService.MAX_FAILED_ATTEMPTS),
                        any(Instant.class));
    }

    @Test
    @DisplayName("two first failures at the same moment: the second call finds the counter and counts")
    void recordFailedAttempt_raceOnInsert_isRetried() {
        doThrow(new DataIntegrityViolationException("duplicate"))
                .doNothing()
                .when(store)
                .countFailure(any(), any(), any(), any(), eq(AccountLockoutService.MAX_FAILED_ATTEMPTS), any());

        assertThatCode(() -> accountLockoutService.recordFailedAttempt(EMAIL, IP)).doesNotThrowAnyException();
        verify(store, times(2)).countFailure(any(), any(), any(), any(), eq(5), any());
    }

    @Test
    @DisplayName("resetOnSuccess forgets only the failures of this account and address")
    void resetOnSuccess_deletesThePair() {
        accountLockoutService.resetOnSuccess(EMAIL, IP);

        verify(repository).deleteForPair(SUBJECT, IP);
    }
}
