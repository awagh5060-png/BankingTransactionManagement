package com.example.banking.security;

import com.example.banking.enums.Role;
import com.example.banking.exception.UsernameTakenException;
import com.example.banking.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Creates the admin login on first start, only when app.admin.password is set. */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final UserService userService;
    private final String username;
    private final String password;

    public AdminInitializer(UserService userService, @Value("${app.admin.username:admin}") String username,
                            @Value("${app.admin.password:}") String password) {
        this.userService = userService;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (password.isBlank()) {
            return;
        }
        try {
            userService.create(username, "Administrator", password, Role.ADMIN);
            log.info("Admin login '{}' created", username);
        } catch (UsernameTakenException ex) {
            if (userService.getUser(username).role() != Role.ADMIN) {
                log.warn("'{}' is already a normal user, so no admin was created. Set another ADMIN_USERNAME.", username);
            }
        }
    }
}
