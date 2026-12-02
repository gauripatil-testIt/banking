package com.techverito.banking.exception;

public class DuplicateIdNumberException extends RuntimeException {
    public DuplicateIdNumberException() {
        super("ID number is already in use");
    }

    public DuplicateIdNumberException(String message) {
        super(message);
    }
}
