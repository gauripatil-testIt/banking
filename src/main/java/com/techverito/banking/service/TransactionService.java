package com.techverito.banking.service;

import com.techverito.banking.dto.DepositRequest;
import com.techverito.banking.dto.TransactionResponse;
import com.techverito.banking.dto.TransferRequest;
import com.techverito.banking.dto.WithdrawalRequest;
import com.techverito.banking.entity.Account;
import com.techverito.banking.entity.AccountStatus;
import com.techverito.banking.entity.Transaction;
import com.techverito.banking.entity.TransactionType;
import com.techverito.banking.exception.InsufficientFundsException;
import com.techverito.banking.exception.InvalidTransactionException;
import com.techverito.banking.exception.ResourceNotFoundException;
import com.techverito.banking.repository.AccountRepository;
import com.techverito.banking.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
@Transactional
public class TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public TransactionService(AccountRepository accountRepository, TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    public TransactionResponse deposit(Long accountId, DepositRequest req) {
        validatePositiveAmount(req.amount());
        Account account = findActiveAccountForUpdate(accountId);
        account.setBalance(account.getBalance().add(req.amount()));
        accountRepository.save(account);
        Transaction transaction = Transaction.builder()
                .type(TransactionType.DEPOSIT)
                .amount(req.amount())
                .targetAccount(account)
                .description(req.description())
                .createdAt(Instant.now())
                .build();
        return TransactionResponse.from(transactionRepository.save(transaction));
    }

    public TransactionResponse withdraw(Long accountId, WithdrawalRequest req) {
        validatePositiveAmount(req.amount());
        Account account = findActiveAccountForUpdate(accountId);
        if (account.getBalance().compareTo(req.amount()) < 0) {
            throw new InsufficientFundsException(account.getId(), account.getBalance(), req.amount());
        }
        account.setBalance(account.getBalance().subtract(req.amount()));
        accountRepository.save(account);
        Transaction transaction = Transaction.builder()
                .type(TransactionType.WITHDRAWAL)
                .amount(req.amount())
                .sourceAccount(account)
                .description(req.description())
                .createdAt(Instant.now())
                .build();
        return TransactionResponse.from(transactionRepository.save(transaction));
    }

    public TransactionResponse transfer(TransferRequest req) {
        validatePositiveAmount(req.amount());
        if (req.fromAccountId() == null || req.toAccountId() == null) {
            throw new InvalidTransactionException("Source and target accounts are required");
        }
        if (Objects.equals(req.fromAccountId(), req.toAccountId())) {
            throw new InvalidTransactionException("Source and target accounts must differ");
        }
        Account sourceAccount;
        Account targetAccount;
        // Lock accounts in deterministic id order to avoid deadlocks.
        if (req.fromAccountId() < req.toAccountId()) {
            sourceAccount = findActiveAccountForUpdate(req.fromAccountId());
            targetAccount = findActiveAccountForUpdate(req.toAccountId());
        } else {
            targetAccount = findActiveAccountForUpdate(req.toAccountId());
            sourceAccount = findActiveAccountForUpdate(req.fromAccountId());
        }
        if (sourceAccount.getBalance().compareTo(req.amount()) < 0) {
            throw new InsufficientFundsException(sourceAccount.getId(), sourceAccount.getBalance(), req.amount());
        }
        sourceAccount.setBalance(sourceAccount.getBalance().subtract(req.amount()));
        targetAccount.setBalance(targetAccount.getBalance().add(req.amount()));
        accountRepository.save(sourceAccount);
        accountRepository.save(targetAccount);
        Transaction transaction = Transaction.builder()
                .type(TransactionType.TRANSFER)
                .amount(req.amount())
                .sourceAccount(sourceAccount)
                .targetAccount(targetAccount)
                .description(req.description())
                .createdAt(Instant.now())
                .build();
        return TransactionResponse.from(transactionRepository.save(transaction));
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> list(Long accountId) {
        List<Transaction> transactions = (accountId != null)
                ? transactionRepository.findBySourceAccount_IdOrTargetAccount_IdOrderByCreatedAtDesc(accountId, accountId)
                : transactionRepository.findAllByOrderByCreatedAtDesc();
        return transactions.stream().map(TransactionResponse::from).toList();
    }

    private Account findActiveAccountForUpdate(Long accountId) {
        Account account = accountRepository.findWithLockById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account", accountId));
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidTransactionException("Account " + accountId + " is not active");
        }
        return account;
    }

    private void validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidTransactionException("Amount must be greater than zero");
        }
    }
}
