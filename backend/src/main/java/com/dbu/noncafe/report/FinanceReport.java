package com.dbu.noncafe.report;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "finance_reports")
public class FinanceReport {
    public static final String GENERATED = "GENERATED";
    public static final String SUBMITTED = "SUBMITTED";

    @Id public UUID id;
    @Column(name = "period_id", nullable = false) public UUID periodId;
    @Column(name = "generated_by", nullable = false) public String generatedBy;
    @Column(name = "generated_at", nullable = false) public Instant generatedAt;
    @Column(name = "row_count", nullable = false) public int rowCount;
    @Column(nullable = false) public String status;
    @Column(name = "submitted_by") public String submittedBy;
    @Column(name = "submitted_at") public Instant submittedAt;
    @Column public String note;

    public FinanceReport() {}
}
