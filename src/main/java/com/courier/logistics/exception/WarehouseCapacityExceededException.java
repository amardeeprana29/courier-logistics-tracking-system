package com.courier.logistics.exception;

public class WarehouseCapacityExceededException extends RuntimeException{
	public WarehouseCapacityExceededException(String message) {
		super(message);
	}
}
