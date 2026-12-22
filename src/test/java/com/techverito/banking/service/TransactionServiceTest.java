package com.techverito.banking.service;

import com.techverito.banking.dto.DepositRequest;
import com.techverito.banking.dto.TransactionResponse;
import com.techverito.banking.dto.TransferRequest;
import com.techverito.banking.dto.WithdrawalRequest;
import com.techverito.banking.entity.*;
import com.techverito.banking.exception.InsufficientFundsException;
import com.techverito.banking.exception.InvalidTransactionException;
import com.techverito.banking.exception.ResourceNotFoundException;
import com.techverito.banking.repository.AccountRepository;
import com.techverito.banking.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    AccountRepository accountRepository;

    @Mock
    TransactionRepository transactionRepository;

    @InjectMocks
    TransactionService transactionService;

    private Customer customer(Long id) {
        return Customer.builder()
                .id(id).firstName("John").lastName("Doe")
                .email("john@example.com").phone("123")
                .status(CustomerStatus.ACTIVE).build();
    }

    private Account account(Long id, BigDecimal balance, AccountStatus status) {
        return Account.builder()
                .id(id).customer(customer(id))
                .accountNumber("ACC00" + id).type(AccountType.SAVINGS)
                .balance(balance).status(status)
                .build();
    }

    private Account activeAccount(Long id, BigDecimal balance) {
        return account(id, balance, AccountStatus.ACTIVE);
    }

    private Transaction transaction(Long id, TransactionType type, Account source, Account target) {
        return Transaction.builder()
                .id(id).type(type).amount(BigDecimal.valueOf(100))
                .sourceAccount(source).targetAccount(target)
                .description("seed").createdAt(Instant.parse("2026-01-01T10:00:00Z"))
                .build();
    }

    private void echoSavedEntities() {
        when(accountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void deposit_activeAccount_increasesBalanceAndSavesLedgerRow() {
        Account account = activeAccount(1L, BigDecimal.valueOf(1000));
        when(accountRepository.findWithLockById(1L)).thenReturn(Optional.of(account));
        echoSavedEntities();

        TransactionResponse res = transactionService.deposit(1L, new DepositRequest(1L, BigDecimal.valueOf(250), "salary"));

        assertThat(account.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(1250));
        verify(accountRepository).save(account);
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        Transaction saved = captor.getValue();
        assertThat(saved.getType()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(saved.getAmount()).isEqualByComparingTo(BigDecimal.valueOf(250));
        assertThat(saved.getTargetAccount()).isSameAs(account);
        assertThat(saved.getSourceAccount()).isNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(res.type()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(res.targetAccountId()).isEqualTo(1L);
        assertThat(res.sourceAccountId()).isNull();
    }

    @Test
    void deposit_missingAccount_throwsResourceNotFound() {
        when(accountRepository.findWithLockById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.deposit(99L, new DepositRequest(99L, BigDecimal.TEN, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Account");
        verify(accountRepository, never()).save(any());
    }

    @Test
    void deposit_inactiveAccount_throwsInvalidTransaction() {
        Account account = account(1L, BigDecimal.valueOf(1000), AccountStatus.INACTIVE);
        when(accountRepository.findWithLockById(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> transactionService.deposit(1L, new DepositRequest(1L, BigDecimal.TEN, null)))
                .isInstanceOf(InvalidTransactionException.class)
                .hasMessageContaining("not active");
        verify(accountRepository, never()).save(any());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void deposit_nonPositiveAmount_throwsInvalidTransaction() {
        assertThatThrownBy(() -> transactionService.deposit(1L, new DepositRequest(1L, BigDecimal.ZERO, null)))
                .isInstanceOf(InvalidTransactionException.class);
        verifyNoInteractions(accountRepository);
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void withdraw_activeAccount_decreasesBalanceAndSavesLedgerRow() {
        Account account = activeAccount(1L, BigDecimal.valueOf(1000));
        when(accountRepository.findWithLockById(1L)).thenReturn(Optional.of(account));
        echoSavedEntities();

        TransactionResponse res = transactionService.withdraw(1L, new WithdrawalRequest(1L, BigDecimal.valueOf(400), "rent"));

        assertThat(account.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(600));
        verify(accountRepository).save(account);
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(TransactionType.WITHDRAWAL);
        assertThat(captor.getValue().getSourceAccount()).isSameAs(account);
        assertThat(res.type()).isEqualTo(TransactionType.WITHDRAWAL);
        assertThat(res.sourceAccountId()).isEqualTo(1L);
    }

    @Test
    void withdraw_insufficientFunds_throwsInsufficientFunds() {
        Account account = activeAccount(1L, BigDecimal.valueOf(100));
        when(accountRepository.findWithLockById(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> transactionService.withdraw(1L, new WithdrawalRequest(1L, BigDecimal.valueOf(500), null)))
                .isInstanceOf(InsufficientFundsException.class)
                .hasMessageContaining("insufficient funds");
        assertThat(account.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(100));
        verify(accountRepository, never()).save(any());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void withdraw_inactiveAccount_throwsInvalidTransaction() {
        Account account = account(1L, BigDecimal.valueOf(1000), AccountStatus.CLOSED);
        when(accountRepository.findWithLockById(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> transactionService.withdraw(1L, new WithdrawalRequest(1L, BigDecimal.TEN, null)))
                .isInstanceOf(InvalidTransactionException.class);
        verify(accountRepository, never()).save(any());
    }

    @Test
    void transfer_valid_debitsSourceCreditsTargetAndSavesSingleLedgerRow() {
        Account source = activeAccount(1L, BigDecimal.valueOf(1000));
        Account target = activeAccount(2L, BigDecimal.valueOf(500));
        when(accountRepository.findWithLockById(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findWithLockById(2L)).thenReturn(Optional.of(target));
        echoSavedEntities();

        TransactionResponse res = transactionService.transfer(
                new TransferRequest(1L, 2L, BigDecimal.valueOf(200), "gift"));

        assertThat(source.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(800));
        assertThat(target.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(700));
        verify(accountRepository).save(source);
        verify(accountRepository).save(target);
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        Transaction saved = captor.getValue();
        assertThat(saved.getType()).isEqualTo(TransactionType.TRANSFER);
        assertThat(saved.getSourceAccount()).isSameAs(source);
        assertThat(saved.getTargetAccount()).isSameAs(target);
        assertThat(res.sourceAccountId()).isEqualTo(1L);
        assertThat(res.targetAccountId()).isEqualTo(2L);
    }

    @Test
    void transfer_locksAccountsInAscendingIdOrder() {
        Account source = activeAccount(2L, BigDecimal.valueOf(1000));
        Account target = activeAccount(1L, BigDecimal.valueOf(500));
        when(accountRepository.findWithLockById(1L)).thenReturn(Optional.of(target));
        when(accountRepository.findWithLockById(2L)).thenReturn(Optional.of(source));
        echoSavedEntities();

        transactionService.transfer(new TransferRequest(2L, 1L, BigDecimal.valueOf(100), null));

        var order = inOrder(accountRepository);
        order.verify(accountRepository).findWithLockById(1L);
        order.verify(accountRepository).findWithLockById(2L);
        assertThat(source.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(900));
        assertThat(target.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(600));
    }

    @Test
    void transfer_sameAccount_throwsInvalidTransaction() {
        assertThatThrownBy(() -> transactionService.transfer(
                new TransferRequest(1L, 1L, BigDecimal.valueOf(100), null)))
                .isInstanceOf(InvalidTransactionException.class)
                .hasMessageContaining("must differ");
        verifyNoInteractions(accountRepository);
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void transfer_insufficientFunds_throwsInsufficientFundsAndSavesNothing() {
        Account source = activeAccount(1L, BigDecimal.valueOf(50));
        Account target = activeAccount(2L, BigDecimal.valueOf(500));
        when(accountRepository.findWithLockById(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findWithLockById(2L)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> transactionService.transfer(
                new TransferRequest(1L, 2L, BigDecimal.valueOf(100), null)))
                .isInstanceOf(InsufficientFundsException.class);
        assertThat(source.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(50));
        assertThat(target.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(500));
        verify(accountRepository, never()).save(any());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void transfer_inactiveTarget_throwsInvalidTransaction() {
        Account source = activeAccount(1L, BigDecimal.valueOf(1000));
        Account target = account(2L, BigDecimal.valueOf(500), AccountStatus.INACTIVE);
        when(accountRepository.findWithLockById(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findWithLockById(2L)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> transactionService.transfer(
                new TransferRequest(1L, 2L, BigDecimal.valueOf(100), null)))
                .isInstanceOf(InvalidTransactionException.class)
                .hasMessageContaining("not active");
        verify(accountRepository, never()).save(any());
    }

    @Test
    void transfer_missingAccount_throwsResourceNotFound() {
        Account source = activeAccount(1L, BigDecimal.valueOf(1000));
        when(accountRepository.findWithLockById(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findWithLockById(2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.transfer(
                new TransferRequest(1L, 2L, BigDecimal.valueOf(100), null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Account");
        verify(accountRepository, never()).save(any());
    }

    @Test
    void list_withAccountId_returnsLedgerEntries() {
        Account a1 = activeAccount(1L, BigDecimal.valueOf(1000));
        Account a2 = activeAccount(2L, BigDecimal.valueOf(500));
        when(transactionRepository.findBySourceAccount_IdOrTargetAccount_IdOrderByCreatedAtDesc(1L, 1L))
                .thenReturn(List.of(
                        transaction(10L, TransactionType.WITHDRAWAL, a1, null),
                        transaction(11L, TransactionType.TRANSFER, a1, a2)
                ));

        List<TransactionResponse> res = transactionService.list(1L);

        assertThat(res).hasSize(2);
        assertThat(res.get(0).type()).isEqualTo(TransactionType.WITHDRAWAL);
        assertThat(res.get(1).targetAccountId()).isEqualTo(2L);
    }

    @Test
    void list_noFilter_returnsAllLedgerEntries() {
        Account a1 = activeAccount(1L, BigDecimal.valueOf(1000));
        Account a2 = activeAccount(2L, BigDecimal.valueOf(500));
        when(transactionRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(transaction(10L, TransactionType.DEPOSIT, null, a1),
                        transaction(11L, TransactionType.TRANSFER, a1, a2)));

        List<TransactionResponse> res = transactionService.list(null);

        assertThat(res).hasSize(2);
    }
}
