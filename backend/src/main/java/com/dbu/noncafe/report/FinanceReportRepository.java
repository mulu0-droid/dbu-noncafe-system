package com.dbu.noncafe.report;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinanceReportRepository extends JpaRepository<FinanceReport, UUID> {
    List<FinanceReport> findAllByOrderByGeneratedAtDesc();

    List<FinanceReport> findByStatusOrderByGeneratedAtDesc(String status);
}
