package com.dbu.noncafe.registration;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Metadata only. The file itself is AES-GCM encrypted on disk under a random name (see DocumentStorage). */
@Entity
@Table(name = "registration_documents")
public class RegistrationDocument {
    @Id public UUID id;
    @Column(name = "registration_id", nullable = false) public UUID registrationId;
    @Column(name = "display_name", nullable = false) public String displayName;
    @Column(name = "detected_type", nullable = false) public String detectedType; // PDF | JPEG | PNG, from the file CONTENT
    @Column(name = "size_bytes", nullable = false) public long sizeBytes;
    @Column(nullable = false) public String sha256;
    @Column(name = "stored_name", nullable = false, unique = true) public String storedName;
    @Column(name = "uploaded_at", nullable = false) public Instant uploadedAt;
    @Column(nullable = false) public boolean superseded;

    public RegistrationDocument() {}
}
