package com.dbu.noncafe.registration;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistrationHistoryRepository extends JpaRepository<RegistrationHistory, Long> {
    List<RegistrationHistory> findByRegistrationIdOrderByAtAscIdAsc(UUID registrationId);
}
