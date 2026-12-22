package com.example.banking.controller;

import com.example.banking.dto.request.CreateAccountRequest;
import com.example.banking.dto.request.UpdateAccountRequest;
import com.example.banking.dto.response.AccountResponse;
import com.example.banking.dto.response.ApiResponse;
import com.example.banking.dto.response.BalanceResponse;
import com.example.banking.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AccountResponse>> create(@Valid @RequestBody CreateAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Account created", accountService.createAccount(request)));
    }

    @GetMapping
    public ApiResponse<List<AccountResponse>> getAll() {
        return ApiResponse.ok("Accounts fetched", accountService.getAllAccounts());
    }

    @GetMapping("/{id}")
    public ApiResponse<AccountResponse> getById(@PathVariable Long id) {
        return ApiResponse.ok("Account fetched", accountService.getAccount(id));
    }

    @GetMapping("/{id}/balance")
    public ApiResponse<BalanceResponse> getBalance(@PathVariable Long id) {
        return ApiResponse.ok("Balance fetched", accountService.getBalance(id));
    }

    @PutMapping("/{id}")
    public ApiResponse<AccountResponse> update(@PathVariable Long id, @Valid @RequestBody UpdateAccountRequest request) {
        return ApiResponse.ok("Account updated", accountService.updateAccount(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<AccountResponse> close(@PathVariable Long id) {
        return ApiResponse.ok("Account closed", accountService.closeAccount(id));
    }
}
