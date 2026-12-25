package com.example.banking.integration;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Status, envelope and state for the success and failure paths of every endpoint other than account creation. */
@SpringBootTest
class EndpointContractApiTest extends ApiTestSupport {

    private static final String MALFORMED = "Malformed request or invalid parameter value";
    private static final long MISSING = 999_999_999L;
    private static final String ACCOUNT = "/api/accounts/{id}";
    private static final String DEPOSIT = "/api/transactions/deposit";
    private static final String WITHDRAW = "/api/transactions/withdraw";
    private static final String TRANSFER = "/api/transactions/transfer";
    private static final String HISTORY = "/api/transactions/account/{id}/history";

    @Test
    void listAccounts() throws Exception {
        Acc acc = newAccount();

        String body = call(get("/api/accounts"), 200, "Accounts fetched");

        assertThat(EndpointContractApiTest.<List<String>>read(body, "$.data[*].accountNumber"))
                .contains(acc.number()).hasSize((int) accountRepository.count());
    }

    @Test
    void getAccountAndBalance() throws Exception {
        Acc acc = newAccount();
        deposit(acc, "12.34");

        String account = call(get(ACCOUNT, acc.id()), 200, "Account fetched");
        assertThat(text(account, "$.data.accountNumber")).isEqualTo(acc.number());
        assertThat(money(account, "$.data.balance")).isEqualByComparingTo("12.34");

        String balance = call(get(ACCOUNT + "/balance", acc.id()), 200, "Balance fetched");
        assertThat(money(balance, "$.data.accountId")).isEqualByComparingTo(String.valueOf(acc.id()));
        assertThat(text(balance, "$.data.accountNumber")).isEqualTo(acc.number());
        assertThat(money(balance, "$.data.balance")).isEqualByComparingTo("12.34");

        for (String url : List.of(ACCOUNT, ACCOUNT + "/balance")) {
            noData(call(get(url, MISSING), 404, "Account not found with id " + MISSING));
            noData(call(get(url, "abc"), 400, MALFORMED));
        }
    }

    @Test
    void updateAccount() throws Exception {
        Acc acc = newAccount();

        String body = call(json(put(ACCOUNT, acc.id()), accountJson("  Renamed ", "renamed@example.com")),
                200, "Account updated");
        assertThat(text(body, "$.data.accountHolderName")).isEqualTo("Renamed");
        assertThat(text(body, "$.data.email")).isEqualTo("renamed@example.com");

        String invalid = call(json(put(ACCOUNT, acc.id()), accountJson(" ", "bad")), 400, "Validation failed");
        assertThat(errors(invalid)).isEqualTo(Map.of("accountHolderName", "Account holder name is required",
                "email", "Email is not valid"));
        noData(call(json(put(ACCOUNT, acc.id()), "{"), 400, MALFORMED));
        noData(call(json(put(ACCOUNT, "abc"), accountJson("A", "a@example.com")), 400, MALFORMED));
        noData(call(json(put(ACCOUNT, MISSING), accountJson("A", "a@example.com")),
                404, "Account not found with id " + MISSING));
        assertThat(accountRepository.findById(acc.id()).orElseThrow().getAccountHolderName()).isEqualTo("Renamed");

        call(delete(ACCOUNT, acc.id()), 200, "Account closed");
        noData(call(json(put(ACCOUNT, acc.id()), accountJson("Late", "late@example.com")),
                409, "Account " + acc.number() + " is closed"));
        assertThat(accountRepository.findById(acc.id()).orElseThrow().getEmail()).isEqualTo("renamed@example.com");
    }

    @Test
    void closeAccount() throws Exception {
        Acc funded = newAccount();
        deposit(funded, "0.01");
        noData(call(delete(ACCOUNT, funded.id()), 400, "Account " + funded.number()
                + " still has a balance. Withdraw or transfer it before closing."));
        assertThat(statusOf(funded)).isEqualTo("ACTIVE");

        Acc empty = newAccount();
        String body = call(delete(ACCOUNT, empty.id()), 200, "Account closed");
        assertThat(text(body, "$.data.accountStatus")).isEqualTo("CLOSED");
        assertThat(statusOf(empty)).isEqualTo("CLOSED");

        noData(call(delete(ACCOUNT, empty.id()), 409, "Account " + empty.number() + " is closed"));
        noData(call(delete(ACCOUNT, MISSING), 404, "Account not found with id " + MISSING));
        noData(call(delete(ACCOUNT, "abc"), 400, MALFORMED));
    }

