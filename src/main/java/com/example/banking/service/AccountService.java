package com.example.banking.service;

import com.example.banking.dto.request.CreateAccountRequest;
import com.example.banking.dto.request.UpdateAccountRequest;
import com.example.banking.dto.response.AccountResponse;
import com.example.banking.dto.response.BalanceResponse;
import com.example.banking.entity.Account;
import com.example.banking.enums.AccountStatus;
import com.example.banking.exception.AccountClosedException;
import com.example.banking.exception.AccountNotFoundException;
import com.example.banking.exception.InvalidTransactionException;
import com.example.banking.mapper.AccountMapper;
import com.example.banking.repository.AccountRepository;
import com.example.banking.util.AccountNumberGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final AccountMapper accountMapper;
    private final AccountNumberGenerator accountNumberGenerator;

    public AccountService(AccountRepository accountRepository, AccountMapper accountMapper,
                          AccountNumberGenerator accountNumberGenerator) {
        this.accountRepository = accountRepository;
        this.accountMapper = accountMapper;
        this.accountNumberGenerator = accountNumberGenerator;
    }

    @Transactional
    public AccountResponse createAccount(CreateAccountRequest request) {
        Account account = new Account();
        account.setAccountNumber(accountNumberGenerator.generate());
        account.setAccountHolderName(request.accountHolderName().trim());
        account.setEmail(request.email().trim());
        return accountMapper.toResponse(accountRepository.save(account));
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(Long id) {
        return accountMapper.toResponse(findById(id));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> getAllAccounts() {
        return accountRepository.findAll().stream().map(accountMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> getAccountsOwnedBy(String username) {
        return accountRepository.findByOwnerUsernameOrderById(username).stream().map(accountMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public BalanceResponse getBalance(Long id) {
        Account account = findById(id);
        return new BalanceResponse(account.getId(), account.getAccountNumber(), account.getBalance());
    }

    @Transactional
    public AccountResponse updateAccount(Long id, UpdateAccountRequest request) {
        Account account = findByIdForUpdate(id);
        requireActive(account);
        account.setAccountHolderName(request.accountHolderName().trim());
        account.setEmail(request.email().trim());
        return accountMapper.toResponse(account);
    }

    /** Closing keeps the row (so history stays valid) and only flips the status. */
    @Transactional
    public AccountResponse closeAccount(Long id) {
        Account account = findByIdForUpdate(id);
        requireActive(account);
        if (account.getBalance().compareTo(BigDecimal.ZERO) != 0) {
            throw new InvalidTransactionException(
                    "Account " + account.getAccountNumber() + " still has a balance. Withdraw or transfer it before closing.");
        }
        account.setAccountStatus(AccountStatus.CLOSED);
        return accountMapper.toResponse(account);
    }

    private Account findById(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new AccountNotFoundException("Account not found with id " + id));
    }

    private Account findByIdForUpdate(Long id) {
        return accountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AccountNotFoundException("Account not found with id " + id));
    }

    private void requireActive(Account account) {
        if (account.getAccountStatus() == AccountStatus.CLOSED) {
            throw new AccountClosedException("Account " + account.getAccountNumber() + " is closed");
        }
    }
}
