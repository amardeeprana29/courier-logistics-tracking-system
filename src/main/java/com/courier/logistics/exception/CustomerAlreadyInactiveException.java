package com.courier.logistics.exception;

public class CustomerAlreadyInactiveException extends RuntimeException {

    public CustomerAlreadyInactiveException(String message) {
        super(message);
    }
}