package com.dbu.noncafe.notification;

import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** In-app notifications for students (email notifications are not built). The frontend maps `type` to text. */
@Service
public class NotificationService {
    public static final String SUBMITTED = "SUBMITTED";
    public static final String CORRECTION_REQUIRED = "CORRECTION_REQUIRED";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";
    public static final String NON_CAFE_ACTIVE = "NON_CAFE_ACTIVE";

    public record NotificationDto(String id, String type, String reference, Instant createdAt, boolean read) {}

    private final NotificationRepository repository;
    private final Clock clock;

    public NotificationService(NotificationRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Joins the caller's transaction on purpose: no notification without the change that caused it. */
    @Transactional
    public void notify(String studentId, String type, String reference) {
        repository.save(new Notification(UUID.randomUUID(), studentId, type, reference, clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> list(String studentId) {
        return repository.findTop50ByStudentIdOrderByCreatedAtDesc(studentId).stream()
                .map(n -> new NotificationDto(n.id.toString(), n.type, n.registrationReference, n.createdAt, n.readAt != null))
                .toList();
    }

    @Transactional
    public void markRead(String studentId, UUID id) {
        Notification n = repository.findByIdAndStudentId(id, studentId) // only your own
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (n.readAt == null) {
            n.readAt = clock.instant();
        }
    }
}
