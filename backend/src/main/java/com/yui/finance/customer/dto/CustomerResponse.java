package com.yui.finance.customer.dto;

import com.yui.finance.customer.domain.Customer;
import java.time.Instant;

public record CustomerResponse(
        Long id,
        String customerNo,
        String firstName,
        String lastName,
        String nationalId,
        String email,
        String phone,
        Instant createdAt,
        Instant updatedAt
) {
    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getCustomerNo(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getNationalId(),
                customer.getEmail(),
                customer.getPhone(),
                customer.getCreatedAt(),
                customer.getUpdatedAt()
        );
    }
}
