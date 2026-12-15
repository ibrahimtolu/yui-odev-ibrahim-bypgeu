package com.yui.finance.report.dto;

import java.math.BigDecimal;

public record SummaryReportResponse(
        BigDecimal totalInflow,
        BigDecimal totalOutflow,
        BigDecimal netFlow,
        long totalTransactions,
        long successCount,
        long failedCount,
        long pendingCount,
        double successRatePercent
) {
}
