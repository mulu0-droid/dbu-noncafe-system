package com.dbu.noncafe.notification;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {
    @Id public UUID id;
    @Column(name = "student_id", nullable = false) public String studentId;
    @Column(nullable = false) public String type;
    @Column(name = "registration_reference") public String registrationReference;
    @Column(name = "created_at", nullable = false) public Instant createdAt;
    @Column(name = "read_at") public Instant readAt;

    protected Notification() {}

    public Notification(UUID id, String studentId, String type, String reference, Instant createdAt) {
        this.id = id;
        this.studentId = studentId;
        this.type = type;
        this.registrationReference = reference;
        this.createdAt = createdAt;
    }
}
