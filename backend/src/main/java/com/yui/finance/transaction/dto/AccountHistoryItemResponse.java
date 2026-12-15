package com.yui.finance.transaction.dto;

import com.yui.finance.transaction.domain.EntryType;
import com.yui.finance.transaction.domain.TransactionStatus;
import com.yui.finance.transaction.domain.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;

public record AccountHistoryItemResponse(
        Long id,
        String referenceNo,
        TransactionType transactionType,
        EntryType direction,
        String counterpartyIban,
        BigDecimal amount,
        BigDecimal balanceAfter,
        TransactionStatus status,
        String failureReason,
        String description,
        Instant createdAt,
        Instant completedAt
) {
}
