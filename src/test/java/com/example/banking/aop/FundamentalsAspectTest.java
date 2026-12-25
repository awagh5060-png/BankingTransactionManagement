package com.example.banking.aop;

import com.example.banking.aspect.demo.FundamentalsAspect;
import com.example.banking.dto.request.CreateAccountRequest;
import com.example.banking.dto.request.DepositRequest;
import com.example.banking.dto.response.AccountResponse;
import com.example.banking.service.AccountService;
import com.example.banking.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Phase 3: the first @Before aspect and what a Spring AOP proxy looks like. */
@SpringBootTest(properties = "aop.demo.enabled=true")
@ExtendWith(OutputCaptureExtension.class)
class FundamentalsAspectTest {

    @Autowired TransactionService transactionService;
    @Autowired AccountService accountService;
    @Autowired FundamentalsAspect fundamentalsAspect;

    @Test
    void transactionServiceIsACglibProxyOfTheRealClass() {
        // The bean Spring injects is NOT a TransactionService instance created by us; it is a generated subclass.
        assertThat(AopUtils.isAopProxy(transactionService)).isTrue();
        assertThat(AopUtils.isCglibProxy(transactionService)).isTrue();
        assertThat(AopUtils.isJdkDynamicProxy(transactionService)).isFalse();
        assertThat(transactionService.getClass()).isNotEqualTo(TransactionService.class);
        assertThat(transactionService.getClass().getName()).contains("$$SpringCGLIB$$");
        // The original object sits behind the proxy.
        assertThat(AopProxyUtils.ultimateTargetClass(transactionService)).isEqualTo(TransactionService.class);
        System.out.println("[Proxy demo] injected class = " + transactionService.getClass().getName());
        System.out.println("[Proxy demo] target class   = " + AopProxyUtils.ultimateTargetClass(transactionService).getName());
    }

    @Test
    void aspectItselfIsNotProxied() {
        assertThat(AopUtils.isAopProxy(fundamentalsAspect)).isFalse();
    }

    @Test
    void beforeAdviceRunsBeforeDepositAndLogsAccountAndAmount(CapturedOutput output) {
        AccountResponse acc = accountService.createAccount(new CreateAccountRequest("Phase Three", "p3@example.com"));

        transactionService.deposit(new DepositRequest(acc.accountNumber(), new BigDecimal("50.00"), "p3"));

        assertThat(output.getOut())
                .contains("[AOP @Before] deposit")
                .contains(acc.accountNumber())
                .contains("50.00");
    }

    @Test
    void adviceDoesNotRunForOtherMethods(CapturedOutput output) {
        accountService.getAllAccounts();
        assertThat(output.getOut()).doesNotContain("[AOP @Before]");
    }
}
