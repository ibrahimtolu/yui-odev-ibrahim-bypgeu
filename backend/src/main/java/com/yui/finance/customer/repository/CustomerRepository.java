package com.yui.finance.customer.repository;

import com.yui.finance.customer.domain.Customer;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Data access repository for {@link Customer} profiles.
 */
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByUserId(Long userId);

    Optional<Customer> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByNationalId(String nationalId);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByNationalIdAndIdNot(String nationalId, Long id);

    @Query("""
            SELECT c FROM Customer c
            WHERE (:search IS NULL OR :search = ''
               OR LOWER(c.firstName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(c.lastName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(c.email) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(c.customerNo) LIKE LOWER(CONCAT('%', :search, '%'))
               OR c.nationalId LIKE CONCAT('%', :search, '%'))
            """)
    Page<Customer> searchCustomers(@Param("search") String search, Pageable pageable);
}
