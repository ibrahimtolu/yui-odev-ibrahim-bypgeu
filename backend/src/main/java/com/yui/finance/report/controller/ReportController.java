package com.yui.finance.report.controller;

import com.yui.finance.report.dto.AccountReportResponse;
import com.yui.finance.report.dto.PeriodicReportItemResponse;
import com.yui.finance.report.dto.ReportPeriod;
import com.yui.finance.report.dto.SummaryReportResponse;
import com.yui.finance.report.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports", description = "Toplam giris/cikis, donemsel (gunluk/haftalik/aylik), hesap bazli ve basari istatistigi raporlari")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/summary")
    @Operation(summary = "Toplam para giris/cikis ve basarili/basarisiz islem istatistiklerini doner")
    public ResponseEntity<SummaryReportResponse> getSummary(
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        return ResponseEntity.ok(reportService.getSummaryReport(accountId, from, to));
    }

    @GetMapping("/periodic")
    @Operation(summary = "Gunluk, haftalik veya aylik islem raporlarini doner")
    public ResponseEntity<List<PeriodicReportItemResponse>> getPeriodic(
            @RequestParam(defaultValue = "DAILY") ReportPeriod period,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        return ResponseEntity.ok(reportService.getPeriodicReport(period, accountId, from, to));
    }

    @GetMapping("/accounts/{accountId}")
    @Operation(summary = "Hesap bazli finansal hareket ozet raporunu doner")
    public ResponseEntity<AccountReportResponse> getAccountReport(
            @PathVariable Long accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        return ResponseEntity.ok(reportService.getAccountReport(accountId, from, to));
    }
}
