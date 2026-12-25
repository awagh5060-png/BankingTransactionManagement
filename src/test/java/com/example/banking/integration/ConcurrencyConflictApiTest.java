package com.example.banking.integration;

import com.example.banking.repository.AccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** The 409 "modified at the same time" failure of every endpoint that locks an account. */
@SpringBootTest
class ConcurrencyConflictApiTest extends ApiTestSupport {

    private static final String CONFLICT = "The account was modified at the same time. Please retry.";

    @MockitoSpyBean AccountRepository spiedAccounts;

    @Test
    void lockFailureReturns409AndChangesNothing() throws Exception {
        Acc acc = newAccount();
        long transactions = transactionRepository.count();
        doThrow(new PessimisticLockingFailureException("locked")).when(spiedAccounts).findByIdForUpdate(any());
        doThrow(new PessimisticLockingFailureException("locked")).when(spiedAccounts)
                .findByAccountNumberForUpdate(any());

        String amount = "{\"accountNumber\":\"" + acc.number() + "\",\"amount\":1}";
        var requests = List.of(
                json(put("/api/accounts/{id}", acc.id()), accountJson("New", "new@example.com")),
                delete("/api/accounts/{id}", acc.id()),
                json(post("/api/transactions/deposit"), amount),
                json(post("/api/transactions/withdraw"), amount),
                json(post("/api/transactions/transfer"), "{\"sourceAccountNumber\":\"" + acc.number()
                        + "\",\"destinationAccountNumber\":\"ACC0000000000\",\"amount\":1}"));
        for (var request : requests) {
            String body = call(request, 409, CONFLICT);
            assertThat(ConcurrencyConflictApiTest.<Object>read(body, "$.data")).isNull();
        }

        var stored = accountRepository.findById(acc.id()).orElseThrow();
        assertThat(stored.getAccountHolderName()).isEqualTo("Contract User");
        assertThat(stored.getAccountStatus().name()).isEqualTo("ACTIVE");
        assertThat(stored.getBalance()).isEqualByComparingTo("0");
        assertThat(transactionRepository.count()).isEqualTo(transactions);
    }
}
