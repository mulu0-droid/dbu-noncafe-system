package com.dbu.noncafe.report;

import java.util.List;

/** The single table both exports are built from: this is what keeps Excel and PDF consistent. */
public record ReportTable(List<String> headers, List<List<String>> rows) {}
