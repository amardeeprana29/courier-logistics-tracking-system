package com.courier.logistics.exception;

public class CustomerConflictException
        extends RuntimeException {

    public CustomerConflictException(String message) {
        super(message);
    }
}