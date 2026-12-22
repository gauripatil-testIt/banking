package com.techverito.banking.dto;

import com.techverito.banking.entity.Transaction;
import com.techverito.banking.entity.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(
        Long id,
        TransactionType type,
        BigDecimal amount,
        Long sourceAccountId,
        Long targetAccountId,
        String description,
        Instant createdAt
) {
    public static TransactionResponse from(Transaction t) {
        return new TransactionResponse(
                t.getId(),
                t.getType(),
                t.getAmount(),
                t.getSourceAccount() != null ? t.getSourceAccount().getId() : null,
                t.getTargetAccount() != null ? t.getTargetAccount().getId() : null,
                t.getDescription(),
                t.getCreatedAt()
        );
    }
}
