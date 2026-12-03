package com.dbu.noncafe.terms;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "terms_versions")
public class TermsVersion {
    @Id public UUID id;
    @Column(nullable = false, unique = true) public int version;
    @Column(nullable = false) public String title;
    @Column(name = "content_json", nullable = false) public String contentJson;
    @Column(name = "published_by", nullable = false) public String publishedBy;
    @Column(name = "published_at", nullable = false) public Instant publishedAt;

    protected TermsVersion() {}

    public TermsVersion(UUID id, int version, String title, String contentJson, String publishedBy, Instant publishedAt) {
        this.id = id;
        this.version = version;
        this.title = title;
        this.contentJson = contentJson;
        this.publishedBy = publishedBy;
        this.publishedAt = publishedAt;
    }
}
