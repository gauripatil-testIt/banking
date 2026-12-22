package com.techverito.banking.repository;

import com.techverito.banking.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    List<Transaction> findBySourceAccount_IdOrTargetAccount_IdOrderByCreatedAtDesc(Long sourceAccountId, Long targetAccountId);
    List<Transaction> findAllByOrderByCreatedAtDesc();
}
