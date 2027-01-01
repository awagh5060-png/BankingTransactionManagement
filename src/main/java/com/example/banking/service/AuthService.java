package com.example.banking.service;

import com.example.banking.config.SecurityConfig;
import com.example.banking.dto.request.LoginRequest;
import com.example.banking.dto.request.RegisterRequest;
import com.example.banking.dto.response.TokenResponse;
import com.example.banking.entity.AppUser;
import com.example.banking.exception.InvalidCredentialsException;
import com.example.banking.exception.InvalidTransactionException;
import com.example.banking.exception.UsernameTakenException;
import com.example.banking.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
public class AuthService {

    /** BCrypt only accepts 72 bytes. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Duration tokenLifetime;

    public AuthService(AppUserRepository userRepository, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
                       @Value("${app.jwt.expiration:1h}") Duration tokenLifetime) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.tokenLifetime = tokenLifetime;
    }

    public TokenResponse register(RegisterRequest request) {
        if (tooLong(request.password())) {
            throw new InvalidTransactionException("Password must be at most 72 bytes");
        }
        String username = normalize(request.username());
        try {
            // The unique constraint decides, so two simultaneous registrations cannot both succeed.
            userRepository.saveAndFlush(new AppUser(username, passwordEncoder.encode(request.password())));
        } catch (DataIntegrityViolationException e) {
            throw new UsernameTakenException("Username is already taken");
        }
        return issueToken(username);
    }

    public TokenResponse login(LoginRequest request) {
        AppUser user = userRepository.findByUsername(normalize(request.username()))
                .filter(u -> !tooLong(request.password())
                        && passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new InvalidCredentialsException("Invalid username or password"));
        return issueToken(user.getUsername());
    }

    private TokenResponse issueToken(String username) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = now.plus(tokenLifetime);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .subject(username)
                .issuedAt(now)
                .expiresAt(expiresAt)
                .build();
        String token = jwtEncoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new TokenResponse(token, "Bearer", expiresAt);
    }

    private static boolean tooLong(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
    }

    private static String normalize(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }
}
