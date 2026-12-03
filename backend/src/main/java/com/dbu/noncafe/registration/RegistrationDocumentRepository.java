package com.dbu.noncafe.registration;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistrationDocumentRepository extends JpaRepository<RegistrationDocument, UUID> {
    List<RegistrationDocument> findByRegistrationIdAndSupersededFalseOrderByUploadedAt(UUID registrationId);

    Optional<RegistrationDocument> findByIdAndRegistrationId(UUID id, UUID registrationId);
}
