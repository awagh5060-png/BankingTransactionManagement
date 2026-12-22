package com.example.banking.repository;

import com.example.banking.entity.Transaction;
import com.example.banking.enums.TransactionType;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Builds the optional filters (type, date range) for an account's transaction history. */
public final class TransactionSpecs {

    private TransactionSpecs() {
    }

    public static Specification<Transaction> forAccount(Long accountId, TransactionType type,
                                                        LocalDateTime fromInclusive, LocalDateTime toExclusive) {
        return (root, query, cb) -> {
            List<Predicate> filters = new ArrayList<>();
            filters.add(cb.or(
                    cb.equal(root.join("sourceAccount", JoinType.LEFT).get("id"), accountId),
                    cb.equal(root.join("destinationAccount", JoinType.LEFT).get("id"), accountId)));
            if (type != null) {
                filters.add(cb.equal(root.get("transactionType"), type));
            }
            if (fromInclusive != null) {
                filters.add(cb.greaterThanOrEqualTo(root.get("createdAt"), fromInclusive));
            }
            if (toExclusive != null) {
                filters.add(cb.lessThan(root.get("createdAt"), toExclusive));
            }
            return cb.and(filters.toArray(new Predicate[0]));
        };
    }
}
