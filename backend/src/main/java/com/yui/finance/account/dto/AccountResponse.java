package com.yui.finance.account.dto;

import com.yui.finance.account.domain.Account;
import com.yui.finance.account.domain.AccountStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(
        Long id,
        Long customerId,
        String customerNo,
        String customerFullName,
        String iban,
        String accountName,
        String currency,
        BigDecimal balance,
        AccountStatus status,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getCustomer().getId(),
                account.getCustomer().getCustomerNo(),
                account.getCustomer().getFirstName() + " " + account.getCustomer().getLastName(),
                account.getIban(),
                account.getAccountName(),
                account.getCurrency(),
                account.getBalance(),
                account.getStatus(),
                account.getVersion(),
                account.getCreatedAt(),
                account.getUpdatedAt()
        );
    }
}
