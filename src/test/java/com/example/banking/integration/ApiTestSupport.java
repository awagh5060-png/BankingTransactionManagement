package com.example.banking.integration;

import com.example.banking.repository.AccountRepository;
import com.example.banking.repository.TransactionRepository;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Shared request and envelope helpers for the MockMvc tests. */
@AutoConfigureMockMvc
@Import(AdminRequests.class)
abstract class ApiTestSupport {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepository;
    @Autowired TransactionRepository transactionRepository;

    record Acc(long id, String number) {
    }

    /** Sends the request and checks status, success, message and timestamp; returns the body. */
    String call(MockHttpServletRequestBuilder request, int status, String message) throws Exception {
        LocalDateTime before = LocalDateTime.now();
        var response = mvc.perform(request).andReturn().getResponse();
        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(response.getStatus()).as(body).isEqualTo(status);
        assertThat(JsonPath.<Boolean>read(body, "$.success")).isEqualTo(status < 300);
        assertThat(JsonPath.<String>read(body, "$.message")).isEqualTo(message);
        assertThat(LocalDateTime.parse(JsonPath.read(body, "$.timestamp")))
                .isBetween(before, LocalDateTime.now());
        return body;
    }

    static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String content) {
        return builder.contentType(MediaType.APPLICATION_JSON).characterEncoding("UTF-8").content(content);
    }

    static String accountJson(String name, String email) {
        return "{\"accountHolderName\":\"" + name + "\",\"email\":\"" + email + "\"}";
    }

    static <T> T read(String body, String path) {
        return JsonPath.read(body, path);
    }

    static BigDecimal money(String body, String path) {
        return new BigDecimal(JsonPath.<Number>read(body, path).toString());
    }

    Acc newAccount() throws Exception {
        String body = call(json(post("/api/accounts"), accountJson("Contract User", "contract@example.com")),
                201, "Account created");
        return new Acc(JsonPath.<Number>read(body, "$.data.id").longValue(),
                JsonPath.<String>read(body, "$.data.accountNumber"));
    }

    BigDecimal storedBalance(Acc acc) {
        return accountRepository.findById(acc.id()).orElseThrow().getBalance();
    }
}
