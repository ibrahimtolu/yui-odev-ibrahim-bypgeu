package com.yui.finance.transaction.controller;

import com.yui.finance.transaction.dto.DepositRequest;
import com.yui.finance.transaction.dto.TransactionResponse;
import com.yui.finance.transaction.dto.TransferRequest;
import com.yui.finance.transaction.dto.WithdrawRequest;
import com.yui.finance.transaction.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transactions")
@Tag(name = "Transactions", description = "Para yukleme, para cekme ve hesaplar arasi transfer islemleri")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping("/deposit")
    @Operation(summary = "Hesaba para yukler")
    public ResponseEntity<TransactionResponse> deposit(
            @Valid @RequestBody DepositRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(transactionService.deposit(request, idempotencyKey));
    }

    @PostMapping("/withdraw")
    @Operation(summary = "Hesaptan para ceker")
    public ResponseEntity<TransactionResponse> withdraw(
            @Valid @RequestBody WithdrawRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(transactionService.withdraw(request, idempotencyKey));
    }

    @PostMapping("/transfer")
    @Operation(summary = "Iki hesap arasinda (IBAN veya Hesap ID ile) para transferi gerceklestirir")
    public ResponseEntity<TransactionResponse> transfer(
            @Valid @RequestBody TransferRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(transactionService.transfer(request, idempotencyKey));
    }
}
