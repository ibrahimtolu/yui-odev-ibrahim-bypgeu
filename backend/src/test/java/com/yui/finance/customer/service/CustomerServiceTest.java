package com.yui.finance.customer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.yui.finance.auth.security.SecurityUtils;
import com.yui.finance.common.exception.BusinessException;
import com.yui.finance.customer.domain.Customer;
import com.yui.finance.customer.dto.CreateCustomerRequest;
import com.yui.finance.customer.dto.CustomerResponse;
import com.yui.finance.customer.dto.UpdateCustomerRequest;
import com.yui.finance.customer.repository.CustomerRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private SecurityUtils securityUtils;

    @InjectMocks
    private CustomerService customerService;

    @Test
    void createCustomer_shouldPersistWithNormalizedEmail() {
        CreateCustomerRequest request = new CreateCustomerRequest(
                "Ali", "Veli", "11122233344", "ALI@Example.com", "+905551234567"
        );
        when(customerRepository.existsByEmailIgnoreCase("ali@example.com")).thenReturn(false);
        when(customerRepository.existsByNationalId("11122233344")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> {
            Customer c = inv.getArgument(0);
            c.setId(10L);
            return c;
        });

        CustomerResponse response = customerService.createCustomer(request);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.email()).isEqualTo("ali@example.com");
        assertThat(response.customerNo()).startsWith("CUS-");
    }

    @Test
    void createCustomer_shouldRejectDuplicateNationalId() {
        CreateCustomerRequest request = new CreateCustomerRequest(
                "Ali", "Veli", "11122233344", "ali@example.com", "+905551234567"
        );
        when(customerRepository.existsByEmailIgnoreCase("ali@example.com")).thenReturn(false);
        when(customerRepository.existsByNationalId("11122233344")).thenReturn(true);

        assertThatThrownBy(() -> customerService.createCustomer(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("T.C. kimlik");
    }

    @Test
    void updateCustomer_shouldEnforceOwnershipCheckAndSave() {
        Customer existing = new Customer();
        existing.setId(5L);
        existing.setCustomerNo("CUS-5");
        existing.setFirstName("Old");
        existing.setLastName("Name");
        existing.setNationalId("11122233344");
        existing.setEmail("old@example.com");
        existing.setPhone("+905550000000");

        when(customerRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(customerRepository.existsByEmailIgnoreCaseAndIdNot("new@example.com", 5L)).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> inv.getArgument(0));

        CustomerResponse updated = customerService.updateCustomer(
                5L,
                new UpdateCustomerRequest("New", "Name", "NEW@example.com", "+905559998877")
        );

        verify(securityUtils).requireOwnerOrAdmin(5L);
        assertThat(updated.firstName()).isEqualTo("New");
        assertThat(updated.email()).isEqualTo("new@example.com");
    }
}
