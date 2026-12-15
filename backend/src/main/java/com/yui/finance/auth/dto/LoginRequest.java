package com.yui.finance.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Login request payload.
 */
public record LoginRequest(
        @NotBlank(message = "E-posta alani zorunludur.")
        @Email(message = "Gecerli bir e-posta adresi giriniz.")
        String email,

        @NotBlank(message = "Sifre alani zorunludur.")
        String password
) {
}
