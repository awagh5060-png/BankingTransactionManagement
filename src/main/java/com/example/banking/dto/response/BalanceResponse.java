package com.example.banking.dto.response;

import java.math.BigDecimal;

public record BalanceResponse(Long accountId, String accountNumber, BigDecimal balance) {
}
