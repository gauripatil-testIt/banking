package com.techverito.banking.exception;

import java.math.BigDecimal;

public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(String message) {
        super(message);
    }

    public InsufficientFundsException(Long accountId, BigDecimal balance, BigDecimal requested) {
        super("Account " + accountId + " has insufficient funds: balance " + balance + ", requested " + requested);
    }
}
