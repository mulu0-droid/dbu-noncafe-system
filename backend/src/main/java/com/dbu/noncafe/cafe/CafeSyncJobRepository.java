package com.dbu.noncafe.cafe;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CafeSyncJobRepository extends JpaRepository<CafeSyncJob, UUID> {
    Optional<CafeSyncJob> findByRegistrationId(UUID registrationId);

    /** SKIP LOCKED: several server instances can run the worker without picking the same job. */
    @Query(value = "select * from cafe_sync_jobs where status = 'PENDING' and next_attempt_at <= :now "
            + "order by next_attempt_at limit :n for update skip locked", nativeQuery = true)
    List<CafeSyncJob> lockDue(@Param("now") Instant now, @Param("n") int n);
}
