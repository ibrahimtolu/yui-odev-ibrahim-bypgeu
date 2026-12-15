package com.yui.finance.account.controller;

import com.yui.finance.account.dto.AccountLookupResponse;
import com.yui.finance.account.dto.AccountResponse;
import com.yui.finance.account.dto.CreateAccountRequest;
import com.yui.finance.account.dto.UpdateAccountStatusRequest;
import com.yui.finance.account.service.AccountService;
import com.yui.finance.common.dto.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Accounts", description = "Hesap acma, bakiye sorgulama ve aktif/pasif durum yonetimi")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping("/accounts")
    @Operation(summary = "Musteri icin yeni hesap olusturur ve otomatik IBAN atar")
    public ResponseEntity<AccountResponse> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.createAccount(request));
    }

    @GetMapping("/accounts")
    @Operation(summary = "Yetkiye gore tum hesaplari veya kullanicinin kendi hesaplarini listeler")
    public ResponseEntity<PageResponse<AccountResponse>> listAccounts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("id").ascending());
        return ResponseEntity.ok(accountService.listAllAccounts(pageable));
    }

    @GetMapping("/accounts/{id}")
    @Operation(summary = "Hesap detayini ve mevcut bakiyeyi sorgular")
    public ResponseEntity<AccountResponse> getAccount(@PathVariable Long id) {
        return ResponseEntity.ok(accountService.getAccountById(id));
    }

    @GetMapping("/accounts/by-iban/{iban}")
    @Operation(summary = "IBAN ile alici hesap bilgilerini bakiye gostermeden dogrular")
    public ResponseEntity<AccountLookupResponse> lookupAccountByIban(@PathVariable String iban) {
        return ResponseEntity.ok(accountService.lookupByIban(iban));
    }

    @GetMapping("/customers/{customerId}/accounts")
    @Operation(summary = "Belirli bir musterinin tum hesaplarini listeler")
    public ResponseEntity<List<AccountResponse>> listCustomerAccounts(@PathVariable Long customerId) {
        return ResponseEntity.ok(accountService.listAccountsByCustomer(customerId));
    }

    @PatchMapping("/accounts/{id}/status")
    @Operation(summary = "Hesap durumunu ACTIVE veya PASSIVE olarak gunceller")
    public ResponseEntity<AccountResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAccountStatusRequest request
    ) {
        return ResponseEntity.ok(accountService.updateStatus(id, request.status()));
    }
}
