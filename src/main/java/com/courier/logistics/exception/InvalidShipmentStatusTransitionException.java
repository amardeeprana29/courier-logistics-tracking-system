package com.courier.logistics.exception;

public class InvalidShipmentStatusTransitionException extends RuntimeException {

    public InvalidShipmentStatusTransitionException(String message) {
        super(message);
    }
}