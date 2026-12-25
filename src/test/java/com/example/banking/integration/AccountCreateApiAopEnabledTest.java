package com.example.banking.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

/** Every create case again with the demo aspects on. */
@SpringBootTest(properties = "aop.demo.enabled=true")
@ExtendWith(OutputCaptureExtension.class)
class AccountCreateApiAopEnabledTest extends AccountCreateApiTest {

    @Test
    void demoAdviceDoesNotMatchAccountCreation(CapturedOutput output) throws Exception {
        newAccount();

        assertThat(output.getOut()).doesNotContain("[AOP @Before]").doesNotContain("[Phase4");
    }
}
