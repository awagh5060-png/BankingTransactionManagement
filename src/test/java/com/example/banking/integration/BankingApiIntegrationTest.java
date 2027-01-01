package com.example.banking.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end tests: HTTP -> controller -> service -> H2 database. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AdminRequests.class)
class BankingApiIntegrationTest {

    @Autowired
    MockMvc mvc;

    // ---------- helpers ----------

    record Acc(int id, String number) {
    }

    Acc newAccount() throws Exception {
        String body = mvc.perform(post("/api/accounts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountHolderName\":\"Test User\",\"email\":\"test@example.com\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return new Acc(JsonPath.read(body, "$.data.id"), JsonPath.read(body, "$.data.accountNumber"));
    }

    Acc fundedAccount(String amount) throws Exception {
        Acc acc = newAccount();
        deposit(acc, amount).andExpect(status().isCreated());
        return acc;
    }

    ResultActions deposit(Acc acc, String amount) throws Exception {
        return postJson("/api/transactions/deposit", "{\"accountNumber\":\"" + acc.number() + "\",\"amount\":" + amount + "}");
    }

    ResultActions withdraw(Acc acc, String amount) throws Exception {
        return postJson("/api/transactions/withdraw", "{\"accountNumber\":\"" + acc.number() + "\",\"amount\":" + amount + "}");
    }

    ResultActions transfer(Acc from, Acc to, String amount) throws Exception {
        return postJson("/api/transactions/transfer", "{\"sourceAccountNumber\":\"" + from.number()
                + "\",\"destinationAccountNumber\":\"" + to.number() + "\",\"amount\":" + amount + "}");
    }

    ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    double balance(Acc acc) throws Exception {
        String body = mvc.perform(get("/api/accounts/{id}/balance", acc.id()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.data.balance")).doubleValue();
    }

    int historySize(Acc acc) throws Exception {
        String body = mvc.perform(get("/api/transactions/account/{id}", acc.id()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((List<?>) JsonPath.read(body, "$.data")).size();
    }

    // ---------- account ----------

    @Test
    void createAccount_returnsActiveAccountWithZeroBalanceAndGeneratedNumber() throws Exception {
        mvc.perform(post("/api/accounts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountHolderName\":\"Asha\",\"email\":\"asha@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accountNumber").value(org.hamcrest.Matchers.startsWith("ACC")))
                .andExpect(jsonPath("$.data.balance").value(0))
                .andExpect(jsonPath("$.data.accountStatus").value("ACTIVE"));
    }

    @Test
    void createAccount_withInvalidEmail_returns400WithFieldError() throws Exception {
        mvc.perform(post("/api/accounts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountHolderName\":\"Asha\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.email").exists());
    }

    @Test
    void getUnknownAccount_returns404() throws Exception {
        mvc.perform(get("/api/accounts/{id}", 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void updateAccount_changesDetails() throws Exception {
        Acc acc = newAccount();
        mvc.perform(put("/api/accounts/{id}", acc.id()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountHolderName\":\"New Name\",\"email\":\"new@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountHolderName").value("New Name"))
                .andExpect(jsonPath("$.data.email").value("new@example.com"));
    }

    // ---------- deposit / withdraw ----------

    @Test
    void deposit_increasesBalanceAndRecordsCompletedTransaction() throws Exception {
        Acc acc = newAccount();
        deposit(acc, "100.50")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.transactionType").value("DEPOSIT"))
                .andExpect(jsonPath("$.data.transactionStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.data.destinationAccountNumber").value(acc.number()))
                .andExpect(jsonPath("$.data.sourceAccountNumber").doesNotExist());
        assertThat(balance(acc)).isEqualTo(100.50);
    }

    @Test
    void deposit_ofZeroOrNegativeOrTooManyDecimals_returns400() throws Exception {
        Acc acc = newAccount();
        deposit(acc, "0").andExpect(status().isBadRequest());
        deposit(acc, "-5").andExpect(status().isBadRequest());
        deposit(acc, "1.234").andExpect(status().isBadRequest());
        assertThat(balance(acc)).isZero();
    }

    @Test
    void withdraw_decreasesBalance() throws Exception {
        Acc acc = fundedAccount("100.00");
        withdraw(acc, "40.25")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.transactionType").value("WITHDRAWAL"))
                .andExpect(jsonPath("$.data.sourceAccountNumber").value(acc.number()));
        assertThat(balance(acc)).isEqualTo(59.75);
    }

    @Test
    void withdraw_moreThanBalance_returns422AndBalanceUnchanged() throws Exception {
        Acc acc = fundedAccount("50.00");
        withdraw(acc, "50.01")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.success").value(false));
        assertThat(balance(acc)).isEqualTo(50.00);
        assertThat(historySize(acc)).isEqualTo(1); // only the initial deposit
    }

    // ---------- transfer ----------

    @Test
    void transfer_movesMoneyBetweenAccounts() throws Exception {
        Acc from = fundedAccount("200.00");
        Acc to = newAccount();
        transfer(from, to, "75.00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.transactionType").value("TRANSFER"))
                .andExpect(jsonPath("$.data.transactionStatus").value("COMPLETED"));
        assertThat(balance(from)).isEqualTo(125.00);
        assertThat(balance(to)).isEqualTo(75.00);
        assertThat(historySize(to)).isEqualTo(1);
    }

    @Test
    void transfer_withInsufficientBalance_changesNothing() throws Exception {
        Acc from = fundedAccount("10.00");
        Acc to = fundedAccount("5.00");
        transfer(from, to, "10.01").andExpect(status().isUnprocessableEntity());
        assertThat(balance(from)).isEqualTo(10.00);
        assertThat(balance(to)).isEqualTo(5.00);
        assertThat(historySize(from)).isEqualTo(1);
        assertThat(historySize(to)).isEqualTo(1);
    }

    @Test
    void transfer_toSameAccount_returns400() throws Exception {
        Acc acc = fundedAccount("10.00");
        transfer(acc, acc, "1.00").andExpect(status().isBadRequest());
        assertThat(balance(acc)).isEqualTo(10.00);
    }

    @Test
    void transfer_toUnknownAccount_returns404AndSourceUnchanged() throws Exception {
        Acc from = fundedAccount("10.00");
        postJson("/api/transactions/transfer", "{\"sourceAccountNumber\":\"" + from.number()
                + "\",\"destinationAccountNumber\":\"ACC0000000000\",\"amount\":1.00}")
                .andExpect(status().isNotFound());
        assertThat(balance(from)).isEqualTo(10.00);
    }

    // ---------- close account ----------

    @Test
    void closeAccount_withZeroBalance_thenTransactionsAreRejected() throws Exception {
        Acc acc = newAccount();
        mvc.perform(delete("/api/accounts/{id}", acc.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountStatus").value("CLOSED"));
        deposit(acc, "10.00").andExpect(status().isConflict());
        withdraw(acc, "1.00").andExpect(status().isConflict());
        mvc.perform(delete("/api/accounts/{id}", acc.id())).andExpect(status().isConflict());
    }

    @Test
    void closeAccount_withMoneyInside_returns400() throws Exception {
        Acc acc = fundedAccount("10.00");
        mvc.perform(delete("/api/accounts/{id}", acc.id())).andExpect(status().isBadRequest());
    }

    @Test
    void transfer_toClosedAccount_returns409AndNothingMoves() throws Exception {
        Acc from = fundedAccount("10.00");
        Acc closed = newAccount();
        mvc.perform(delete("/api/accounts/{id}", closed.id())).andExpect(status().isOk());
        transfer(from, closed, "5.00").andExpect(status().isConflict());
        assertThat(balance(from)).isEqualTo(10.00);
    }

    // ---------- history ----------

    @Test
    void history_canBeFilteredByTypeAndDate() throws Exception {
        Acc acc = fundedAccount("100.00");
        withdraw(acc, "10.00").andExpect(status().isCreated());

        String all = mvc.perform(get("/api/transactions/account/{id}/history", acc.id()))
                .andReturn().getResponse().getContentAsString();
        assertThat((List<?>) JsonPath.read(all, "$.data")).hasSize(2);

        mvc.perform(get("/api/transactions/account/{id}/history?type=WITHDRAWAL", acc.id()))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].transactionType").value("WITHDRAWAL"));

        String today = java.time.LocalDate.now().toString();
        mvc.perform(get("/api/transactions/account/{id}/history?from={d}&to={d}", acc.id(), today, today))
                .andExpect(jsonPath("$.data.length()").value(2));
        mvc.perform(get("/api/transactions/account/{id}/history?to=2000-01-01", acc.id()))
                .andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(get("/api/transactions/account/{id}/history?from=not-a-date", acc.id()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getTransaction_showsStatus_andUnknownIdReturns404() throws Exception {
        Acc acc = newAccount();
        String body = deposit(acc, "5.00").andReturn().getResponse().getContentAsString();
        int txId = JsonPath.read(body, "$.data.id");
        mvc.perform(get("/api/transactions/{id}", txId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.transactionStatus").value("COMPLETED"));
        mvc.perform(get("/api/transactions/{id}", 99999999)).andExpect(status().isNotFound());
    }

    // ---------- concurrency ----------

    @Test
    void concurrentWithdrawals_neverOverdrawTheAccount() throws Exception {
        Acc acc = fundedAccount("100.00");
        int threads = 10; // 10 x 20.00 requested, only 5 can succeed
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return withdraw(acc, "20.00").andReturn().getResponse().getStatus();
            }));
        }
        start.countDown();
        int ok = 0;
        int rejected = 0;
        for (Future<Integer> f : results) {
            int s = f.get(60, TimeUnit.SECONDS);
            if (s == 201) ok++;
            else if (s == 422) rejected++;
        }
        pool.shutdown();

        assertThat(ok).isEqualTo(5);
        assertThat(rejected).isEqualTo(5);
        assertThat(balance(acc)).isZero();
    }
}
