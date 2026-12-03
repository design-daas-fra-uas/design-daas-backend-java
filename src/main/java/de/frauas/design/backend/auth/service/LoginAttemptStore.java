package de.frauas.design.backend.auth.service;

import de.frauas.design.backend.auth.model.LoginAttemptEntity;
import de.frauas.design.backend.auth.repository.LoginAttemptRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Writes the failed-login counter in a transaction of its own, so that the failed insert of two
 * parallel first failures cannot spoil the transaction of the login request.
 */
@Component
class LoginAttemptStore {

    private final LoginAttemptRepository repository;

    LoginAttemptStore(LoginAttemptRepository repository) {
        this.repository = repository;
    }

    /**
     * Counts a failure and locks the pair when {@code maxFailures} is reached.
     *
     * @throws org.springframework.dao.DataIntegrityViolationException when another request
     *         created the counter at the same moment; the caller calls again, the counter exists then
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void countFailure(
            String subjectHash, String clientIp, Instant now, Instant windowCutoff, int maxFailures, Instant until) {
        if (repository.countFailure(subjectHash, clientIp, now, windowCutoff) == 0) {
            repository.saveAndFlush(new LoginAttemptEntity(subjectHash, clientIp, now));
        }
        repository.lockWhenReached(subjectHash, clientIp, maxFailures, until);
    }
}
