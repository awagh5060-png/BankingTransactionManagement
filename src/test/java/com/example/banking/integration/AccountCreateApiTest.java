package com.example.banking.integration;

import com.example.banking.entity.Account;
import com.example.banking.enums.AccountStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** POST /api/accounts (AccountController.create). */
@SpringBootTest
class AccountCreateApiTest extends ApiTestSupport {

    private static final String URL = "/api/accounts";
    private static final String NAME_REQUIRED = "Account holder name is required";
    private static final String NAME_TOO_LONG = "Account holder name must be at most 100 characters";
    private static final String EMAIL_REQUIRED = "Email is required";
    private static final String EMAIL_INVALID = "Email is not valid";
    private static final String EMAIL_TOO_LONG = "Email must be at most 150 characters";
    private static final String MALFORMED = "Malformed request or invalid parameter value";

    // ---------- success ----------

    @Test
    void returns201WithFullDataAndPersistsTheAccount() throws Exception {
        LocalDateTime before = LocalDateTime.now();
        long count = accountRepository.count();

        String body = create("Asha Rao", "asha@example.com");

        long id = idOf(body);
        String number = read(body, "$.data.accountNumber");
        assertThat(id).isPositive();
        assertThat(number).matches("ACC\\d{10}");
        assertThat(AccountCreateApiTest.<String>read(body, "$.data.accountHolderName")).isEqualTo("Asha Rao");
        assertThat(AccountCreateApiTest.<String>read(body, "$.data.email")).isEqualTo("asha@example.com");
        assertThat(money(body, "$.data.balance")).isEqualByComparingTo("0");
        assertThat(AccountCreateApiTest.<String>read(body, "$.data.accountStatus")).isEqualTo("ACTIVE");
        LocalDateTime createdAt = LocalDateTime.parse(read(body, "$.data.createdAt"));
        assertThat(createdAt).isBetween(before, LocalDateTime.now());
        assertThat(LocalDateTime.parse(read(body, "$.data.updatedAt"))).isEqualTo(createdAt);
        assertThat(AccountCreateApiTest.<Map<String, Object>>read(body, "$.data"))
                .containsOnlyKeys("id", "accountNumber", "accountHolderName", "email", "balance",
                        "accountStatus", "createdAt", "updatedAt");

        assertThat(accountRepository.count()).isEqualTo(count + 1);
        Account stored = accountRepository.findById(id).orElseThrow();
        assertThat(stored.getAccountNumber()).isEqualTo(number);
        assertThat(stored.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(stored.getAccountStatus()).isEqualTo(AccountStatus.ACTIVE);

        String fetched = call(get(URL + "/{id}", id), 200, "Account fetched");
        assertThat(AccountCreateApiTest.<String>read(fetched, "$.data.accountNumber")).isEqualTo(number);
        assertThat(AccountCreateApiTest.<String>read(fetched, "$.data.accountHolderName")).isEqualTo("Asha Rao");
        assertThat(LocalDateTime.parse(read(fetched, "$.data.createdAt")))
                .isCloseTo(createdAt, within(1, ChronoUnit.MILLIS));
    }

    @Test
    void trimsSurroundingSpacesFromTheName() throws Exception {
        String body = create("  Asha Rao  ", "trim@example.com");

        assertThat(AccountCreateApiTest.<String>read(body, "$.data.accountHolderName")).isEqualTo("Asha Rao");
        assertThat(stored(body).getAccountHolderName()).isEqualTo("Asha Rao");
    }

    @Test
    void sameDetailsTwiceCreateTwoSeparateAccounts() throws Exception {
        String first = create("Twin", "twin@example.com");
        String second = create("Twin", "twin@example.com");

        assertThat(idOf(first)).isNotEqualTo(idOf(second));
        assertThat(stored(first).getAccountNumber()).isNotEqualTo(stored(second).getAccountNumber());
    }

    @Test
    void ignoresServerControlledFieldsSentByTheClient() throws Exception {
        String body = call(json(post(URL), "{\"accountHolderName\":\"Mallory\",\"email\":\"m@example.com\","
                        + "\"id\":1,\"accountNumber\":\"ACC1111111111\",\"balance\":1000000,"
                        + "\"accountStatus\":\"CLOSED\",\"createdAt\":\"2000-01-01T00:00:00\"}"),
                201, "Account created");

        Account stored = stored(body);
        assertThat(stored.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(stored.getAccountStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(stored.getAccountNumber()).isNotEqualTo("ACC1111111111");
        assertThat(stored.getCreatedAt().getYear()).isNotEqualTo(2000);
    }

    @ParameterizedTest
    @ValueSource(strings = {"A", "Zo\u00eb \u0928\u093e\u092e O'Brien", "x'; DROP TABLE accounts; --"})
    void storesTheNameVerbatim(String name) throws Exception {
        String body = create(name, "verbatim@example.com");

        assertThat(AccountCreateApiTest.<String>read(body, "$.data.accountHolderName")).isEqualTo(name);
        assertThat(stored(body).getAccountHolderName()).isEqualTo(name);
    }

    // ---------- length boundaries ----------

    @Test
    void acceptsNameOfExactly100Characters() throws Exception {
        String body = create("n".repeat(100), "n100@example.com");

        assertThat(stored(body).getAccountHolderName()).hasSize(100);
    }

    @Test
    void rejectsNameOf101Characters() throws Exception {
        assertFieldErrors(accountJson("n".repeat(101), "a@example.com"),
                Map.of("accountHolderName", NAME_TOO_LONG));
    }

    @Test
    void acceptsEmailOfExactly150Characters() throws Exception {
        String email = emailOfLength(150);

        String body = create("Long Mail", email);

        assertThat(stored(body).getEmail()).isEqualTo(email);
    }

    @Test
    void rejectsEmailOf151Characters() throws Exception {
        assertFieldErrors(accountJson("Long Mail", emailOfLength(151)), Map.of("email", EMAIL_TOO_LONG));
    }

    // ---------- validation ----------

    @Test
    void rejectsEmptyObjectWithBothFieldErrors() throws Exception {
        assertFieldErrors("{}", Map.of("accountHolderName", NAME_REQUIRED, "email", EMAIL_REQUIRED));
    }

    @Test
    void rejectsExplicitNulls() throws Exception {
        assertFieldErrors("{\"accountHolderName\":null,\"email\":null}",
                Map.of("accountHolderName", NAME_REQUIRED, "email", EMAIL_REQUIRED));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\\t\\n"})
    void rejectsBlankName(String jsonValue) throws Exception {
        assertFieldErrors(accountJson(jsonValue, "a@example.com"), Map.of("accountHolderName", NAME_REQUIRED));
    }

    /** U+3000 (ideographic space) is whitespace, so a name made only of it is blank. */
    @Test
    void rejectsNameMadeOnlyOfUnicodeWhitespace() throws Exception {
        assertFieldErrors(accountJson("\u3000\u3000", "a@example.com"),
                Map.of("accountHolderName", NAME_REQUIRED));
    }

    @Test
    void rejectsEmptyEmail() throws Exception {
        assertFieldErrors(accountJson("Asha", ""), Map.of("email", EMAIL_REQUIRED));
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-an-email", "a@", "@example.com", "a b@example.com", "a@@example.com",
            "a@example..com", " a@example.com ", "a@example.com "})
    void rejectsInvalidEmail(String email) throws Exception {
        assertFieldErrors(accountJson("Asha", email), Map.of("email", EMAIL_INVALID));
    }

    // ---------- malformed input ----------

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "{", "not json", "[]", "\"text\"",
            "{\"accountHolderName\":{\"first\":\"A\"},\"email\":\"a@example.com\"}",
            "{\"accountHolderName\":\"A\",\"email\":[\"a@example.com\",\"b@example.com\"]}"})
    void rejectsMalformedBody(String content) throws Exception {
        long count = accountRepository.count();

        String body = call(json(post(URL), content), 400, MALFORMED);

        assertThat(AccountCreateApiTest.<Object>read(body, "$.data")).isNull();
        assertThat(accountRepository.count()).isEqualTo(count);
    }

    // ---------- content negotiation and method ----------

    @Test
    void unsupportedContentTypeIsAClientErrorNotAServerError() throws Exception {
        long count = accountRepository.count();

        assertErrorEnvelope(post(URL).contentType(MediaType.TEXT_PLAIN)
                .content(accountJson("Asha", "a@example.com")), 415);

        assertThat(accountRepository.count()).isEqualTo(count);
    }

    @Test
    void missingContentTypeIsAClientErrorNotAServerError() throws Exception {
        long count = accountRepository.count();

        assertErrorEnvelope(post(URL).content(accountJson("Asha", "a@example.com")), 415);

        assertThat(accountRepository.count()).isEqualTo(count);
    }

    @Test
    void unacceptableAcceptHeaderDoesNotLeaveAnAccountBehind() throws Exception {
        long count = accountRepository.count();

        var response = mvc.perform(json(post(URL), accountJson("Asha", "a@example.com"))
                .accept(MediaType.APPLICATION_XML)).andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(406);
        assertThat(accountRepository.count()).as("accounts after a request answered with 406").isEqualTo(count);
    }

    @Test
    void unsupportedMethodOnTheCollectionIsAClientErrorNotAServerError() throws Exception {
        assertErrorEnvelope(json(put(URL), accountJson("Asha", "a@example.com")), 405);
    }

    // ---------- helpers ----------

    private String create(String name, String email) throws Exception {
        return call(json(post(URL), accountJson(name, email)), 201, "Account created");
    }

    /** The error envelope without pinning a message text that production does not define. */
    private void assertErrorEnvelope(MockHttpServletRequestBuilder request, int status) throws Exception {
        LocalDateTime before = LocalDateTime.now();
        var response = mvc.perform(request).andReturn().getResponse();
        String body = response.getContentAsString(StandardCharsets.UTF_8);

        assertThat(response.getStatus()).as(body).isEqualTo(status);
        assertThat(AccountCreateApiTest.<Boolean>read(body, "$.success")).isFalse();
        assertThat(AccountCreateApiTest.<String>read(body, "$.message")).isNotBlank();
        assertThat(AccountCreateApiTest.<Object>read(body, "$.data")).isNull();
        assertThat(LocalDateTime.parse(read(body, "$.timestamp"))).isBetween(before, LocalDateTime.now());
    }

    private static long idOf(String body) {
        return AccountCreateApiTest.<Number>read(body, "$.data.id").longValue();
    }

    private Account stored(String body) {
        return accountRepository.findById(idOf(body)).orElseThrow();
    }

    private void assertFieldErrors(String content, Map<String, String> errors) throws Exception {
        long count = accountRepository.count();

        String body = call(json(post(URL), content), 400, "Validation failed");

        assertThat(AccountCreateApiTest.<Map<String, String>>read(body, "$.data")).isEqualTo(errors);
        assertThat(accountRepository.count()).isEqualTo(count);
    }

    /** 64-character local part (the maximum) plus a domain made of labels of at most 63 characters. */
    private static String emailOfLength(int length) {
        String prefix = "a".repeat(64) + "@" + "b".repeat(60) + ".";
        String email = prefix + "c".repeat(length - prefix.length() - 4) + ".com";
        assertThat(email).hasSize(length);
        return email;
    }
}
