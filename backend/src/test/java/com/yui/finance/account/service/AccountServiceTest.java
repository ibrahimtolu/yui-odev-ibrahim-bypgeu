package com.yui.finance.account.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.yui.finance.account.domain.Account;
import com.yui.finance.account.domain.AccountStatus;
import com.yui.finance.account.dto.AccountLookupResponse;
import com.yui.finance.account.dto.AccountResponse;
import com.yui.finance.account.dto.CreateAccountRequest;
import com.yui.finance.account.repository.AccountRepository;
import com.yui.finance.auth.security.SecurityUtils;
import com.yui.finance.customer.domain.Customer;
import com.yui.finance.customer.service.CustomerService;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerService customerService;

    @Mock
    private IbanGenerator ibanGenerator;

    @Mock
    private SecurityUtils securityUtils;

    @InjectMocks
    private AccountService accountService;

    @Test
    void createAccount_shouldInitializeZeroBalanceAndActiveStatus() {
        Customer customer = new Customer();
        customer.setId(2L);
        customer.setCustomerNo("CUS-2");
        customer.setFirstName("Ayse");
        customer.setLastName("Kaya");

        when(customerService.findEntityById(2L)).thenReturn(customer);
        when(ibanGenerator.generateTurkishIban()).thenReturn("TR120006100000000000000001");
        when(accountRepository.existsByIban("TR120006100000000000000001")).thenReturn(false);
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> {
            Account a = inv.getArgument(0);
            a.setId(15L);
            return a;
        });

        AccountResponse response = accountService.createAccount(new CreateAccountRequest(2L, "Vadesiz TL", "TRY"));

        verify(securityUtils).requireOwnerOrAdmin(2L);
        assertThat(response.id()).isEqualTo(15L);
        assertThat(response.balance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(response.iban()).isEqualTo("TR120006100000000000000001");
    }

    @Test
    void updateStatus_shouldSwitchAccountToPassive() {
        Customer customer = new Customer();
        customer.setId(2L);
        customer.setCustomerNo("CUS-2");
        customer.setFirstName("Ayse");
        customer.setLastName("Kaya");

        Account account = new Account();
        account.setId(15L);
        account.setCustomer(customer);
        account.setIban("TR120006100000000000000001");
        account.setAccountName("Vadesiz TL");
        account.setStatus(AccountStatus.ACTIVE);

        when(accountRepository.findByIdWithCustomer(15L)).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountResponse response = accountService.updateStatus(15L, AccountStatus.PASSIVE);

        assertThat(response.status()).isEqualTo(AccountStatus.PASSIVE);
    }

    @Test
    void lookupByIban_shouldNormalizeSpacesAndHideBalance() {
        Customer customer = new Customer();
        customer.setId(2L);
        customer.setFirstName("Ayse");
        customer.setLastName("Kaya");

        Account account = new Account();
        account.setId(15L);
        account.setCustomer(customer);
        account.setIban("TR120006100000000000000001");
        account.setAccountName("Vadesiz TL");
        account.setCurrency("TRY");
        account.setStatus(AccountStatus.ACTIVE);

        when(accountRepository.findByIbanWithCustomer("TR120006100000000000000001")).thenReturn(Optional.of(account));

        AccountLookupResponse response = accountService.lookupByIban("tr12 0006 1000 0000 0000 0000 01");

        assertThat(response.iban()).isEqualTo("TR120006100000000000000001");
        assertThat(response.customerFullName()).isEqualTo("Ayse Kaya");
    }
}
