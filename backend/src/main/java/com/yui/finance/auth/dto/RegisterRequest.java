package com.yui.finance.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Self-registration request payload creating both user credentials and a linked customer profile.
 */
public record RegisterRequest(
        @NotBlank(message = "Ad alani zorunludur.")
        @Size(max = 80, message = "Ad en fazla 80 karakter olabilir.")
        String firstName,

        @NotBlank(message = "Soyad alani zorunludur.")
        @Size(max = 80, message = "Soyad en fazla 80 karakter olabilir.")
        String lastName,

        @NotBlank(message = "T.C. kimlik numarasi zorunludur.")
        @Pattern(regexp = "^[1-9][0-9]{10}$", message = "T.C. kimlik numarasi 11 haneli rakam olmali ve 0 ile baslamamalidir.")
        String nationalId,

        @NotBlank(message = "E-posta alani zorunludur.")
        @Email(message = "Gecerli bir e-posta adresi giriniz.")
        @Size(max = 150, message = "E-posta en fazla 150 karakter olabilir.")
        String email,

        @NotBlank(message = "Telefon numarasi zorunludur.")
        @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "Gecerli bir telefon numarasi giriniz.")
        String phone,

        @NotBlank(message = "Sifre alani zorunludur.")
        @Size(min = 6, max = 64, message = "Sifre 6 ile 64 karakter arasinda olmalidir.")
        String password
) {
}
