package com.yui.finance.transaction.repository;

import com.yui.finance.transaction.domain.Transaction;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    @Query("""
            SELECT t FROM Transaction t
            LEFT JOIN FETCH t.sourceAccount sa
            LEFT JOIN FETCH sa.customer
            LEFT JOIN FETCH t.targetAccount ta
            LEFT JOIN FETCH ta.customer
            WHERE t.referenceNo = :referenceNo
            """)
    Optional<Transaction> findByReferenceNoWithAccounts(@Param("referenceNo") String referenceNo);

    @Query("""
            SELECT t FROM Transaction t
            LEFT JOIN FETCH t.sourceAccount
            LEFT JOIN FETCH t.targetAccount
            WHERE t.idempotencyKey = :idempotencyKey
            """)
    Optional<Transaction> findByIdempotencyKeyWithAccounts(@Param("idempotencyKey") String idempotencyKey);
}
