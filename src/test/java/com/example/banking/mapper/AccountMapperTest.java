package com.example.banking.mapper;

import com.example.banking.dto.response.AccountResponse;
import com.example.banking.entity.Account;
import com.example.banking.enums.AccountStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class AccountMapperTest {

    @Test
    void copiesEveryField() {
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 10, 0);
        LocalDateTime updated = LocalDateTime.of(2026, 1, 2, 10, 0);
        Account account = new Account();
        account.setId(7L);
        account.setAccountNumber("ACC0000000007");
        account.setAccountHolderName("Asha");
        account.setEmail("asha@example.com");
        account.setBalance(new BigDecimal("12.34"));
        account.setAccountStatus(AccountStatus.CLOSED);
        account.setCreatedAt(created);
        account.setUpdatedAt(updated);

        assertThat(new AccountMapper().toResponse(account)).isEqualTo(new AccountResponse(7L, "ACC0000000007",
                "Asha", "asha@example.com", new BigDecimal("12.34"), AccountStatus.CLOSED, created, updated));
    }
}
