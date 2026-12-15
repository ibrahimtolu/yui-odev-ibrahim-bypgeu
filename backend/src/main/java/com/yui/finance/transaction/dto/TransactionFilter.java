package com.yui.finance.transaction.dto;

import com.yui.finance.transaction.domain.TransactionStatus;
import com.yui.finance.transaction.domain.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;

public record TransactionFilter(
        Instant from,
        Instant to,
        TransactionType type,
        TransactionStatus status,
        BigDecimal minAmount,
        BigDecimal maxAmount
) {
}
