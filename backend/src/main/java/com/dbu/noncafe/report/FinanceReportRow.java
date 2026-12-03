package com.dbu.noncafe.report;

import jakarta.persistence.*;
import java.util.UUID;

/** Freezes WHICH registrations are in a report, so the Excel and the PDF always list exactly the same rows. */
@Entity
@Table(name = "finance_report_rows")
public class FinanceReportRow {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "report_id", nullable = false) public UUID reportId;
    @Column(name = "registration_id", nullable = false) public UUID registrationId;
    @Column(name = "row_no", nullable = false) public int rowNo;

    public FinanceReportRow() {}
}
