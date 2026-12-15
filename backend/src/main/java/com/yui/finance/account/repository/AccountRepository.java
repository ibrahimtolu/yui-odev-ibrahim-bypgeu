package com.yui.finance.account.repository;

import com.yui.finance.account.domain.Account;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, Long> {

    boolean existsByIban(String iban);

    @Query("SELECT a FROM Account a JOIN FETCH a.customer WHERE a.id = :id")
    Optional<Account> findByIdWithCustomer(@Param("id") Long id);

    @Query("SELECT a FROM Account a JOIN FETCH a.customer WHERE a.iban = :iban")
    Optional<Account> findByIbanWithCustomer(@Param("iban") String iban);

    @Query("SELECT a FROM Account a JOIN FETCH a.customer WHERE a.customer.id = :customerId ORDER BY a.id ASC")
    List<Account> findByCustomerIdOrderByIdAsc(@Param("customerId") Long customerId);

    @Query(
            value = "SELECT a FROM Account a JOIN FETCH a.customer",
            countQuery = "SELECT COUNT(a) FROM Account a"
    )
    Page<Account> findAllWithCustomer(Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.id = :id")
    Optional<Account> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.iban = :iban")
    Optional<Account> findByIbanForUpdate(@Param("iban") String iban);
}
