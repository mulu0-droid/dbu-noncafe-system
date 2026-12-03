package com.dbu.noncafe.terms;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TermsVersionRepository extends JpaRepository<TermsVersion, UUID> {
    Optional<TermsVersion> findFirstByOrderByVersionDesc();

    List<TermsVersion> findAllByOrderByVersionDesc();
}
