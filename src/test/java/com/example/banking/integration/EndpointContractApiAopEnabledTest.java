package com.example.banking.integration;

import org.springframework.boot.test.context.SpringBootTest;

/** The same endpoint contract with the demo aspects on. */
@SpringBootTest(properties = "aop.demo.enabled=true")
class EndpointContractApiAopEnabledTest extends EndpointContractApiTest {
}
