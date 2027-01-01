package com.example.banking.integration;

import com.example.banking.dto.response.UserResponse;
import com.example.banking.enums.Role;
import com.example.banking.repository.AppUserRepository;
import com.example.banking.security.TokenService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Register, login, tokens, and who may touch which account. Uses real logins, not mock users. */
@SpringBootTest(properties = {"app.admin.username=boss", "app.admin.password=boss-password"})
@AutoConfigureMockMvc
class AuthApiTest {

    private static final String PASSWORD = "correct horse";

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired JwtEncoder encoder;

    record Acc(int id, String number) {
    }

    @Test
    void everythingButLoginAndRegisterNeedsALogin() throws Exception {
        for (var request : List.of(get("/api/accounts"), get("/api/accounts/1"), get("/api/auth/me"),
                get("/api/transactions/1"), post("/api/transactions/deposit"), delete("/api/accounts/1"))) {
            assertThat(message(send(request, null, 401))).isEqualTo("Please log in");
        }
    }

    @Test
    void registerThenLogin() throws Exception {
        String name = register();
        assertThat(users.findByUsername(name).orElseThrow().getPasswordHash())
                .startsWith("$2").doesNotContain(PASSWORD);

        String token = login(name.toUpperCase(), PASSWORD);
        String me = send(get("/api/auth/me"), token, 200).getContentAsString();
        assertThat(JsonPath.<String>read(me, "$.data.username")).isEqualTo(name);
        assertThat(JsonPath.<String>read(me, "$.data.role")).isEqualTo("USER");
        assertThat(me).doesNotContain("$2");
    }

    @Test
    void wrongPasswordAndUnknownUserGiveTheSameAnswer() throws Exception {
        for (String who : List.of(register(), "nobody-here")) {
            assertThat(message(send(loginRequest(who, "wrong password"), null, 401)))
                    .isEqualTo("Invalid username or password");
        }
    }

    @Test
    void registrationIsValidatedAndCannotPickARole() throws Exception {
        String invalid = send(registerRequest("a b", "short"), null, 400).getContentAsString();
        assertThat(JsonPath.<Map<String, String>>read(invalid, "$.data")).containsOnlyKeys("username", "password");

        send(registerRequest(register().toUpperCase(), PASSWORD), null, 409);

        String sneaky = newName();
        String body = "{\"fullName\":\"S\",\"username\":\"%s\",\"password\":\"%s\",\"role\":\"ADMIN\"}"
                .formatted(sneaky, PASSWORD);
        send(json(post("/api/auth/register"), body), null, 201);
        assertThat(users.findByUsername(sneaky).orElseThrow().getRole().name()).isEqualTo("USER");
    }

