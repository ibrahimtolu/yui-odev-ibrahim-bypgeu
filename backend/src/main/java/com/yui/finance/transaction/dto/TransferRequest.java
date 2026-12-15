package com.yui.finance.transaction.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record TransferRequest(
        @NotNull(message = "Gonderen hesap ID zorunludur.")
        Long sourceAccountId,

        Long targetAccountId,

        @Size(max = 34, message = "Gecersiz IBAN uzunlugu.")
        String targetIban,

        @NotNull(message = "Transfer tutari zorunludur.")
        @DecimalMin(value = "0.01", message = "Transfer tutari en az 0.01 olmalidir.")
        @Digits(integer = 15, fraction = 2, message = "Tutar en fazla 15 tam ve 2 ondalik basamak icerebilir.")
        BigDecimal amount,

        @Size(max = 255, message = "Aciklama en fazla 255 karakter olabilir.")
        String description,

        Long expectedVersion
) {
    public TransferRequest(
            Long sourceAccountId,
            Long targetAccountId,
            String targetIban,
            BigDecimal amount,
            String description
    ) {
        this(sourceAccountId, targetAccountId, targetIban, amount, description, null);
    }
}
