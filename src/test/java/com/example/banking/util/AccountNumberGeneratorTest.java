package com.example.banking.util;

import com.example.banking.repository.AccountRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountNumberGeneratorTest {

    private final AccountRepository repository = mock(AccountRepository.class);
    private final AccountNumberGenerator generator = new AccountNumberGenerator(repository);

    @Test
    void generatesAccFollowedByTenDigits() {
        assertThat(generator.generate()).matches("ACC\\d{10}");
    }

    @Test
    void retriesUntilTheNumberIsFree() {
        when(repository.existsByAccountNumber(anyString())).thenReturn(true, true, false);

        String number = generator.generate();

        ArgumentCaptor<String> tried = ArgumentCaptor.forClass(String.class);
        verify(repository, times(3)).existsByAccountNumber(tried.capture());
        assertThat(number).isEqualTo(tried.getAllValues().get(2));
    }
}
