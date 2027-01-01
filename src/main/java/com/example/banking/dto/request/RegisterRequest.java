package com.example.banking.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{3,50}",
                message = "must be 3-50 letters, digits, dots, underscores or hyphens") String username,
        @NotBlank @Size(min = 8, max = 72) String password) {

    /** Keeps the password out of logs (for example, aspects that print method arguments). */
    @Override
    public String toString() {
        return "RegisterRequest[username=" + username + ", password=***]";
    }
}
