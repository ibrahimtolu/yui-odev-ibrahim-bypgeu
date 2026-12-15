package com.yui.finance.account.dto;

import com.yui.finance.account.domain.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateAccountStatusRequest(
        @NotNull(message = "Hesap durumu zorunludur.")
        AccountStatus status
) {
}
