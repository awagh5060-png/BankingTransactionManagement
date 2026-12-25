package com.example.banking.integration;

import com.example.banking.util.AccountNumberGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Account number clash that slips past the generator's check (two requests racing). */
@SpringBootTest
class AccountCreateServerErrorApiTest extends ApiTestSupport {

    @MockitoBean AccountNumberGenerator generator;

    @Test
    void duplicateAccountNumberReturns500AndSavesNothing() throws Exception {
        when(generator.generate()).thenReturn("ACC9999999999");
        newAccount();
        long count = accountRepository.count();

        String body = call(json(post("/api/accounts"), accountJson("Second", "s@example.com")),
                500, "Unexpected server error");

        assertThat(AccountCreateServerErrorApiTest.<Object>read(body, "$.data")).isNull();
        assertThat(accountRepository.count()).isEqualTo(count);
    }
}
