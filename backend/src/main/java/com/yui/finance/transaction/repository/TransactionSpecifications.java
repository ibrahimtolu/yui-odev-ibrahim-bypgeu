package com.yui.finance.transaction.repository;

import com.yui.finance.transaction.domain.Transaction;
import com.yui.finance.transaction.dto.TransactionFilter;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/**
 * Dynamic JPA {@link Specification} builder for filtering account and system transaction histories.
 */
public final class TransactionSpecifications {

    private TransactionSpecifications() {
    }

    public static Specification<Transaction> matching(
            Long accountId,
            Long customerIdScope,
            TransactionFilter filter
    ) {
        return (root, query, cb) -> {
            if (query != null && Long.class != query.getResultType() && long.class != query.getResultType()) {
                root.fetch("sourceAccount", JoinType.LEFT);
                root.fetch("targetAccount", JoinType.LEFT);
            }

            List<Predicate> predicates = new ArrayList<>();

            if (accountId != null) {
                predicates.add(cb.or(
                        cb.equal(root.get("sourceAccount").get("id"), accountId),
                        cb.equal(root.get("targetAccount").get("id"), accountId)
                ));
            }

            if (customerIdScope != null) {
                var sourceJoin = root.join("sourceAccount", JoinType.LEFT);
                var targetJoin = root.join("targetAccount", JoinType.LEFT);
                predicates.add(cb.or(
                        cb.equal(sourceJoin.get("customer").get("id"), customerIdScope),
                        cb.equal(targetJoin.get("customer").get("id"), customerIdScope)
                ));
            }

            if (filter != null) {
                if (filter.from() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.from()));
                }
                if (filter.to() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), filter.to()));
                }
                if (filter.type() != null) {
                    predicates.add(cb.equal(root.get("transactionType"), filter.type()));
                }
                if (filter.status() != null) {
                    predicates.add(cb.equal(root.get("status"), filter.status()));
                }
                if (filter.minAmount() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), filter.minAmount()));
                }
                if (filter.maxAmount() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("amount"), filter.maxAmount()));
                }
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
