package com.example.banking.controller;

import com.example.banking.dto.request.CreateAccountRequest;
import com.example.banking.dto.request.UpdateAccountRequest;
import com.example.banking.dto.response.AccountResponse;
import com.example.banking.dto.response.ApiResponse;
import com.example.banking.dto.response.BalanceResponse;
import com.example.banking.security.AccountAccess;
import com.example.banking.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;
    private final AccountAccess accountAccess;

    public AccountController(AccountService accountService, AccountAccess accountAccess) {
        this.accountService = accountService;
        this.accountAccess = accountAccess;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AccountResponse>> create(@Valid @RequestBody CreateAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Account created", accountService.createAccount(request)));
    }

    /** Your own accounts; an admin gets every account. */
    @GetMapping
    public ApiResponse<List<AccountResponse>> getAll(Authentication login) {
        return ApiResponse.ok("Accounts fetched", accountAccess.isAdmin()
                ? accountService.getAllAccounts()
                : accountService.getAccountsOwnedBy(login.getName()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@accountAccess.canUseAccount(#id)")
    public ApiResponse<AccountResponse> getById(@PathVariable Long id) {
        return ApiResponse.ok("Account fetched", accountService.getAccount(id));
    }

    @GetMapping("/{id}/balance")
    @PreAuthorize("@accountAccess.canUseAccount(#id)")
    public ApiResponse<BalanceResponse> getBalance(@PathVariable Long id) {
        return ApiResponse.ok("Balance fetched", accountService.getBalance(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@accountAccess.canUseAccount(#id)")
    public ApiResponse<AccountResponse> update(@PathVariable Long id, @Valid @RequestBody UpdateAccountRequest request) {
        return ApiResponse.ok("Account updated", accountService.updateAccount(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@accountAccess.canUseAccount(#id)")
    public ApiResponse<AccountResponse> close(@PathVariable Long id) {
        return ApiResponse.ok("Account closed", accountService.closeAccount(id));
    }
}
