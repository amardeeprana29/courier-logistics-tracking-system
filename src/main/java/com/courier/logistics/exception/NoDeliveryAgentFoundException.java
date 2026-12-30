package com.courier.logistics.exception;

public class NoDeliveryAgentFoundException extends RuntimeException {

    public NoDeliveryAgentFoundException(String message) {
        super(message);
    }
}