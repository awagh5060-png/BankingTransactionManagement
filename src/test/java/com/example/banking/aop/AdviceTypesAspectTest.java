package com.example.banking.aop;

import com.example.banking.dto.request.CreateAccountRequest;
import com.example.banking.dto.request.DepositRequest;
import com.example.banking.dto.request.TransferRequest;
import com.example.banking.dto.request.WithdrawRequest;
import com.example.banking.dto.response.AccountResponse;
import com.example.banking.dto.response.TransactionResponse;
import com.example.banking.exception.InsufficientBalanceException;
import com.example.banking.service.AccountService;
import com.example.banking.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Phase 4: one test per advice type plus the execution-order test. */
@SpringBootTest(properties = "aop.demo.enabled=true")
@ExtendWith(OutputCaptureExtension.class)
class AdviceTypesAspectTest {

    @Autowired TransactionService transactionService;
    @Autowired AccountService accountService;

    private AccountResponse account(String name, String balance) {
        AccountResponse acc = accountService.createAccount(new CreateAccountRequest(name, "p4@example.com"));
        if (new BigDecimal(balance).signum() > 0) {
            transactionService.deposit(new DepositRequest(acc.accountNumber(), new BigDecimal(balance), "seed"));
        }
        return acc;
    }

    /** Only the Phase 4 advice lines, in the order they were printed, reduced to the "[Phase4 @X]" tag. */
    private static List<String> phase4Tags(CapturedOutput output) {
        return Arrays.stream(output.getOut().split("\\R"))
                .filter(l -> l.contains("[Phase4 "))
                .map(l -> l.substring(l.indexOf("[Phase4 "), l.indexOf(']', l.indexOf("[Phase4 ")) + 1))
                .toList();
    }

    @Test
    void beforeLogsAccountNumberAndDepositAmount(CapturedOutput output) {
        AccountResponse acc = account("Before Test", "0");

        transactionService.deposit(new DepositRequest(acc.accountNumber(), new BigDecimal("25.00"), "b"));

        assertThat(output.getOut()).contains("[Phase4 @Before] deposit")
                .contains(acc.accountNumber()).contains("25.00");
    }

    @Test
    void afterRunsOnSuccess(CapturedOutput output) {
        AccountResponse acc = account("After Ok", "0");

        transactionService.deposit(new DepositRequest(acc.accountNumber(), new BigDecimal("10.00"), "a"));

        assertThat(output.getOut()).contains("[Phase4 @After] deposit processing complete");
    }

    @Test
    void afterAlsoRunsOnFailure(CapturedOutput output) {
        AccountResponse acc = account("After Fail", "0");

        assertThatThrownBy(() -> transactionService.withdraw(
                new WithdrawRequest(acc.accountNumber(), new BigDecimal("10.00"), "a")))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(output.getOut()).contains("[Phase4 @After] withdraw processing complete");
    }

    @Test
    void afterReturningLogsTransactionIdAndStatusOfTransfer(CapturedOutput output) {
        AccountResponse a = account("Ret A", "100.00");
        AccountResponse b = account("Ret B", "0");

        TransactionResponse tx = transactionService.transfer(
                new TransferRequest(a.accountNumber(), b.accountNumber(), new BigDecimal("30.00"), "t"));

        assertThat(output.getOut()).contains("[Phase4 @AfterReturning] transfer")
                .contains("transactionId=" + tx.id())
                .contains("reference=" + tx.transactionReference())
                .contains("status=COMPLETED");
    }

    @Test
    void afterReturningDoesNotRunWhenMethodThrows(CapturedOutput output) {
        AccountResponse a = account("NoRet A", "0");
        AccountResponse b = account("NoRet B", "0");

        assertThatThrownBy(() -> transactionService.transfer(
                new TransferRequest(a.accountNumber(), b.accountNumber(), new BigDecimal("5.00"), "t")))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(output.getOut()).doesNotContain("[Phase4 @AfterReturning]");
    }

