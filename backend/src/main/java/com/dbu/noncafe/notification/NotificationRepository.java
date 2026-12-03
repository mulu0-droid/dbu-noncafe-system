package com.dbu.noncafe.notification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findTop50ByStudentIdOrderByCreatedAtDesc(String studentId);

    Optional<Notification> findByIdAndStudentId(UUID id, String studentId);
}
