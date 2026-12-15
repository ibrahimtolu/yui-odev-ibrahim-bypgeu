package com.yui.finance.account.service;

import com.yui.finance.account.domain.Account;
import com.yui.finance.account.domain.AccountStatus;
import com.yui.finance.account.dto.AccountLookupResponse;
import com.yui.finance.account.dto.AccountResponse;
import com.yui.finance.account.dto.CreateAccountRequest;
import com.yui.finance.account.repository.AccountRepository;
import com.yui.finance.auth.security.AuthenticatedUser;
import com.yui.finance.auth.security.SecurityUtils;
import com.yui.finance.common.dto.PageResponse;
import com.yui.finance.common.exception.BusinessException;
import com.yui.finance.common.exception.ResourceNotFoundException;
import com.yui.finance.customer.domain.Customer;
import com.yui.finance.customer.service.CustomerService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final CustomerService customerService;
    private final IbanGenerator ibanGenerator;
    private final SecurityUtils securityUtils;

    public AccountService(
            AccountRepository accountRepository,
            CustomerService customerService,
            IbanGenerator ibanGenerator,
            SecurityUtils securityUtils
    ) {
        this.accountRepository = accountRepository;
        this.customerService = customerService;
        this.ibanGenerator = ibanGenerator;
        this.securityUtils = securityUtils;
    }

    @Transactional
    public AccountResponse createAccount(CreateAccountRequest request) {
        Long targetCustomerId = resolveTargetCustomerId(request.customerId());
        securityUtils.requireOwnerOrAdmin(targetCustomerId);

        Customer customer = customerService.findEntityById(targetCustomerId);
        Account account = new Account();
        account.setCustomer(customer);
        account.setIban(generateUniqueIban());
        account.setAccountName(request.accountName().trim());
        account.setCurrency(request.currency() != null && !request.currency().isBlank()
                ? request.currency().trim().toUpperCase(Locale.ROOT)
                : "TRY");
        account.setBalance(BigDecimal.ZERO);
        account.setStatus(AccountStatus.ACTIVE);

        Account saved = accountRepository.save(account);
        return AccountResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccountById(Long accountId) {
        Account account = accountRepository.findByIdWithCustomer(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Hesap bulunamadi. ID: " + accountId));
        securityUtils.requireOwnerOrAdmin(account.getCustomer().getId());
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public AccountLookupResponse lookupByIban(String rawIban) {
        String normalizedIban = rawIban.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        Account account = accountRepository.findByIbanWithCustomer(normalizedIban)
                .orElseThrow(() -> new ResourceNotFoundException("Belirtilen IBAN ile hesap bulunamadi: " + normalizedIban));
        return AccountLookupResponse.from(account);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listAccountsByCustomer(Long customerId) {
        securityUtils.requireOwnerOrAdmin(customerId);
        customerService.findEntityById(customerId);
        return accountRepository.findByCustomerIdOrderByIdAsc(customerId)
                .stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountResponse> listAllAccounts(Pageable pageable) {
        if (securityUtils.isAdmin()) {
            Page<AccountResponse> page = accountRepository.findAllWithCustomer(pageable)
                    .map(AccountResponse::from);
            return PageResponse.from(page);
        }
        Long customerId = securityUtils.getCurrentUser().getCustomerId();
        if (customerId == null) {
            return new PageResponse<>(List.of(), 0, pageable.getPageSize(), 0, 0, true, true);
        }
        List<AccountResponse> ownAccounts = accountRepository.findByCustomerIdOrderByIdAsc(customerId)
                .stream()
                .map(AccountResponse::from)
                .toList();
        return new PageResponse<>(ownAccounts, 0, Math.max(ownAccounts.size(), 1), ownAccounts.size(), 1, true, true);
    }

    @Transactional
    public AccountResponse updateStatus(Long accountId, AccountStatus newStatus) {
        Account account = accountRepository.findByIdWithCustomer(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Hesap bulunamadi. ID: " + accountId));
        securityUtils.requireOwnerOrAdmin(account.getCustomer().getId());
        account.setStatus(newStatus);
        return AccountResponse.from(accountRepository.save(account));
    }

    private Long resolveTargetCustomerId(Long requestedCustomerId) {
        if (requestedCustomerId != null) {
            return requestedCustomerId;
        }
        AuthenticatedUser currentUser = securityUtils.getCurrentUser();
        if (currentUser.getCustomerId() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "CUSTOMER_ID_REQUIRED", "Musteri ID alani zorunludur.");
        }
        return currentUser.getCustomerId();
    }

    private String generateUniqueIban() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = ibanGenerator.generateTurkishIban();
            if (!accountRepository.existsByIban(candidate)) {
                return candidate;
            }
        }
        throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "IBAN_GENERATION_FAILED", "Benzersiz IBAN uretilemedi.");
    }
}
