package com.example.banking.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 100, message = "Full name must be at most 100 characters")
        String fullName,

        @NotNull(message = "Username is required")
        @Pattern(regexp = "[A-Za-z0-9._-]{3,50}",
                message = "Username must be 3 to 50 letters, digits, dots, dashes or underscores")
        String username,

        // BCrypt reads at most 72 bytes, so the password is limited to 72 single-byte characters.
        @NotNull(message = "Password is required")
        @Pattern(regexp = "[ -~]{8,72}",
                message = "Password must be 8 to 72 characters: English letters, digits, spaces or symbols")
        String password) {

    /** Records print every field by default; keep the password out of logs. */
    @Override
    public String toString() {
        return "RegisterRequest[fullName=" + fullName + ", username=" + username + ", password=***]";
    }
}
