package com.yui.finance.transaction.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record WithdrawRequest(
        @NotNull(message = "Hesap ID zorunludur.")
        Long accountId,

        @NotNull(message = "Tutar zorunludur.")
        @DecimalMin(value = "0.01", message = "Islem tutari en az 0.01 olmalidir.")
        @Digits(integer = 15, fraction = 2, message = "Tutar en fazla 15 tam ve 2 ondalik basamak icerebilir.")
        BigDecimal amount,

        @Size(max = 255, message = "Aciklama en fazla 255 karakter olabilir.")
        String description,

        Long expectedVersion
) {
    public WithdrawRequest(Long accountId, BigDecimal amount, String description) {
        this(accountId, amount, description, null);
    }
}
