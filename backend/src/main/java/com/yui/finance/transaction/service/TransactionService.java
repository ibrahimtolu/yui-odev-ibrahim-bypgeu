package com.yui.finance.transaction.service;

import com.yui.finance.account.domain.Account;
import com.yui.finance.account.repository.AccountRepository;
import com.yui.finance.auth.security.SecurityUtils;
import com.yui.finance.common.exception.BusinessException;
import com.yui.finance.common.exception.ResourceNotFoundException;
import com.yui.finance.transaction.domain.Transaction;
import com.yui.finance.transaction.domain.TransactionType;
import com.yui.finance.transaction.dto.DepositRequest;
import com.yui.finance.transaction.dto.TransactionResponse;
import com.yui.finance.transaction.dto.TransferRequest;
import com.yui.finance.transaction.dto.WithdrawRequest;
import com.yui.finance.transaction.repository.TransactionRepository;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import java.util.function.LongFunction;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Orchestrates financial operations (deposit, withdraw, transfer), ownership authorization,
 * idempotency handling, and failure audit persistence.
 */
@Service
public class TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionStatusService statusService;
    private final TransactionExecutionService executionService;
    private final SecurityUtils securityUtils;

    public TransactionService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            TransactionStatusService statusService,
            TransactionExecutionService executionService,
            SecurityUtils securityUtils
    ) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.statusService = statusService;
        this.executionService = executionService;
        this.securityUtils = securityUtils;
    }

    public TransactionResponse deposit(DepositRequest request, String idempotencyKey) {
        Optional<TransactionResponse> existing = findExistingIdempotent(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        Account target = findAccountWithCustomer(request.accountId(), "Hesap bulunamadi. ID: " + request.accountId());
        securityUtils.requireOwnerOrAdmin(target.getCustomer().getId());

        return executeWithAudit(
                TransactionType.DEPOSIT,
                null,
                target.getId(),
                request.amount(),
                request.description(),
                idempotencyKey,
                txId -> executionService.executeDeposit(txId, target.getId(), request.amount(), request.expectedVersion())
        );
    }

    public TransactionResponse withdraw(WithdrawRequest request, String idempotencyKey) {
        Optional<TransactionResponse> existing = findExistingIdempotent(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        Account source = findAccountWithCustomer(request.accountId(), "Hesap bulunamadi. ID: " + request.accountId());
        securityUtils.requireOwnerOrAdmin(source.getCustomer().getId());

        return executeWithAudit(
                TransactionType.WITHDRAW,
                source.getId(),
                null,
                request.amount(),
                request.description(),
                idempotencyKey,
                txId -> executionService.executeWithdraw(txId, source.getId(), request.amount(), request.expectedVersion())
        );
    }

    public TransactionResponse transfer(TransferRequest request, String idempotencyKey) {
        Optional<TransactionResponse> existing = findExistingIdempotent(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        Account source = findAccountWithCustomer(
                request.sourceAccountId(),
                "Gonderen hesap bulunamadi. ID: " + request.sourceAccountId()
        );
        securityUtils.requireOwnerOrAdmin(source.getCustomer().getId());

        Account target = resolveTargetAccount(request);
        if (source.getId().equals(target.getId())) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "SAME_ACCOUNT_TRANSFER",
                    "Gonderen ve alici hesap ayni olamaz."
            );
        }

        return executeWithAudit(
                TransactionType.TRANSFER,
                source.getId(),
                target.getId(),
                request.amount(),
                request.description(),
                idempotencyKey,
                txId -> executionService.executeTransfer(
                        txId, source.getId(), target.getId(), request.amount(), request.expectedVersion()
                )
        );
    }

    private TransactionResponse executeWithAudit(
            TransactionType type,
            Long sourceAccountId,
            Long targetAccountId,
            BigDecimal amount,
            String description,
            String idempotencyKey,
            LongFunction<TransactionResponse> action
    ) {
        Transaction pendingTx;
        try {
            pendingTx = statusService.createPending(
                    type, sourceAccountId, targetAccountId, amount, description, idempotencyKey
            );
        } catch (DataIntegrityViolationException ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                return transactionRepository.findByIdempotencyKeyWithAccounts(idempotencyKey.trim())
                        .map(TransactionResponse::from)
                        .orElseThrow(() -> ex);
            }
            throw ex;
        }

        try {
            return action.apply(pendingTx.getId());
        } catch (BusinessException ex) {
            statusService.markFailed(pendingTx.getId(), ex.getMessage());
            throw ex;
        } catch (RuntimeException ex) {
            statusService.markFailed(pendingTx.getId(), "Beklenmeyen islem hatasi: " + ex.getMessage());
            throw ex;
        }
    }

    private Optional<TransactionResponse> findExistingIdempotent(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Optional.empty();
        }
        return transactionRepository.findByIdempotencyKeyWithAccounts(idempotencyKey.trim())
                .map(TransactionResponse::from);
    }

    private Account findAccountWithCustomer(Long accountId, String notFoundMessage) {
        return accountRepository.findByIdWithCustomer(accountId)
                .orElseThrow(() -> new ResourceNotFoundException(notFoundMessage));
    }

    private Account resolveTargetAccount(TransferRequest request) {
        if (request.targetAccountId() != null) {
            return findAccountWithCustomer(
                    request.targetAccountId(),
                    "Alici hesap bulunamadi. ID: " + request.targetAccountId()
            );
        }
        if (request.targetIban() != null && !request.targetIban().isBlank()) {
            String normalizedIban = request.targetIban().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
            return accountRepository.findByIbanWithCustomer(normalizedIban)
                    .orElseThrow(() -> new ResourceNotFoundException("Alici IBAN bulunamadi: " + normalizedIban));
        }
        throw new BusinessException(
                HttpStatus.BAD_REQUEST,
                "TARGET_ACCOUNT_REQUIRED",
                "Alici hesap ID veya hedef IBAN alanlarindan biri zorunludur."
        );
    }
}
