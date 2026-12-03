package com.dbu.noncafe.eligibility;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistrationPeriodRepository extends JpaRepository<RegistrationPeriod, UUID> {
    Optional<RegistrationPeriod> findFirstByOpensAtLessThanEqualAndClosesAtGreaterThanOrderByOpensAtDesc(Instant a, Instant b);

    List<RegistrationPeriod> findAllByOrderByOpensAtDesc();

    boolean existsByOpensAtLessThanAndClosesAtGreaterThan(Instant closesAt, Instant opensAt); // overlap check
}
