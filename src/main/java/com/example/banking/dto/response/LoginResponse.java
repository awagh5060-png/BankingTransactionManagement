package com.example.banking.dto.response;

public record LoginResponse(String token, UserResponse user) {

    /** Whoever holds the token is logged in; keep it out of logs. */
    @Override
    public String toString() {
        return "LoginResponse[token=***, user=" + user + "]";
    }
}
