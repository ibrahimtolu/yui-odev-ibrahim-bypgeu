package com.yui.finance.transaction.service;

import com.yui.finance.account.repository.AccountRepository;
import com.yui.finance.common.exception.ResourceNotFoundException;
import com.yui.finance.transaction.domain.Transaction;
import com.yui.finance.transaction.domain.TransactionStatus;
import com.yui.finance.transaction.domain.TransactionType;
import com.yui.finance.transaction.repository.TransactionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages isolated {@code REQUIRES_NEW} transaction lifecycle state transitions so {@code PENDING}
 * and {@code FAILED} audit records survive rollbacks of the main balance-mutation transaction.
 */
@Service
public class TransactionStatusService {

    private static final DateTimeFormatter REF_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;

    public TransactionStatusService(
            TransactionRepository transactionRepository,
            AccountRepository accountRepository
    ) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Transaction createPending(
            TransactionType type,
            Long sourceAccountId,
            Long targetAccountId,
            BigDecimal amount,
            String description,
            String idempotencyKey
    ) {
        Transaction tx = new Transaction();
        tx.setReferenceNo(generateReferenceNo());
        tx.setTransactionType(type);
        if (sourceAccountId != null) {
            tx.setSourceAccount(accountRepository.getReferenceById(sourceAccountId));
        }
        if (targetAccountId != null) {
            tx.setTargetAccount(accountRepository.getReferenceById(targetAccountId));
        }
        tx.setAmount(amount);
        tx.setStatus(TransactionStatus.PENDING);
        tx.setDescription(description != null ? description.trim() : null);
        tx.setIdempotencyKey(idempotencyKey != null && !idempotencyKey.isBlank() ? idempotencyKey.trim() : null);
        return transactionRepository.saveAndFlush(tx);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(Long transactionId, String reason) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Islem kaydi bulunamadi. ID: " + transactionId));
        tx.setStatus(TransactionStatus.FAILED);
        tx.setFailureReason(truncate(reason, 500));
        tx.setCompletedAt(Instant.now());
        transactionRepository.save(tx);
    }

    private String generateReferenceNo() {
        String datePart = REF_DATE_FORMAT.format(Instant.now());
        String randomPart = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "TXN-" + datePart + "-" + randomPart;
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
