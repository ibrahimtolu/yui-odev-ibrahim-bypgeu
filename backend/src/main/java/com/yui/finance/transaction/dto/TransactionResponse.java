package com.yui.finance.transaction.dto;

import com.yui.finance.transaction.domain.Transaction;
import com.yui.finance.transaction.domain.TransactionStatus;
import com.yui.finance.transaction.domain.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(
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
        Instant completedAt
) {
    public static TransactionResponse from(Transaction tx) {
        return new TransactionResponse(
                tx.getId(),
                tx.getReferenceNo(),
                tx.getTransactionType(),
                tx.getSourceAccount() != null ? tx.getSourceAccount().getId() : null,
                tx.getSourceAccount() != null ? tx.getSourceAccount().getIban() : null,
                tx.getTargetAccount() != null ? tx.getTargetAccount().getId() : null,
                tx.getTargetAccount() != null ? tx.getTargetAccount().getIban() : null,
                tx.getAmount(),
                tx.getStatus(),
                tx.getFailureReason(),
                tx.getDescription(),
                tx.getCreatedAt(),
                tx.getCompletedAt()
        );
    }
}
