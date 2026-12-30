package com.courier.logistics.exception;

public class ShipmentConflictException extends RuntimeException {

    public ShipmentConflictException(String message) {
        super(message);
    }
}