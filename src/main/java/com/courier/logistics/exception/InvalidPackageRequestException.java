package com.courier.logistics.exception;

public class InvalidPackageRequestException
        extends RuntimeException {

    public InvalidPackageRequestException(String message) {

        super(message);
    }

}