    @Test
    void forgedExpiredOrBrokenTokensAreRefused() throws Exception {
        String name = register();
        String good = login(name, PASSWORD);
        send(get("/api/auth/me"), good, 200);

        String[] parts = good.split("\\.");
        String adminClaims = base64("{\"sub\":\"%s\",\"role\":\"ADMIN\",\"exp\":9999999999}".formatted(name));
        SecretKeySpec otherKey = new SecretKeySpec(new byte[32], "HmacSHA256");
        UserResponse user = new UserResponse(name, "Test User", Role.USER);
        Map<String, String> bad = Map.of(
                "not a token", "abc",
                "changed claims, old signature", parts[0] + "." + adminClaims + "." + parts[2],
                "no signature", base64("{\"alg\":\"none\"}") + "." + adminClaims + ".",
                "signed with another key", new TokenService(NimbusJwtEncoder.withSecretKey(otherKey).build(),
                        Duration.ofHours(1)).createToken(user),
                // More than the 60 seconds of clock difference the decoder tolerates.
                "expired", encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                        JwtClaimsSet.builder().subject(name).claim("role", "USER")
                                .expiresAt(Instant.now().minusSeconds(120)).build())).getTokenValue());
        for (var entry : bad.entrySet()) {
            var response = mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + entry.getValue()))
                    .andReturn().getResponse();
            assertThat(response.getStatus()).as(entry.getKey()).isEqualTo(401);
            assertThat(message(response)).as(entry.getKey()).isEqualTo("Please log in");
        }
    }

    @Test
    void noSessionOrCookieIsCreated() throws Exception {
        var result = mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + login(register(), PASSWORD)))
                .andReturn();
        assertThat(result.getRequest().getSession(false)).isNull();
        assertThat(result.getResponse().getCookies()).isEmpty();
    }

    @Test
    void usersSeeAndUseOnlyTheirOwnAccounts() throws Exception {
        String alice = login(register(), PASSWORD);
        String bob = login(register(), PASSWORD);
        Acc hers = open(alice);
        Acc his = open(bob);
        int depositId = move(alice, "deposit", amountJson(hers, 50), 201);

        String list = send(get("/api/accounts"), bob, 200).getContentAsString();
        assertThat(JsonPath.<List<Integer>>read(list, "$.data[*].id")).containsExactly(his.id());

        String account = "/api/accounts/" + hers.id();
        String history = "/api/transactions/account/" + hers.id();
        for (var request : List.of(get(account), get(account + "/balance"), json(put(account), accountJson("Mine")),
                delete(account), get("/api/transactions/" + depositId), get(history), get(history + "/history"))) {
            send(request, bob, 403);
        }
        move(bob, "deposit", amountJson(hers, 1), 403);
        move(bob, "withdraw", amountJson(hers, 1), 403);
        move(bob, "transfer", transferJson(hers, his), 403);
        assertThat(balance(alice, hers)).isEqualTo(50);

        // Sending to somebody else is allowed, and both sides can then see the transaction.
        int transferId = move(alice, "transfer", transferJson(hers, his), 201);
        send(get("/api/transactions/" + transferId), alice, 200);
        send(get("/api/transactions/" + transferId), bob, 200);
        assertThat(balance(alice, hers)).isEqualTo(49);
        assertThat(balance(bob, his)).isEqualTo(1);

        send(get("/api/accounts/999999999"), bob, 404);
    }

    @Test
    void configuredAdminCanUseEveryAccount() throws Exception {
        Acc acc = open(login(register(), PASSWORD));
        String admin = login("boss", "boss-password");
        String list = send(get("/api/accounts"), admin, 200).getContentAsString();
        assertThat(JsonPath.<List<Integer>>read(list, "$.data[*].id")).contains(acc.id());
        send(get("/api/accounts/" + acc.id()), admin, 200);
    }

    // ---------- helpers ----------

    private static String base64(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request, String token, int status)
            throws Exception {
        var response = mvc.perform(token == null ? request : request.header("Authorization", "Bearer " + token)).andReturn().getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(status);
        return response;
    }

    private static String message(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(response.getContentAsString(), "$.message");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String accountJson(String holder) {
        return "{\"accountHolderName\":\"%s\",\"email\":\"t@example.com\"}".formatted(holder);
    }

    private static String amountJson(Acc acc, int amount) {
        return "{\"accountNumber\":\"%s\",\"amount\":%d}".formatted(acc.number(), amount);
    }

    private static String transferJson(Acc from, Acc to) {
        return "{\"sourceAccountNumber\":\"%s\",\"destinationAccountNumber\":\"%s\",\"amount\":1}"
                .formatted(from.number(), to.number());
    }

    private static String newName() {
        return "u" + UUID.randomUUID().toString().substring(0, 12);
    }

    private static MockHttpServletRequestBuilder registerRequest(String username, String password) {
        return json(post("/api/auth/register"), "{\"fullName\":\"Test User\",\"username\":\"%s\",\"password\":\"%s\"}"
                .formatted(username, password));
    }

    private String register() throws Exception {
        String name = newName();
        send(registerRequest(name, PASSWORD), null, 201);
        return name;
    }

    private static MockHttpServletRequestBuilder loginRequest(String username, String password) {
        return json(post("/api/auth/login"), "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password));
    }

    private String login(String username, String password) throws Exception {
        return JsonPath.read(send(loginRequest(username, password), null, 200).getContentAsString(), "$.data.token");
    }

    private Acc open(String token) throws Exception {
        String body = send(json(post("/api/accounts"), accountJson("T")), token, 201)
                .getContentAsString();
        return new Acc(JsonPath.read(body, "$.data.id"), JsonPath.read(body, "$.data.accountNumber"));
    }

    /** Returns the transaction id, or -1 when the request was refused. */
    private int move(String token, String kind, String body, int status) throws Exception {
        String answer = send(json(post("/api/transactions/" + kind), body), token, status)
                .getContentAsString();
        return status == 201 ? JsonPath.<Integer>read(answer, "$.data.id") : -1;
    }

    private double balance(String token, Acc acc) throws Exception {
        String body = send(get("/api/accounts/" + acc.id() + "/balance"), token, 200).getContentAsString();
        return JsonPath.<Number>read(body, "$.data.balance").doubleValue();
    }
}
