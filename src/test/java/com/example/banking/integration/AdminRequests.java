package com.example.banking.integration;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Sends every MockMvc request as a logged-in admin, for tests that are about banking and not about login. */
@TestConfiguration
class AdminRequests {

    @Bean
    MockMvcBuilderCustomizer adminByDefault() {
        return builder -> builder.defaultRequest(get("/").with(user("test-admin").roles("ADMIN")));
    }
}
