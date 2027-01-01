package com.example.banking.service;

import com.example.banking.dto.request.RegisterRequest;
import com.example.banking.dto.response.UserResponse;
import com.example.banking.entity.AppUser;
import com.example.banking.enums.Role;
import com.example.banking.exception.UsernameTakenException;
import com.example.banking.repository.AppUserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

/** Registers users, and looks them up for Spring Security when they log in. */
@Service
public class UserService implements UserDetailsService {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(AppUserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse register(RegisterRequest request) {
        return create(request.username(), request.fullName(), request.password(), Role.USER);
    }

    public UserResponse create(String rawUsername, String fullName, String password, Role role) {
        String username = canonical(rawUsername);
        if (userRepository.existsByUsername(username)) {
            throw new UsernameTakenException(username);
        }
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setFullName(fullName.trim());
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(role);
        try {
            return toResponse(userRepository.save(user));
        } catch (DataIntegrityViolationException ex) {
            // Someone registered the same name between the check above and the insert.
            throw new UsernameTakenException(username);
        }
    }

    public UserResponse getUser(String username) {
        return toResponse(find(username));
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        AppUser user = find(username);
        return User.withUsername(user.getUsername()).password(user.getPasswordHash())
                .roles(user.getRole().name()).build();
    }

    private AppUser find(String username) {
        return userRepository.findByUsername(canonical(username))
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
    }

    private static String canonical(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private static UserResponse toResponse(AppUser user) {
        return new UserResponse(user.getUsername(), user.getFullName(), user.getRole());
    }
}
