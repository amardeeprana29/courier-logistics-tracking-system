package com.courier.logistics.exception;

public class DeliveryAgentAlreadyInactiveException extends RuntimeException {

    public DeliveryAgentAlreadyInactiveException(String message) {
        super(message);
    }
}