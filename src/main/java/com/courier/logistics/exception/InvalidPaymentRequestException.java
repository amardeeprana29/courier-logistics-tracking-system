package com.courier.logistics.exception;

public class InvalidPaymentRequestException
        extends RuntimeException {

    public InvalidPaymentRequestException(String message) {
        super(message);
    }
}