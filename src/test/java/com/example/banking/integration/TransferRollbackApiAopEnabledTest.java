package com.example.banking.integration;

import org.springframework.boot.test.context.SpringBootTest;

/** The same rollback guarantee with the demo aspects on. */
@SpringBootTest(properties = "aop.demo.enabled=true")
class TransferRollbackApiAopEnabledTest extends TransferRollbackApiTest {
}
