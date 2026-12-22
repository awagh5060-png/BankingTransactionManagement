package com.example.banking.service;

import com.example.banking.dto.request.DepositRequest;
import com.example.banking.dto.request.TransferRequest;
import com.example.banking.dto.request.WithdrawRequest;
import com.example.banking.dto.response.TransactionResponse;
import com.example.banking.entity.Account;
import com.example.banking.entity.Transaction;
import com.example.banking.enums.AccountStatus;
import com.example.banking.enums.TransactionStatus;
import com.example.banking.enums.TransactionType;
import com.example.banking.exception.AccountClosedException;
import com.example.banking.exception.AccountNotFoundException;
import com.example.banking.exception.InsufficientBalanceException;
import com.example.banking.exception.InvalidTransactionException;
import com.example.banking.exception.TransactionNotFoundException;
import com.example.banking.mapper.TransactionMapper;
import com.example.banking.repository.AccountRepository;
import com.example.banking.repository.TransactionRepository;
import com.example.banking.repository.TransactionSpecs;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;

    public TransactionService(AccountRepository accountRepository, TransactionRepository transactionRepository,
                              TransactionMapper transactionMapper) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.transactionMapper = transactionMapper;
    }

    @Transactional
    public TransactionResponse deposit(DepositRequest request) {
        BigDecimal amount = normalize(request.amount());
        Account account = lockActiveAccount(request.accountNumber());

        account.setBalance(account.getBalance().add(amount));
        return record(TransactionType.DEPOSIT, null, account, amount, request.description());
    }

    @Transactional
    public TransactionResponse withdraw(WithdrawRequest request) {
        BigDecimal amount = normalize(request.amount());
        Account account = lockActiveAccount(request.accountNumber());

        debit(account, amount);
        return record(TransactionType.WITHDRAWAL, account, null, amount, request.description());
    }

    /**
     * Atomic: both balance changes and the transaction row commit together or not at all.
     * Both accounts are locked in alphabetical order of account number, so two opposite
     * transfers (A to B and B to A) can never wait on each other forever (deadlock).
     */
    @Transactional
    public TransactionResponse transfer(TransferRequest request) {
        String from = request.sourceAccountNumber();
        String to = request.destinationAccountNumber();
        if (from.equals(to)) {
            throw new InvalidTransactionException("Source and destination accounts must be different");
        }
        BigDecimal amount = normalize(request.amount());

        boolean fromFirst = from.compareTo(to) < 0;
        Account first = lockActiveAccount(fromFirst ? from : to);
        Account second = lockActiveAccount(fromFirst ? to : from);
        Account source = fromFirst ? first : second;
        Account destination = fromFirst ? second : first;

        debit(source, amount);
        destination.setBalance(destination.getBalance().add(amount));
        return record(TransactionType.TRANSFER, source, destination, amount, request.description());
    }

    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(Long id) {
        return transactionRepository.findById(id)
                .map(transactionMapper::toResponse)
                .orElseThrow(() -> new TransactionNotFoundException("Transaction not found with id " + id));
    }

    /** Newest first. Every filter is optional. {@code to} is inclusive (the whole day). */
    @Transactional(readOnly = true)
    public List<TransactionResponse> getAccountTransactions(Long accountId, TransactionType type,
                                                            LocalDate from, LocalDate to) {
        if (!accountRepository.existsById(accountId)) {
            throw new AccountNotFoundException("Account not found with id " + accountId);
        }
        var spec = TransactionSpecs.forAccount(accountId, type,
                from == null ? null : from.atStartOfDay(),
                to == null ? null : to.plusDays(1).atStartOfDay());
        return transactionRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt", "id"))
                .stream().map(transactionMapper::toResponse).toList();
    }

    private Account lockActiveAccount(String accountNumber) {
        Account account = accountRepository.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException("Account not found: " + accountNumber));
        if (account.getAccountStatus() == AccountStatus.CLOSED) {
            throw new AccountClosedException("Account " + accountNumber + " is closed");
        }
        return account;
    }

    private void debit(Account account, BigDecimal amount) {
        if (account.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException(
                    "Insufficient balance in account " + account.getAccountNumber());
        }
        account.setBalance(account.getBalance().subtract(amount));
    }

    private TransactionResponse record(TransactionType type, Account source, Account destination,
                                       BigDecimal amount, String description) {
        Transaction tx = new Transaction();
        tx.setTransactionReference("TXN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase());
        tx.setSourceAccount(source);
        tx.setDestinationAccount(destination);
        tx.setAmount(amount);
        tx.setTransactionType(type);
        tx.setTransactionStatus(TransactionStatus.COMPLETED);
        tx.setDescription(description);
        return transactionMapper.toResponse(transactionRepository.save(tx));
    }

    private BigDecimal normalize(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }
}