    @Test
    void afterThrowingLogsInsufficientBalanceAndRethrows(CapturedOutput output) {
        AccountResponse acc = account("Throw", "5.00");

        // The exception still reaches the caller: advice observes it, it does not swallow it.
        assertThatThrownBy(() -> transactionService.withdraw(
                new WithdrawRequest(acc.accountNumber(), new BigDecimal("50.00"), "t")))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(output.getOut()).contains("[Phase4 @AfterThrowing] withdraw failed: InsufficientBalanceException")
                .contains("Insufficient balance in account " + acc.accountNumber());
    }

    @Test
    void afterThrowingDoesNotRunOnSuccess(CapturedOutput output) {
        AccountResponse acc = account("NoThrow", "50.00");

        transactionService.withdraw(new WithdrawRequest(acc.accountNumber(), new BigDecimal("10.00"), "t"));

        assertThat(output.getOut()).doesNotContain("[Phase4 @AfterThrowing]");
    }

    @Test
    void aroundTimesTransferAndSeesArgsAndReturnValue(CapturedOutput output) {
        AccountResponse a = account("Around A", "100.00");
        AccountResponse b = account("Around B", "0");

        TransactionResponse tx = transactionService.transfer(
                new TransferRequest(a.accountNumber(), b.accountNumber(), new BigDecimal("40.00"), "t"));

        assertThat(output.getOut())
                .contains("[Phase4 @Around] transfer start args=")
                .contains("[Phase4 @Around] transfer returned")
                .contains(tx.transactionReference())
                .containsPattern("in \\d+ ms");
        // the result handed to the caller is the real one: Around returned what proceed() returned
        assertThat(tx.amount()).isEqualByComparingTo("40.00");
    }

    @Test
    void aroundSeesExceptionAndRethrows(CapturedOutput output) {
        AccountResponse a = account("AroundEx A", "0");
        AccountResponse b = account("AroundEx B", "0");

        assertThatThrownBy(() -> transactionService.transfer(
                new TransferRequest(a.accountNumber(), b.accountNumber(), new BigDecimal("5.00"), "t")))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(output.getOut()).contains("[Phase4 @Around] transfer threw InsufficientBalanceException");
    }

    @Test
    void orderOnSuccessfulTransfer(CapturedOutput output) {
        AccountResponse a = account("Order A", "100.00");
        AccountResponse b = account("Order B", "0");

        transactionService.transfer(new TransferRequest(a.accountNumber(), b.accountNumber(), new BigDecimal("1.00"), "t"));

        List<String> tags = phase4Tags(output);
        // drop the seed deposit's lines: only look at what happened from the transfer's @Around start
        List<String> transfer = tags.subList(tags.indexOf("[Phase4 @Around]"), tags.size());
        assertThat(transfer).containsExactly(
                "[Phase4 @Around]",          // start
                "[Phase4 @Before]",
                "[Phase4 @AfterReturning]",
                "[Phase4 @After]",
                "[Phase4 @Around]");         // end (returned)
    }

    @Test
    void orderOnFailedTransfer(CapturedOutput output) {
        AccountResponse a = account("OrderF A", "0");
        AccountResponse b = account("OrderF B", "0");

        assertThatThrownBy(() -> transactionService.transfer(
                new TransferRequest(a.accountNumber(), b.accountNumber(), new BigDecimal("1.00"), "t")))
                .isInstanceOf(InsufficientBalanceException.class);

        List<String> tags = phase4Tags(output);
        List<String> transfer = tags.subList(tags.indexOf("[Phase4 @Around]"), tags.size());
        assertThat(transfer).containsExactly(
                "[Phase4 @Around]",
                "[Phase4 @Before]",
                "[Phase4 @AfterThrowing]",
                "[Phase4 @After]",
                "[Phase4 @Around]");         // end (threw)
    }
}
