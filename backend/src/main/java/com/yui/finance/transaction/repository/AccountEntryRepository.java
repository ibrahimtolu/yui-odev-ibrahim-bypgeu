package com.yui.finance.transaction.repository;

import com.yui.finance.transaction.domain.AccountEntry;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountEntryRepository extends JpaRepository<AccountEntry, Long>, JpaSpecificationExecutor<AccountEntry> {

    @Query("SELECT ae FROM AccountEntry ae JOIN FETCH ae.account WHERE ae.transaction.id = :transactionId ORDER BY ae.id ASC")
    List<AccountEntry> findByTransactionId(@Param("transactionId") Long transactionId);

    @Query("SELECT ae FROM AccountEntry ae JOIN FETCH ae.account WHERE ae.transaction.id IN :transactionIds")
    List<AccountEntry> findByTransactionIdIn(@Param("transactionIds") Collection<Long> transactionIds);
}
