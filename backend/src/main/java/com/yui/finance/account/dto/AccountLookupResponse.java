package com.yui.finance.account.dto;

import com.yui.finance.account.domain.Account;
import com.yui.finance.account.domain.AccountStatus;

/**
 * Minimal recipient summary returned when validating an IBAN before transfer without exposing account balance.
 */
public record AccountLookupResponse(
        Long id,
        String iban,
        String accountName,
        String customerFullName,
        String currency,
        AccountStatus status
) {
    public static AccountLookupResponse from(Account account) {
        return new AccountLookupResponse(
                account.getId(),
                account.getIban(),
                account.getAccountName(),
                account.getCustomer().getFirstName() + " " + account.getCustomer().getLastName(),
                account.getCurrency(),
                account.getStatus()
        );
    }
}