    @Test
    void depositAndWithdraw() throws Exception {
        Acc acc = newAccount();

        String in = call(json(post(DEPOSIT), amountJson(acc.number(), "10.00")), 201, "Deposit successful");
        assertThat(text(in, "$.data.transactionType")).isEqualTo("DEPOSIT");
        assertThat(text(in, "$.data.transactionStatus")).isEqualTo("COMPLETED");
        assertThat(text(in, "$.data.destinationAccountNumber")).isEqualTo(acc.number());
        assertThat(money(in, "$.data.amount")).isEqualByComparingTo("10.00");
        assertThat(storedBalance(acc)).isEqualByComparingTo("10.00");

        // exact balance
        String out = call(json(post(WITHDRAW), amountJson(acc.number(), "10.00")), 201, "Withdrawal successful");
        assertThat(text(out, "$.data.transactionType")).isEqualTo("WITHDRAWAL");
        assertThat(text(out, "$.data.transactionStatus")).isEqualTo("COMPLETED");
        assertThat(text(out, "$.data.sourceAccountNumber")).isEqualTo(acc.number());
        assertThat(money(out, "$.data.amount")).isEqualByComparingTo("10.00");
        assertThat(storedBalance(acc)).isEqualByComparingTo("0");

        long transactions = transactionRepository.count();
        for (String url : List.of(DEPOSIT, WITHDRAW)) {
            for (String amount : List.of("0", "-1", "1.001", "null")) {
                String body = call(json(post(url), amountJson(acc.number(), amount)), 400, "Validation failed");
                assertThat(errors(body)).containsOnlyKeys("amount");
            }
            noData(call(json(post(url), "{"), 400, MALFORMED));
            noData(call(json(post(url), amountJson("ACC-NONE", "1")), 404, "Account not found: ACC-NONE"));
        }
        noData(call(json(post(WITHDRAW), amountJson(acc.number(), "0.01")),
                422, "Insufficient balance in account " + acc.number()));
        assertThat(storedBalance(acc)).isEqualByComparingTo("0");

        call(delete(ACCOUNT, acc.id()), 200, "Account closed");
        for (String url : List.of(DEPOSIT, WITHDRAW)) {
            noData(call(json(post(url), amountJson(acc.number(), "1")),
                    409, "Account " + acc.number() + " is closed"));
        }
        assertThat(transactionRepository.count()).isEqualTo(transactions);
    }

    @Test
    void transfer() throws Exception {
        Acc from = newAccount();
        Acc to = newAccount();
        deposit(from, "20.00");

        String body = call(json(post(TRANSFER), moveJson(from.number(), to.number(), "20.00")),
                201, "Transfer successful");
        assertThat(text(body, "$.data.transactionType")).isEqualTo("TRANSFER");
        assertThat(text(body, "$.data.transactionStatus")).isEqualTo("COMPLETED");
        assertThat(text(body, "$.data.sourceAccountNumber")).isEqualTo(from.number());
        assertThat(text(body, "$.data.destinationAccountNumber")).isEqualTo(to.number());
        assertThat(money(body, "$.data.amount")).isEqualByComparingTo("20.00");
        assertThat(storedBalance(from)).isEqualByComparingTo("0");
        assertThat(storedBalance(to)).isEqualByComparingTo("20.00");

        long transactions = transactionRepository.count();
        noData(call(json(post(TRANSFER), moveJson(from.number(), to.number(), "0.01")),
                422, "Insufficient balance in account " + from.number()));
        for (String amount : List.of("0", "-1", "1.001")) {
            String invalid = call(json(post(TRANSFER), moveJson(to.number(), from.number(), amount)),
                    400, "Validation failed");
            assertThat(errors(invalid)).containsOnlyKeys("amount");
        }
        noData(call(json(post(TRANSFER), "{"), 400, MALFORMED));
        noData(call(json(post(TRANSFER), moveJson(to.number(), to.number(), "1")),
                400, "Source and destination accounts must be different"));
        noData(call(json(post(TRANSFER), moveJson(to.number(), "ACC-NONE", "1")),
                404, "Account not found: ACC-NONE"));
        call(delete(ACCOUNT, from.id()), 200, "Account closed");
        noData(call(json(post(TRANSFER), moveJson(to.number(), from.number(), "1")),
                409, "Account " + from.number() + " is closed"));
        assertThat(storedBalance(to)).isEqualByComparingTo("20.00");
        assertThat(transactionRepository.count()).isEqualTo(transactions);
    }

    @Test
    void unacceptableAcceptHeaderOnDepositMovesNoMoney() throws Exception {
        Acc acc = newAccount();
        deposit(acc, "20.00");

        assertNotAcceptableAndUnchanged(DEPOSIT, amountJson(acc.number(), "5.00"), Map.of(acc, "20.00"));
    }

