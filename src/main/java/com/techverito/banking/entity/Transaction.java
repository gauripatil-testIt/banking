package com.techverito.banking.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Column(nullable = false)
    private BigDecimal amount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_account_id")
    private Account sourceAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_account_id")
    private Account targetAccount;

    private String description;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public Transaction() {}

    private Transaction(Builder b) {
        this.id = b.id;
        this.type = b.type;
        this.amount = b.amount;
        this.sourceAccount = b.sourceAccount;
        this.targetAccount = b.targetAccount;
        this.description = b.description;
        this.createdAt = b.createdAt != null ? b.createdAt : Instant.now();
    }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private Long id;
        private TransactionType type;
        private BigDecimal amount;
        private Account sourceAccount;
        private Account targetAccount;
        private String description;
        private Instant createdAt;

        public Builder id(Long v) { this.id = v; return this; }
        public Builder type(TransactionType v) { this.type = v; return this; }
        public Builder amount(BigDecimal v) { this.amount = v; return this; }
        public Builder sourceAccount(Account v) { this.sourceAccount = v; return this; }
        public Builder targetAccount(Account v) { this.targetAccount = v; return this; }
        public Builder description(String v) { this.description = v; return this; }
        public Builder createdAt(Instant v) { this.createdAt = v; return this; }
        public Transaction build() { return new Transaction(this); }
    }

    public Long getId() { return id; }
    public TransactionType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public Account getSourceAccount() { return sourceAccount; }
    public Account getTargetAccount() { return targetAccount; }
    public String getDescription() { return description; }
    public Instant getCreatedAt() { return createdAt; }

    public void setType(TransactionType v) { this.type = v; }
    public void setAmount(BigDecimal v) { this.amount = v; }
    public void setSourceAccount(Account v) { this.sourceAccount = v; }
    public void setTargetAccount(Account v) { this.targetAccount = v; }
    public void setDescription(String v) { this.description = v; }
    public void setCreatedAt(Instant v) { this.createdAt = v; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transaction t)) return false;
        return Objects.equals(id, t.id);
    }

    @Override
    public int hashCode() { return Objects.hashCode(id); }
}
