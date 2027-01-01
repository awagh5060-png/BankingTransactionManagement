package com.example.banking.security;

import com.example.banking.entity.Account;
import com.example.banking.repository.AccountRepository;
import com.example.banking.repository.TransactionRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ownership rules used by {@code @PreAuthorize} on the controllers (which is itself Spring AOP: an advice that
 * runs before the method). An unknown id is let through so the service can answer with its usual 404.
 */
@Component("accountAccess")
@Transactional(readOnly = true)
public class AccountAccess {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public AccountAccess(AccountRepository accountRepository, TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    public boolean isAdmin() {
        return login().getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    public boolean canUseAccount(Long id) {
        return isAdmin() || accountRepository.findById(id).map(this::isOwner).orElse(true);
    }

    public boolean canUseAccountNumber(String accountNumber) {
        return isAdmin() || accountRepository.findByAccountNumber(accountNumber).map(this::isOwner).orElse(true);
    }

    /** Both sides of a transfer may see it. */
    public boolean canViewTransaction(Long id) {
        return isAdmin() || transactionRepository.findById(id)
                .map(t -> isOwner(t.getSourceAccount()) || isOwner(t.getDestinationAccount())).orElse(true);
    }

    private boolean isOwner(Account account) {
        return account != null && login().getName().equals(account.getOwnerUsername());
    }

    private static Authentication login() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
