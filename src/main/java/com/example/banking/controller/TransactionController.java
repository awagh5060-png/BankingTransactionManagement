package com.example.banking.controller;

import com.example.banking.dto.request.DepositRequest;
import com.example.banking.dto.request.TransferRequest;
import com.example.banking.dto.request.WithdrawRequest;
import com.example.banking.dto.response.ApiResponse;
import com.example.banking.dto.response.TransactionResponse;
import com.example.banking.enums.TransactionType;
import com.example.banking.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping("/deposit")
    @PreAuthorize("@accountAccess.canUseAccountNumber(#request.accountNumber())")
    public ResponseEntity<ApiResponse<TransactionResponse>> deposit(@Valid @RequestBody DepositRequest request) {
        return created("Deposit successful", transactionService.deposit(request));
    }

    @PostMapping("/withdraw")
    @PreAuthorize("@accountAccess.canUseAccountNumber(#request.accountNumber())")
    public ResponseEntity<ApiResponse<TransactionResponse>> withdraw(@Valid @RequestBody WithdrawRequest request) {
        return created("Withdrawal successful", transactionService.withdraw(request));
    }

    /** You must own the source account; the destination may belong to anyone. */
    @PostMapping("/transfer")
    @PreAuthorize("@accountAccess.canUseAccountNumber(#request.sourceAccountNumber())")
    public ResponseEntity<ApiResponse<TransactionResponse>> transfer(@Valid @RequestBody TransferRequest request) {
        return created("Transfer successful", transactionService.transfer(request));
    }

    /** The response contains transactionStatus, so this also answers "check transaction status". */
    @GetMapping("/{id}")
    @PreAuthorize("@accountAccess.canViewTransaction(#id)")
    public ApiResponse<TransactionResponse> getById(@PathVariable Long id) {
        return ApiResponse.ok("Transaction fetched", transactionService.getTransaction(id));
    }

    @GetMapping("/account/{accountId}")
    @PreAuthorize("@accountAccess.canUseAccount(#accountId)")
    public ApiResponse<List<TransactionResponse>> getByAccount(@PathVariable Long accountId) {
        return ApiResponse.ok("Transactions fetched",
                transactionService.getAccountTransactions(accountId, null, null, null));
    }

    /** Optional filters: ?type=DEPOSIT&from=2026-01-01&to=2026-12-31 */
    @GetMapping("/account/{accountId}/history")
    @PreAuthorize("@accountAccess.canUseAccount(#accountId)")
    public ApiResponse<List<TransactionResponse>> history(
            @PathVariable Long accountId,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok("Transaction history fetched",
                transactionService.getAccountTransactions(accountId, type, from, to));
    }

    private ResponseEntity<ApiResponse<TransactionResponse>> created(String message, TransactionResponse body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(message, body));
    }
}
