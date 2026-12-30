package com.courier.logistics.exception;

public class PaymentConflictException
        extends RuntimeException {

    public PaymentConflictException(String message) {

        super(message);
    }
}
