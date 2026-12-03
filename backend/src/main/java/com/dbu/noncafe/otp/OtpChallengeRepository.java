package com.dbu.noncafe.otp;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, UUID> {

    /** Row lock: two parallel guesses for the same student cannot both read the same attempt counter. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OtpChallenge> findFirstByStudentIdOrderByCreatedAtDesc(String studentId);

    Optional<OtpChallenge> findFirstByStudentIdAndStatusNotOrderByCreatedAtDesc(String studentId, OtpStatus status);

    long countByStudentIdAndStatusNotAndCreatedAtAfter(String studentId, OtpStatus status, Instant after);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update OtpChallenge c set c.status = :to where c.studentId = :studentId and c.status = :from")
    int changeStatus(@Param("studentId") String studentId, @Param("from") OtpStatus from, @Param("to") OtpStatus to);

    @Modifying
    @Query("delete from OtpChallenge c where c.createdAt < :cutoff")
    int deleteCreatedBefore(@Param("cutoff") Instant cutoff);
}
