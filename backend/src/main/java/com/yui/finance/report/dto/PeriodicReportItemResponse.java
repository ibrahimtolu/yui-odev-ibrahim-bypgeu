package com.yui.finance.report.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PeriodicReportItemResponse(
        Instant periodStart,
        BigDecimal inflow,
        BigDecimal outflow,
        BigDecimal netFlow,
        long transactionCount,
        long successCount,
        long failedCount
) {
}
