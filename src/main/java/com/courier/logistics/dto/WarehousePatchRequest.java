package com.courier.logistics.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WarehousePatchRequest {

    @Size(max = 100,
          message = "Warehouse name cannot exceed 100 characters")
    private String warehouseName;

    @Size(max = 30,
          message = "Warehouse code cannot exceed 30 characters")
    private String warehouseCode;

    @Email(message = "Please enter a valid email address")
    @Size(max = 100,
          message = "Email cannot exceed 100 characters")
    private String email;

    @Pattern(regexp = "^[0-9]{10}$",
             message = "Contact must contain exactly 10 digits")
    private String contact;

    @Size(max = 255,
          message = "Address cannot exceed 255 characters")
    private String address;

    @Size(max = 100,
          message = "City cannot exceed 100 characters")
    private String city;

    @Size(max = 100,
          message = "State cannot exceed 100 characters")
    private String state;

    @Pattern(regexp = "^[0-9]{6}$",
             message = "Pincode must contain exactly 6 digits")
    private String pincode;

    @Positive(message = "Package capacity must be greater than zero")
    private Integer capacity;

    @DecimalMin(value = "0.01",
                message = "Weight capacity must be greater than zero")
    @Digits(integer = 10, fraction = 2,
            message = "Weight capacity must have at most 10 integer and 2 decimal digits")
    private BigDecimal capacityWeight;
}
