package com.example.banking.dto.response;

import com.example.banking.enums.AccountStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AccountResponse(Long id, String accountNumber, String accountHolderName, String email,
                              BigDecimal balance, AccountStatus accountStatus,
                              LocalDateTime createdAt, LocalDateTime updatedAt) {
}