    @Test
    void unacceptableAcceptHeaderOnWithdrawMovesNoMoney() throws Exception {
        Acc acc = newAccount();
        deposit(acc, "20.00");

        assertNotAcceptableAndUnchanged(WITHDRAW, amountJson(acc.number(), "5.00"), Map.of(acc, "20.00"));
    }

    @Test
    void unacceptableAcceptHeaderOnTransferMovesNoMoney() throws Exception {
        Acc from = newAccount();
        Acc to = newAccount();
        deposit(from, "20.00");

        assertNotAcceptableAndUnchanged(TRANSFER, moveJson(from.number(), to.number(), "5.00"),
                Map.of(from, "20.00", to, "0"));
    }

    @Test
    void readTransactions() throws Exception {
        Acc acc = newAccount();
        long first = deposit(acc, "5.00");
        long second = deposit(acc, "6.00");

        String one = call(get("/api/transactions/{id}", first), 200, "Transaction fetched");
        assertThat(text(one, "$.data.transactionStatus")).isEqualTo("COMPLETED");
        assertThat(money(one, "$.data.amount")).isEqualByComparingTo("5.00");
        noData(call(get("/api/transactions/{id}", MISSING), 404, "Transaction not found with id " + MISSING));
        noData(call(get("/api/transactions/{id}", "abc"), 400, MALFORMED));

        String list = call(get("/api/transactions/account/{id}", acc.id()), 200, "Transactions fetched");
        assertThat(EndpointContractApiTest.<List<Number>>read(list, "$.data[*].id"))
                .extracting(Number::longValue).containsExactly(second, first);

        String today = LocalDate.now().toString();
        String filtered = call(get(HISTORY, acc.id()).param("type", "DEPOSIT").param("from", today)
                .param("to", today), 200, "Transaction history fetched");
        assertThat(EndpointContractApiTest.<List<Object>>read(filtered, "$.data")).hasSize(2);
        String tomorrow = LocalDate.now().plusDays(1).toString();
        String later = call(get(HISTORY, acc.id()).param("from", tomorrow), 200, "Transaction history fetched");
        assertThat(EndpointContractApiTest.<List<Object>>read(later, "$.data")).isEmpty();
        String none = call(get(HISTORY, acc.id()).param("type", "TRANSFER"), 200, "Transaction history fetched");
        assertThat(EndpointContractApiTest.<List<Object>>read(none, "$.data")).isEmpty();

        for (String url : List.of("/api/transactions/account/{id}", HISTORY)) {
            noData(call(get(url, MISSING), 404, "Account not found with id " + MISSING));
            noData(call(get(url, "abc"), 400, MALFORMED));
        }
        noData(call(get(HISTORY, acc.id()).param("type", "NOPE"), 400, MALFORMED));
        noData(call(get(HISTORY, acc.id()).param("from", "01-01-2026"), 400, MALFORMED));
        noData(call(get(HISTORY, acc.id()).param("to", "2026-13-01"), 400, MALFORMED));
    }

    // ---------- helpers ----------

    /** Softly, so a failure shows the status and every side effect of the rejected request. */
    private void assertNotAcceptableAndUnchanged(String url, String content, Map<Acc, String> balances)
            throws Exception {
        long transactions = transactionRepository.count();

        int status = mvc.perform(json(post(url), content).accept(MediaType.APPLICATION_XML))
                .andReturn().getResponse().getStatus();

        SoftAssertions.assertSoftly(softly -> {
            softly.assertThat(status).as("status").isEqualTo(406);
            balances.forEach((acc, balance) -> softly.assertThat(storedBalance(acc))
                    .as("balance of " + acc.number()).isEqualByComparingTo(balance));
            softly.assertThat(transactionRepository.count()).as("transaction rows").isEqualTo(transactions);
        });
    }

    private static String text(String body, String path) {
        return read(body, path);
    }

    private static Map<String, String> errors(String body) {
        return read(body, "$.data");
    }

    private static void noData(String body) {
        assertThat(EndpointContractApiTest.<Object>read(body, "$.data")).isNull();
    }

    private String statusOf(Acc acc) {
        return accountRepository.findById(acc.id()).orElseThrow().getAccountStatus().name();
    }

    private long deposit(Acc acc, String amount) throws Exception {
        String body = call(json(post(DEPOSIT), amountJson(acc.number(), amount)), 201, "Deposit successful");
        return EndpointContractApiTest.<Number>read(body, "$.data.id").longValue();
    }

    private static String amountJson(String number, String amount) {
        return "{\"accountNumber\":\"" + number + "\",\"amount\":" + amount + "}";
    }

    private static String moveJson(String from, String to, String amount) {
        return "{\"sourceAccountNumber\":\"" + from + "\",\"destinationAccountNumber\":\"" + to
                + "\",\"amount\":" + amount + "}";
    }
}
