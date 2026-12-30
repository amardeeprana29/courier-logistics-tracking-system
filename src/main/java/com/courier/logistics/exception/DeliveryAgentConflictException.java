package com.courier.logistics.exception;

public class DeliveryAgentConflictException
        extends RuntimeException {

    public DeliveryAgentConflictException(String message) {
        super(message);
    }
}