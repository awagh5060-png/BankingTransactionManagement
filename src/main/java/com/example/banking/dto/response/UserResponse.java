package com.example.banking.dto.response;

import com.example.banking.enums.Role;

public record UserResponse(String username, String fullName, Role role) {
}
