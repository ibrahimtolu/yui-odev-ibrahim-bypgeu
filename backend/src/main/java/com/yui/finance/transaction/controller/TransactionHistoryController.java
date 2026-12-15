package com.yui.finance.transaction.controller;

import com.yui.finance.common.dto.PageResponse;
import com.yui.finance.transaction.domain.TransactionStatus;
import com.yui.finance.transaction.domain.TransactionType;
import com.yui.finance.transaction.dto.AccountHistoryItemResponse;
import com.yui.finance.transaction.dto.TransactionDetailResponse;
import com.yui.finance.transaction.dto.TransactionFilter;
import com.yui.finance.transaction.dto.TransactionResponse;
import com.yui.finance.transaction.service.TransactionHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Transaction History", description = "Hesap bazli ve genel islem gecmisi sorgulama, filtreleme ve detay goruntuleme")
public class TransactionHistoryController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "amount", "status", "transactionType", "id");

    private final TransactionHistoryService historyService;

    public TransactionHistoryController(TransactionHistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping("/accounts/{accountId}/history")
    @Operation(summary = "Hesap bazli filtrelenebilir ve sayfalanabilir islem gecmisini getirir")
    public ResponseEntity<PageResponse<AccountHistoryItemResponse>> getAccountHistory(
            @PathVariable Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        TransactionFilter filter = new TransactionFilter(from, to, type, status, minAmount, maxAmount);
        Pageable pageable = buildPageable(page, size, sortBy, sortDir);
        return ResponseEntity.ok(historyService.getAccountHistory(accountId, filter, pageable));
    }

    @GetMapping("/transactions")
    @Operation(summary = "Yetki kapsamindaki tum islemleri filtreli ve sayfali listeler")
    public ResponseEntity<PageResponse<TransactionResponse>> listTransactions(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        TransactionFilter filter = new TransactionFilter(from, to, type, status, minAmount, maxAmount);
        Pageable pageable = buildPageable(page, size, sortBy, sortDir);
        return ResponseEntity.ok(historyService.listTransactions(filter, pageable));
    }

    @GetMapping("/transactions/{referenceNo}")
    @Operation(summary = "Benzersiz islem numarasi ile islem detaylarini ve hareket defterini getirir")
    public ResponseEntity<TransactionDetailResponse> getTransactionDetail(@PathVariable String referenceNo) {
        return ResponseEntity.ok(historyService.getTransactionDetail(referenceNo));
    }

    private Pageable buildPageable(int page, int size, String sortBy, String sortDir) {
        String safeField = ALLOWED_SORT_FIELDS.contains(sortBy) ? sortBy : "createdAt";
        Sort sort = "asc".equalsIgnoreCase(sortDir)
                ? Sort.by(safeField).ascending()
                : Sort.by(safeField).descending();
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), sort);
    }
}
