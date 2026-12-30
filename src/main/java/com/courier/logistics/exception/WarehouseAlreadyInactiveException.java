package com.courier.logistics.exception;

public class WarehouseAlreadyInactiveException extends RuntimeException{
	 public WarehouseAlreadyInactiveException(String message) {
	        super(message);
	    }
}