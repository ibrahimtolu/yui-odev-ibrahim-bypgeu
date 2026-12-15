package com.yui.finance.transaction.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.yui.finance.account.domain.Account;
import com.yui.finance.account.domain.AccountStatus;
import com.yui.finance.account.repository.AccountRepository;
import com.yui.finance.auth.security.SecurityUtils;
import com.yui.finance.common.exception.BusinessException;
import com.yui.finance.customer.domain.Customer;
import com.yui.finance.transaction.domain.Transaction;
import com.yui.finance.transaction.domain.TransactionStatus;
import com.yui.finance.transaction.domain.TransactionType;
import com.yui.finance.transaction.dto.TransactionResponse;
import com.yui.finance.transaction.dto.TransferRequest;
import com.yui.finance.transaction.repository.TransactionRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TransactionStatusService statusService;

    @Mock
    private TransactionExecutionService executionService;

    @Mock
    private SecurityUtils securityUtils;

    @InjectMocks
    private TransactionService transactionService;

    @Test
    void transfer_shouldRejectSameAccountTransfer() {
        Account account = buildAccount(1L, 10L, "TR110006100000000000000001");
        when(accountRepository.findByIdWithCustomer(1L)).thenReturn(Optional.of(account));

        TransferRequest request = new TransferRequest(1L, 1L, null, new BigDecimal("100.00"), "Self transfer");

        assertThatThrownBy(() -> transactionService.transfer(request, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ayni olamaz");

        verify(statusService, never()).createPending(any(), any(), any(), any(), any(), any());
    }

    @Test
    void transfer_shouldMarkFailedWhenExecutionThrowsBusinessException() {
        Account source = buildAccount(1L, 10L, "TR110006100000000000000001");
        Account target = buildAccount(2L, 20L, "TR220006100000000000000002");

        when(accountRepository.findByIdWithCustomer(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findByIbanWithCustomer("TR220006100000000000000002")).thenReturn(Optional.of(target));

        Transaction pending = new Transaction();
        pending.setId(99L);
        pending.setReferenceNo("TXN-TEST-99");
        when(statusService.createPending(
                eq(TransactionType.TRANSFER), eq(1L), eq(2L), eq(new BigDecimal("500.00")), any(), any()
        )).thenReturn(pending);

        when(executionService.executeTransfer(99L, 1L, 2L, new BigDecimal("500.00"), null))
                .thenThrow(new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "INSUFFICIENT_BALANCE", "Yetersiz bakiye."));

        TransferRequest request = new TransferRequest(
                1L, null, "tr22 0006 1000 0000 0000 0000 02", new BigDecimal("500.00"), "Kira"
        );

        assertThatThrownBy(() -> transactionService.transfer(request, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Yetersiz bakiye");

        verify(statusService).markFailed(99L, "Yetersiz bakiye.");
    }

    @Test
    void transfer_shouldReturnCachedResultWhenIdempotencyKeyExists() {
        Transaction existing = new Transaction();
        existing.setId(55L);
        existing.setReferenceNo("TXN-IDEM-55");
        existing.setTransactionType(TransactionType.TRANSFER);
        existing.setAmount(new BigDecimal("250.00"));
        existing.setStatus(TransactionStatus.SUCCESS);

        when(transactionRepository.findByIdempotencyKeyWithAccounts("idem-123"))
                .thenReturn(Optional.of(existing));

        TransactionResponse response = transactionService.transfer(
                new TransferRequest(1L, 2L, null, new BigDecimal("250.00"), "Test"),
                "idem-123"
        );

        assertThat(response.referenceNo()).isEqualTo("TXN-IDEM-55");
        verify(executionService, never()).executeTransfer(any(), any(), any(), any(), any());
    }

    private Account buildAccount(Long id, Long customerId, String iban) {
        Customer customer = new Customer();
        customer.setId(customerId);
        Account account = new Account();
        account.setId(id);
        account.setCustomer(customer);
        account.setIban(iban);
        account.setStatus(AccountStatus.ACTIVE);
        return account;
    }
}
