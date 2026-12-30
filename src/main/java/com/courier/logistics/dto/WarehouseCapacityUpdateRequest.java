package com.courier.logistics.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WarehouseCapacityUpdateRequest {

    @Positive(message = "Package capacity must be greater than zero")
    private Integer capacity;

    @DecimalMin(
            value = "0.01",
            message = "Weight capacity must be at least 0.01 kg")
    @Digits(
            integer = 10,
            fraction = 2,
            message = "Weight capacity must have at most 10 integer and 2 decimal digits")
    private BigDecimal capacityWeight;
}
