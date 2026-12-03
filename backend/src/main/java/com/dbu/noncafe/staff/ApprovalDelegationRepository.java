package com.dbu.noncafe.staff;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalDelegationRepository extends JpaRepository<ApprovalDelegation, UUID> {
    Optional<ApprovalDelegation> findFirstByDelegateIdAndRevokedAtIsNullAndValidFromLessThanEqualAndValidUntilGreaterThan(
            UUID delegateId, Instant now1, Instant now2);

    List<ApprovalDelegation> findAllByOrderByCreatedAtDesc();
}
