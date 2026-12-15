package com.yui.finance.transaction.dto;

import com.yui.finance.transaction.domain.EntryType;
import com.yui.finance.transaction.domain.TransactionStatus;
import com.yui.finance.transaction.domain.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record TransactionDetailResponse(
        Long id,
        String referenceNo,
        TransactionType transactionType,
        Long sourceAccountId,
        String sourceIban,
        Long targetAccountId,
        String targetIban,
        BigDecimal amount,
        TransactionStatus status,
        String failureReason,
        String description,
        Instant createdAt,
        Instant completedAt,
        List<LedgerLegResponse> entries
) {
    public record LedgerLegResponse(
            Long accountId,
            String iban,
            EntryType entryType,
            BigDecimal amount,
            BigDecimal balanceAfter
    ) {
    }
}
