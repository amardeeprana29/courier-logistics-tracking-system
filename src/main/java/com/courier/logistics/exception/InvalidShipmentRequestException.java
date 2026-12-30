package com.courier.logistics.exception;

public class InvalidShipmentRequestException extends RuntimeException {

    public InvalidShipmentRequestException(String message) {
        super(message);
    }
}