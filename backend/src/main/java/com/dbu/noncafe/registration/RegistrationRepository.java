package com.dbu.noncafe.registration;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface RegistrationRepository extends JpaRepository<Registration, UUID>, JpaSpecificationExecutor<Registration> {
    Optional<Registration> findByStudentIdAndIdempotencyKey(String studentId, String idempotencyKey);

    Optional<Registration> findFirstByStudentIdOrderBySubmittedAtDesc(String studentId);

    Optional<Registration> findByReference(String reference);

    boolean existsByStudentIdAndPeriodIdAndStatusIn(String studentId, UUID periodId, Collection<RegistrationStatus> statuses);

    List<Registration> findByPeriodIdAndStatusOrderByReference(UUID periodId, RegistrationStatus status);

    long countByPeriodIdAndStatus(UUID periodId, RegistrationStatus status);

    @Query(value = "select nextval('registration_ref_seq')", nativeQuery = true)
    long nextReferenceNumber();
}
