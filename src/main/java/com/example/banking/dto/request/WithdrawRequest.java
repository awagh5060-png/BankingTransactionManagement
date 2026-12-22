package com.example.banking.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record WithdrawRequest(
        @NotBlank(message = "Account number is required")
        String accountNumber,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Withdrawal amount must be greater than zero")
        @Digits(integer = 17, fraction = 2, message = "Amount allows at most 2 decimal places")
        BigDecimal amount,

        @Size(max = 255, message = "Description must be at most 255 characters")
        String description) {
}
