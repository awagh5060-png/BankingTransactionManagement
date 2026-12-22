package com.example.banking.mapper;

import com.example.banking.dto.response.TransactionResponse;
import com.example.banking.entity.Transaction;
import org.springframework.stereotype.Component;

@Component
public class TransactionMapper {

    /** Call inside a transaction: the account links are lazy. */
    public TransactionResponse toResponse(Transaction t) {
        return new TransactionResponse(t.getId(), t.getTransactionReference(),
                t.getSourceAccount() == null ? null : t.getSourceAccount().getAccountNumber(),
                t.getDestinationAccount() == null ? null : t.getDestinationAccount().getAccountNumber(),
                t.getAmount(), t.getTransactionType(), t.getTransactionStatus(),
                t.getDescription(), t.getCreatedAt());
    }
}
