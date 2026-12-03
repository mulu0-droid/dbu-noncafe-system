package com.dbu.noncafe.eligibility;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "registration_periods")
public class RegistrationPeriod {
    @Id public UUID id;
    @Column(nullable = false) public String name;
    @Column(name = "semester_label", nullable = false) public String semesterLabel;
    @Column(name = "opens_at", nullable = false) public Instant opensAt;
    @Column(name = "closes_at", nullable = false) public Instant closesAt;
    @Column(name = "created_by", nullable = false) public String createdBy;
    @Column(name = "created_at", nullable = false) public Instant createdAt;

    protected RegistrationPeriod() {}

    public RegistrationPeriod(UUID id, String name, String semesterLabel, Instant opensAt, Instant closesAt,
                              String createdBy, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.semesterLabel = semesterLabel;
        this.opensAt = opensAt;
        this.closesAt = closesAt;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public boolean isOpenAt(Instant now) {
        return !now.isBefore(opensAt) && now.isBefore(closesAt);
    }
}
