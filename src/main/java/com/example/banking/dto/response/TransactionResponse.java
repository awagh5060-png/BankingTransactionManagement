package com.example.banking.dto.response;

import com.example.banking.enums.TransactionStatus;
import com.example.banking.enums.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(Long id, String transactionReference, String sourceAccountNumber,
                                  String destinationAccountNumber, BigDecimal amount,
                                  TransactionType transactionType, TransactionStatus transactionStatus,
                                  String description, LocalDateTime createdAt) {
}
