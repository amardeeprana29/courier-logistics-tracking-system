package com.courier.logistics.exception;

public class AccountConflictException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AccountConflictException(String message) {

        super(message);
    }
}