package com.courier.logistics.exception;

public class NoPaymentFoundException
        extends RuntimeException {

    public NoPaymentFoundException(String message) {
        super(message);
    }
}