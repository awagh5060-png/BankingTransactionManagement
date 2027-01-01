package com.example.banking.dto.response;

import java.time.Instant;

public record TokenResponse(String token, String tokenType, Instant expiresAt) {

    /** Keeps the token out of logs. */
    @Override
    public String toString() {
        return "TokenResponse[token=***, tokenType=" + tokenType + ", expiresAt=" + expiresAt + "]";
    }
}
