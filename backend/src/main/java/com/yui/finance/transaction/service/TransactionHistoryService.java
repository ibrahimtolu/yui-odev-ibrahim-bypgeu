package com.yui.finance.transaction.service;

import com.yui.finance.account.domain.Account;
import com.yui.finance.account.repository.AccountRepository;
import com.yui.finance.auth.security.AuthenticatedUser;
import com.yui.finance.auth.security.SecurityUtils;
import com.yui.finance.common.dto.PageResponse;
import com.yui.finance.common.exception.AccessDeniedBusinessException;
import com.yui.finance.common.exception.ResourceNotFoundException;
import com.yui.finance.transaction.domain.AccountEntry;
import com.yui.finance.transaction.domain.EntryType;
import com.yui.finance.transaction.domain.Transaction;
import com.yui.finance.transaction.dto.AccountHistoryItemResponse;
import com.yui.finance.transaction.dto.TransactionDetailResponse;
import com.yui.finance.transaction.dto.TransactionFilter;
import com.yui.finance.transaction.dto.TransactionResponse;
import com.yui.finance.transaction.repository.AccountEntryRepository;
import com.yui.finance.transaction.repository.TransactionRepository;
import com.yui.finance.transaction.repository.TransactionSpecifications;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides paginated, filtered transaction history queries and detailed ledger inspection.
 */
@Service
public class TransactionHistoryService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final AccountEntryRepository accountEntryRepository;
    private final SecurityUtils securityUtils;

    public TransactionHistoryService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            AccountEntryRepository accountEntryRepository,
            SecurityUtils securityUtils
    ) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.accountEntryRepository = accountEntryRepository;
        this.securityUtils = securityUtils;
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountHistoryItemResponse> getAccountHistory(
            Long accountId,
            TransactionFilter filter,
            Pageable pageable
    ) {
        Account account = accountRepository.findByIdWithCustomer(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Hesap bulunamadi. ID: " + accountId));
        securityUtils.requireOwnerOrAdmin(account.getCustomer().getId());

        Page<Transaction> page = transactionRepository.findAll(
                TransactionSpecifications.matching(accountId, null, filter),
                pageable
        );

        Map<Long, BigDecimal> balanceAfterByTxId = loadBalanceAfterMap(page.getContent(), accountId);
        Page<AccountHistoryItemResponse> mapped = page.map(tx -> toHistoryItem(tx, accountId, balanceAfterByTxId.get(tx.getId())));
        return PageResponse.from(mapped);
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> listTransactions(TransactionFilter filter, Pageable pageable) {
        Long customerScope = null;
        if (!securityUtils.isAdmin()) {
            customerScope = securityUtils.getCurrentUser().getCustomerId();
            if (customerScope == null) {
                return new PageResponse<>(List.of(), pageable.getPageNumber(), pageable.getPageSize(), 0, 0, true, true);
            }
        }
        Page<TransactionResponse> page = transactionRepository
                .findAll(TransactionSpecifications.matching(null, customerScope, filter), pageable)
                .map(TransactionResponse::from);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public TransactionDetailResponse getTransactionDetail(String referenceNo) {
        Transaction tx = transactionRepository.findByReferenceNoWithAccounts(referenceNo)
                .orElseThrow(() -> new ResourceNotFoundException("Islem bulunamadi: " + referenceNo));
        enforceTransactionVisibility(tx);

        List<TransactionDetailResponse.LedgerLegResponse> entries = accountEntryRepository
                .findByTransactionId(tx.getId())
                .stream()
                .map(entry -> new TransactionDetailResponse.LedgerLegResponse(
                        entry.getAccount().getId(),
                        entry.getAccount().getIban(),
                        entry.getEntryType(),
                        entry.getAmount(),
                        entry.getBalanceAfter()
                ))
                .toList();

        return new TransactionDetailResponse(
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
                tx.getCompletedAt(),
                entries
        );
    }

    private Map<Long, BigDecimal> loadBalanceAfterMap(List<Transaction> transactions, Long accountId) {
        if (transactions.isEmpty()) {
            return Map.of();
        }
        List<Long> txIds = transactions.stream().map(Transaction::getId).toList();
        return accountEntryRepository.findByTransactionIdIn(txIds).stream()
                .filter(entry -> entry.getAccount().getId().equals(accountId))
                .collect(Collectors.toMap(
                        entry -> entry.getTransaction().getId(),
                        AccountEntry::getBalanceAfter,
                        (first, second) -> second
                ));
    }

    private AccountHistoryItemResponse toHistoryItem(Transaction tx, Long accountId, BigDecimal balanceAfter) {
        boolean isIncoming = tx.getTargetAccount() != null && tx.getTargetAccount().getId().equals(accountId);
        EntryType direction = isIncoming ? EntryType.CREDIT : EntryType.DEBIT;
        String counterpartyIban = isIncoming
                ? (tx.getSourceAccount() != null ? tx.getSourceAccount().getIban() : null)
                : (tx.getTargetAccount() != null ? tx.getTargetAccount().getIban() : null);

        return new AccountHistoryItemResponse(
                tx.getId(),
                tx.getReferenceNo(),
                tx.getTransactionType(),
                direction,
                counterpartyIban,
                tx.getAmount(),
                balanceAfter,
                tx.getStatus(),
                tx.getFailureReason(),
                tx.getDescription(),
                tx.getCreatedAt(),
                tx.getCompletedAt()
        );
    }

    private void enforceTransactionVisibility(Transaction tx) {
        AuthenticatedUser currentUser = securityUtils.getCurrentUser();
        if (securityUtils.isAdmin()) {
            return;
        }
        Long customerId = currentUser.getCustomerId();
        boolean ownsSource = tx.getSourceAccount() != null
                && tx.getSourceAccount().getCustomer().getId().equals(customerId);
        boolean ownsTarget = tx.getTargetAccount() != null
                && tx.getTargetAccount().getCustomer().getId().equals(customerId);

        if (!ownsSource && !ownsTarget) {
            throw new AccessDeniedBusinessException("Bu islem detayini goruntuleme yetkiniz yok.");
        }
    }
}
