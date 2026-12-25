package com.example.banking.integration;

import com.example.banking.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** A transfer whose transaction row cannot be saved must not keep either balance change. */
@SpringBootTest
class TransferRollbackApiTest extends ApiTestSupport {

    @MockitoSpyBean TransactionRepository spiedTransactions;

    @Test
    void failedTransactionSaveRollsBackBothBalances() throws Exception {
        Acc from = newAccount();
        Acc to = newAccount();
        call(json(post("/api/transactions/deposit"),
                "{\"accountNumber\":\"" + from.number() + "\",\"amount\":20.00}"), 201, "Deposit successful");
        long transactions = transactionRepository.count();
        clearInvocations(spiedTransactions); // the setup deposit also called save
        // Flush first, so both balance UPDATEs have reached the database and really need rolling back.
        doAnswer(invocation -> {
            accountRepository.flush();
            throw new IllegalStateException("save failed");
        }).when(spiedTransactions).save(any());

        String body = call(json(post("/api/transactions/transfer"), "{\"sourceAccountNumber\":\"" + from.number()
                + "\",\"destinationAccountNumber\":\"" + to.number() + "\",\"amount\":5.00}"),
                500, "Unexpected server error");

        assertThat(TransferRollbackApiTest.<Object>read(body, "$.data")).isNull();
        verify(spiedTransactions).save(any());
        assertThat(storedBalance(from)).isEqualByComparingTo("20.00");
        assertThat(storedBalance(to)).isEqualByComparingTo("0");
        assertThat(transactionRepository.count()).isEqualTo(transactions);
    }
}
