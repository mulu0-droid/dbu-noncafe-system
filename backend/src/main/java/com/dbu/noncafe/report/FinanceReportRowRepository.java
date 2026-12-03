package com.dbu.noncafe.report;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinanceReportRowRepository extends JpaRepository<FinanceReportRow, Long> {
    List<FinanceReportRow> findByReportIdOrderByRowNo(UUID reportId);
}
