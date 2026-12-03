package com.dbu.noncafe.registration;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Append-only status history (database trigger blocks UPDATE and DELETE). */
@Entity
@Table(name = "registration_history")
public class RegistrationHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "registration_id", nullable = false) public UUID registrationId;
    @Column(name = "from_status") public String fromStatus;
    @Column(name = "to_status", nullable = false) public String toStatus;
    @Column(name = "actor_type", nullable = false) public String actorType;
    @Column(name = "actor_id", nullable = false) public String actorId;
    @Column public String reason;
    @Column(nullable = false) public Instant at;

    public RegistrationHistory() {}

    public RegistrationHistory(UUID registrationId, String from, String to, String actorType, String actorId,
                               String reason, Instant at) {
        this.registrationId = registrationId;
        this.fromStatus = from;
        this.toStatus = to;
        this.actorType = actorType;
        this.actorId = actorId;
        this.reason = reason;
        this.at = at;
    }
}
