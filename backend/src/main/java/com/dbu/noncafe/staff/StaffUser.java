package com.dbu.noncafe.staff;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "staff_users")
public class StaffUser {
    @Id public UUID id;
    @Column(nullable = false) public String username;
    @Column(nullable = false) public String email;
    @Column(name = "display_name", nullable = false) public String displayName;
    @Column(name = "password_hash", nullable = false) public String passwordHash; // BCrypt only
    @Column(nullable = false) public String role;
    @Column(nullable = false) public boolean enabled = true;
    @Column(name = "must_change_password", nullable = false) public boolean mustChangePassword = true;
    @Column(name = "failed_attempts", nullable = false) public int failedAttempts;
    @Column(name = "locked_until") public Instant lockedUntil;
    @Column(name = "created_at", nullable = false) public Instant createdAt;
    @Column(name = "created_by", nullable = false) public String createdBy;
    @Column(name = "last_login_at") public Instant lastLoginAt;

    public StaffUser() {}
}
