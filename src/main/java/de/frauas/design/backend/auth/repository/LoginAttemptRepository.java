package de.frauas.design.backend.auth.repository;

import de.frauas.design.backend.auth.model.LoginAttemptEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

/**
 * Failed-login counters. The counter is changed by one SQL statement, so parallel failed logins
 * are all counted (a read-modify-write would lose some and let an attacker try more passwords).
 */
@Repository
public interface LoginAttemptRepository extends JpaRepository<LoginAttemptEntity, Long> {

    Optional<LoginAttemptEntity> findBySubjectHashAndClientIp(String subjectHash, String clientIp);

    /**
     * Counts one more failure; a counter whose window has ended starts again at 1.
     *
     * @return 0 when there is no counter for the pair yet
     */
    @Modifying
    @Query("UPDATE LoginAttemptEntity a SET "
            + "a.failures = CASE WHEN a.windowStart < :cutoff THEN 1 ELSE a.failures + 1 END, "
            + "a.windowStart = CASE WHEN a.windowStart < :cutoff THEN :now ELSE a.windowStart END "
            + "WHERE a.subjectHash = :subject AND a.clientIp = :ip")
    int countFailure(
            @Param("subject") String subjectHash,
            @Param("ip") String clientIp,
            @Param("now") Instant now,
            @Param("cutoff") Instant windowCutoff);

    /** Locks the pair when its counter reached the limit. */
    @Modifying
    @Query("UPDATE LoginAttemptEntity a SET a.lockedUntil = :until "
            + "WHERE a.subjectHash = :subject AND a.clientIp = :ip AND a.failures >= :max")
    int lockWhenReached(
            @Param("subject") String subjectHash,
            @Param("ip") String clientIp,
            @Param("max") int maxFailures,
            @Param("until") Instant lockedUntil);

    @Modifying
    @Query("DELETE FROM LoginAttemptEntity a WHERE a.subjectHash = :subject AND a.clientIp = :ip")
    int deleteForPair(@Param("subject") String subjectHash, @Param("ip") String clientIp);

    /** Removes counters whose window ended and that are not locked any more. */
    @Modifying
    @Query("DELETE FROM LoginAttemptEntity a WHERE a.windowStart < :cutoff "
            + "AND (a.lockedUntil IS NULL OR a.lockedUntil < :now)")
    int deleteStale(@Param("cutoff") Instant windowCutoff, @Param("now") Instant now);
}
