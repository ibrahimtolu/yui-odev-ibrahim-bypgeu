package com.yui.finance.report.service;

import com.yui.finance.account.domain.Account;
import com.yui.finance.account.repository.AccountRepository;
import com.yui.finance.auth.security.SecurityUtils;
import com.yui.finance.common.exception.ResourceNotFoundException;
import com.yui.finance.report.dto.AccountReportResponse;
import com.yui.finance.report.dto.PeriodicReportItemResponse;
import com.yui.finance.report.dto.ReportPeriod;
import com.yui.finance.report.dto.SummaryReportResponse;
import com.yui.finance.report.repository.ReportRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

    private final ReportRepository reportRepository;
    private final AccountRepository accountRepository;
    private final SecurityUtils securityUtils;

    public ReportService(
            ReportRepository reportRepository,
            AccountRepository accountRepository,
            SecurityUtils securityUtils
    ) {
        this.reportRepository = reportRepository;
        this.accountRepository = accountRepository;
        this.securityUtils = securityUtils;
    }

    @Transactional(readOnly = true)
    public SummaryReportResponse getSummaryReport(Long accountId, Instant from, Instant to) {
        Long customerScope = resolveScope(accountId);
        ReportRepository.FlowTotals flows = reportRepository.fetchFlowTotals(accountId, customerScope, from, to);
        ReportRepository.StatusCounts counts = reportRepository.fetchStatusCounts(accountId, customerScope, from, to);

        double successRate = counts.total() == 0
                ? 0.0
                : Math.round(((double) counts.success() / counts.total()) * 10000.0) / 100.0;

        return new SummaryReportResponse(
                flows.inflow(),
                flows.outflow(),
                flows.inflow().subtract(flows.outflow()),
                counts.total(),
                counts.success(),
                counts.failed(),
                counts.pending(),
                successRate
        );
    }

    @Transactional(readOnly = true)
    public List<PeriodicReportItemResponse> getPeriodicReport(
            ReportPeriod period,
            Long accountId,
            Instant from,
            Instant to
    ) {
        Long customerScope = resolveScope(accountId);
        return reportRepository.fetchPeriodicReport(period, accountId, customerScope, from, to);
    }

    @Transactional(readOnly = true)
    public AccountReportResponse getAccountReport(Long accountId, Instant from, Instant to) {
        Account account = accountRepository.findByIdWithCustomer(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Hesap bulunamadi. ID: " + accountId));
        securityUtils.requireOwnerOrAdmin(account.getCustomer().getId());

        ReportRepository.FlowTotals flows = reportRepository.fetchFlowTotals(accountId, null, from, to);
        ReportRepository.StatusCounts counts = reportRepository.fetchStatusCounts(accountId, null, from, to);

        return new AccountReportResponse(
                account.getId(),
                account.getIban(),
                account.getAccountName(),
                account.getCurrency(),
                account.getStatus(),
                account.getBalance(),
                flows.inflow(),
                flows.outflow(),
                flows.inflow().subtract(flows.outflow()),
                counts.total(),
                counts.success(),
                counts.failed()
        );
    }

    private Long resolveScope(Long accountId) {
        if (accountId != null) {
            Account account = accountRepository.findByIdWithCustomer(accountId)
                    .orElseThrow(() -> new ResourceNotFoundException("Hesap bulunamadi. ID: " + accountId));
            securityUtils.requireOwnerOrAdmin(account.getCustomer().getId());
            return null;
        }
        return securityUtils.isAdmin() ? null : securityUtils.getCurrentUser().getCustomerId();
    }
}
