package com.courier.logistics.dto;

import java.math.BigDecimal;

import com.courier.logistics.enums.PackageType;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PackageUpdateRequest {

    private PackageType packageType;

    @Positive(message = "Package count must be positive")
    private Integer packageCount;

    private Boolean fragile;

    @DecimalMin(value = "0.01",
            message = "Length must be at least 0.01")
    @Digits(integer = 6, fraction = 2,
            message = "Invalid length precision")
    private BigDecimal length;

    @DecimalMin(value = "0.01",
            message = "Width must be at least 0.01")
    @Digits(integer = 6, fraction = 2,
            message = "Invalid width precision")
    private BigDecimal width;

    @DecimalMin(value = "0.01",
            message = "Height must be at least 0.01")
    @Digits(integer = 6, fraction = 2,
            message = "Invalid height precision")
    private BigDecimal height;

    @Size(max = 500,
            message = "Description must not exceed 500 characters")
    private String description;
}