package com.yui.finance.account.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateAccountRequest(
        Long customerId,

        @NotBlank(message = "Hesap adi zorunludur.")
        @Size(max = 100, message = "Hesap adi en fazla 100 karakter olabilir.")
        String accountName,

        @Pattern(regexp = "^(TRY|USD|EUR)$", message = "Desteklenen para birimleri: TRY, USD, EUR.")
        String currency
) {
}
