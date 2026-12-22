package com.example.banking.mapper;

import com.example.banking.dto.response.AccountResponse;
import com.example.banking.entity.Account;
import org.springframework.stereotype.Component;

@Component
public class AccountMapper {

    public AccountResponse toResponse(Account a) {
        return new AccountResponse(a.getId(), a.getAccountNumber(), a.getAccountHolderName(), a.getEmail(),
                a.getBalance(), a.getAccountStatus(), a.getCreatedAt(), a.getUpdatedAt());
    }
}
