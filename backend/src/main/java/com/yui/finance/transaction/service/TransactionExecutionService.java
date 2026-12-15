package com.yui.finance.transaction.service;

import com.yui.finance.account.domain.Account;
import com.yui.finance.account.domain.AccountStatus;
import com.yui.finance.account.repository.AccountRepository;
import com.yui.finance.common.exception.BusinessException;
import com.yui.finance.common.exception.ResourceNotFoundException;
import com.yui.finance.transaction.domain.AccountEntry;
import com.yui.finance.transaction.domain.EntryType;
import com.yui.finance.transaction.domain.Transaction;
import com.yui.finance.transaction.domain.TransactionStatus;
import com.yui.finance.transaction.dto.TransactionResponse;
import com.yui.finance.transaction.repository.AccountEntryRepository;
import com.yui.finance.transaction.repository.TransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Executes atomic balance mutations under database-level pessimistic write locks ({@code SELECT ... FOR UPDATE}).
 * Multi-account transfers always lock accounts in ascending ID order to prevent deadlocks.
 */
@Service
public class TransactionExecutionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final AccountEntryRepository accountEntryRepository;

    public TransactionExecutionService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            AccountEntryRepository accountEntryRepository
    ) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.accountEntryRepository = accountEntryRepository;
    }

    @Transactional
    public TransactionResponse executeDeposit(
            Long transactionId,
            Long targetAccountId,
            BigDecimal rawAmount,
            Long expectedVersion
    ) {
        BigDecimal amount = normalizeAmount(rawAmount);
        Account target = lockAccount(targetAccountId);
        requireExpectedVersion(target, expectedVersion);
        requireActive(target, "Hedef hesap");

        BigDecimal newBalance = target.getBalance().add(amount);
        target.setBalance(newBalance);
        accountRepository.save(target);

        Transaction tx = completeTransaction(transactionId);
        recordEntry(target, tx, EntryType.CREDIT, amount, newBalance);
        return buildResponse(tx, null, target);
    }

    @Transactional
    public TransactionResponse executeWithdraw(
            Long transactionId,
            Long sourceAccountId,
            BigDecimal rawAmount,
            Long expectedVersion
    ) {
        BigDecimal amount = normalizeAmount(rawAmount);
        Account source = lockAccount(sourceAccountId);
        requireExpectedVersion(source, expectedVersion);
        requireActive(source, "Hesap");
        requireSufficientBalance(source, amount);

        BigDecimal newBalance = source.getBalance().subtract(amount);
        source.setBalance(newBalance);
        accountRepository.save(source);

        Transaction tx = completeTransaction(transactionId);
        recordEntry(source, tx, EntryType.DEBIT, amount, newBalance);
        return buildResponse(tx, source, null);
    }

    @Transactional
    public TransactionResponse executeTransfer(
            Long transactionId,
            Long sourceAccountId,
            Long targetAccountId,
            BigDecimal rawAmount,
            Long expectedVersion
    ) {
        BigDecimal amount = normalizeAmount(rawAmount);

        // Lock accounts in deterministic ascending ID order to eliminate circular wait deadlocks.
        Long firstLockId = Math.min(sourceAccountId, targetAccountId);
        Long secondLockId = Math.max(sourceAccountId, targetAccountId);
        Account firstLocked = lockAccount(firstLockId);
        Account secondLocked = lockAccount(secondLockId);

        Account source = sourceAccountId.equals(firstLockId) ? firstLocked : secondLocked;
        Account target = targetAccountId.equals(firstLockId) ? firstLocked : secondLocked;

        requireExpectedVersion(source, expectedVersion);
        requireActive(source, "Gonderen hesap");
        requireActive(target, "Alici hesap");
        if (!source.getCurrency().equals(target.getCurrency())) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "CURRENCY_MISMATCH",
                    "Farkli para birimleri arasinda transfer desteklenmemektedir ("
                            + source.getCurrency() + " -> " + target.getCurrency() + ")."
            );
        }
        requireSufficientBalance(source, amount);

        BigDecimal sourceNewBalance = source.getBalance().subtract(amount);
        BigDecimal targetNewBalance = target.getBalance().add(amount);
        source.setBalance(sourceNewBalance);
        target.setBalance(targetNewBalance);
        accountRepository.save(source);
        accountRepository.save(target);

        Transaction tx = completeTransaction(transactionId);
        recordEntry(source, tx, EntryType.DEBIT, amount, sourceNewBalance);
        recordEntry(target, tx, EntryType.CREDIT, amount, targetNewBalance);
        return buildResponse(tx, source, target);
    }

    private Account lockAccount(Long accountId) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Hesap bulunamadi. ID: " + accountId));
    }

    private void requireExpectedVersion(Account account, Long expectedVersion) {
        if (expectedVersion != null && !expectedVersion.equals(account.getVersion())) {
            throw new BusinessException(
                    HttpStatus.CONFLICT,
                    "STALE_ACCOUNT_STATE",
                    "Hesabinizda baska bir oturumda islem yapildi. Guncel bakiyeniz yuklendi, lutfen kontrol edip tekrar deneyin."
            );
        }
    }

    private void requireActive(Account account, String label) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ACCOUNT_PASSIVE",
                    label + " pasif durumda oldugu icin islem yapilamaz."
            );
        }
    }

    private void requireSufficientBalance(Account source, BigDecimal amount) {
        if (source.getBalance().compareTo(amount) < 0) {
            throw new BusinessException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "INSUFFICIENT_BALANCE",
                    "Yetersiz bakiye. Mevcut bakiye: " + source.getBalance().setScale(2, RoundingMode.HALF_UP)
            );
        }
    }

    private BigDecimal normalizeAmount(BigDecimal rawAmount) {
        if (rawAmount == null || rawAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Islem tutari sifirdan buyuk olmalidir.");
        }
        return rawAmount.setScale(4, RoundingMode.UNNECESSARY);
    }

    private Transaction completeTransaction(Long transactionId) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Islem kaydi bulunamadi. ID: " + transactionId));
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setCompletedAt(Instant.now());
        return transactionRepository.save(tx);
    }

    private void recordEntry(
            Account account,
            Transaction tx,
            EntryType entryType,
            BigDecimal amount,
            BigDecimal balanceAfter
    ) {
        AccountEntry entry = new AccountEntry();
        entry.setAccount(account);
        entry.setTransaction(tx);
        entry.setEntryType(entryType);
        entry.setAmount(amount);
        entry.setBalanceAfter(balanceAfter);
        accountEntryRepository.save(entry);
    }

    private TransactionResponse buildResponse(Transaction tx, Account source, Account target) {
        return new TransactionResponse(
                tx.getId(),
                tx.getReferenceNo(),
                tx.getTransactionType(),
                source != null ? source.getId() : null,
                source != null ? source.getIban() : null,
                target != null ? target.getId() : null,
                target != null ? target.getIban() : null,
                tx.getAmount(),
                tx.getStatus(),
                tx.getFailureReason(),
                tx.getDescription(),
                tx.getCreatedAt(),
                tx.getCompletedAt()
        );
    }
}
