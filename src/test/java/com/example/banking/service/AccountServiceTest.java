package com.example.banking.service;

import com.example.banking.dto.request.CreateAccountRequest;
import com.example.banking.dto.response.AccountResponse;
import com.example.banking.entity.Account;
import com.example.banking.enums.AccountStatus;
import com.example.banking.mapper.AccountMapper;
import com.example.banking.repository.AccountRepository;
import com.example.banking.util.AccountNumberGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock AccountRepository repository;
    @Mock AccountNumberGenerator generator;
    AccountService service;

    @BeforeEach
    void setUp() {
        service = new AccountService(repository, new AccountMapper(), generator);
        when(generator.generate()).thenReturn("ACC0000000042");
    }

    @Test
    void createSavesTrimmedDetailsWithGeneratedNumberAndDefaults() {
        when(repository.save(any(Account.class))).thenAnswer(i -> i.getArgument(0));

        AccountResponse response = service.createAccount(new CreateAccountRequest(" Asha ", " asha@example.com "));

        ArgumentCaptor<Account> saved = ArgumentCaptor.forClass(Account.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getAccountNumber()).isEqualTo("ACC0000000042");
        assertThat(saved.getValue().getAccountHolderName()).isEqualTo("Asha");
        assertThat(saved.getValue().getEmail()).isEqualTo("asha@example.com");
        assertThat(response.accountNumber()).isEqualTo("ACC0000000042");
        assertThat(response.balance()).isEqualByComparingTo("0");
        assertThat(response.accountStatus()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void createDoesNotSwallowRepositoryFailures() {
        var failure = new DataIntegrityViolationException("duplicate");
        when(repository.save(any(Account.class))).thenThrow(failure);

        assertThatThrownBy(() -> service.createAccount(new CreateAccountRequest("A", "a@example.com")))
                .isSameAs(failure);
    }
}
