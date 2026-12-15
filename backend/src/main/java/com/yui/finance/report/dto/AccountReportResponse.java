package com.yui.finance.report.dto;

import com.yui.finance.account.domain.AccountStatus;
import java.math.BigDecimal;

public record AccountReportResponse(
        Long accountId,
        String iban,
        String accountName,
        String currency,
        AccountStatus status,
        BigDecimal currentBalance,
        BigDecimal totalInflow,
        BigDecimal totalOutflow,
        BigDecimal netFlow,
        long totalTransactions,
        long successCount,
        long failedCount
) {
}
