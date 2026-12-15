package com.yui.finance.customer.service;

import com.yui.finance.auth.security.AuthenticatedUser;
import com.yui.finance.auth.security.SecurityUtils;
import com.yui.finance.common.dto.PageResponse;
import com.yui.finance.common.exception.BusinessException;
import com.yui.finance.common.exception.ResourceNotFoundException;
import com.yui.finance.customer.domain.Customer;
import com.yui.finance.customer.dto.CreateCustomerRequest;
import com.yui.finance.customer.dto.CustomerResponse;
import com.yui.finance.customer.dto.UpdateCustomerRequest;
import com.yui.finance.customer.repository.CustomerRepository;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final SecurityUtils securityUtils;

    public CustomerService(CustomerRepository customerRepository, SecurityUtils securityUtils) {
        this.customerRepository = customerRepository;
        this.securityUtils = securityUtils;
    }

    @Transactional
    public CustomerResponse createCustomer(CreateCustomerRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String nationalId = request.nationalId().trim();

        if (customerRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BusinessException(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "Bu e-posta adresi ile kayitli musteri mevcut.");
        }
        if (customerRepository.existsByNationalId(nationalId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "NATIONAL_ID_ALREADY_EXISTS", "Bu T.C. kimlik numarasi ile kayitli musteri mevcut.");
        }

        Customer customer = new Customer();
        customer.setCustomerNo(generateCustomerNo());
        customer.setFirstName(request.firstName().trim());
        customer.setLastName(request.lastName().trim());
        customer.setNationalId(nationalId);
        customer.setEmail(normalizedEmail);
        customer.setPhone(request.phone().trim());

        Customer saved = customerRepository.save(customer);
        return CustomerResponse.from(saved);
    }

    @Transactional
    public CustomerResponse updateCustomer(Long id, UpdateCustomerRequest request) {
        securityUtils.requireOwnerOrAdmin(id);
        Customer customer = findEntityById(id);

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (customerRepository.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, id)) {
            throw new BusinessException(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "Bu e-posta adresi baska bir musteri tarafindan kullaniliyor.");
        }

        customer.setFirstName(request.firstName().trim());
        customer.setLastName(request.lastName().trim());
        customer.setEmail(normalizedEmail);
        customer.setPhone(request.phone().trim());
        if (customer.getUser() != null) {
            customer.getUser().setEmail(normalizedEmail);
        }

        return CustomerResponse.from(customerRepository.save(customer));
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(Long id) {
        securityUtils.requireOwnerOrAdmin(id);
        return CustomerResponse.from(findEntityById(id));
    }

    @Transactional(readOnly = true)
    public CustomerResponse getMyProfile() {
        AuthenticatedUser currentUser = securityUtils.getCurrentUser();
        if (currentUser.getCustomerId() == null) {
            throw new ResourceNotFoundException("Bu kullaniciya bagli bir musteri profili bulunmuyor.");
        }
        return CustomerResponse.from(findEntityById(currentUser.getCustomerId()));
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> listCustomers(String search, Pageable pageable) {
        Page<CustomerResponse> page = customerRepository.searchCustomers(search, pageable)
                .map(CustomerResponse::from);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public Customer findEntityById(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Musteri bulunamadi. ID: " + id));
    }

    private String generateCustomerNo() {
        int suffix = ThreadLocalRandom.current().nextInt(100000, 999999);
        return "CUS-" + (System.currentTimeMillis() % 100000) + suffix;
    }
}
