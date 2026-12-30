package com.courier.logistics.dto;

import java.math.BigDecimal;

import com.courier.logistics.enums.PackageType;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class PackageRequest {

    @NotNull(message = "Package type is required")
    private PackageType packageType;

    @NotNull(message = "Package count is required")
    @Min(value = 1, message = "Package count must be at least 1")
    private Integer packageCount;

    @NotNull(message = "Fragile status is required")
    private Boolean fragile;

    @NotNull(message = "Length is required")
    @DecimalMin(value = "0.01", message = "Length must be positive")
    @Digits(integer = 6, fraction = 2)
    private BigDecimal length;

    @NotNull(message = "Width is required")
    @DecimalMin(value = "0.01", message = "Width must be positive")
    @Digits(integer = 6, fraction = 2)
    private BigDecimal width;

    @NotNull(message = "Height is required")
    @DecimalMin(value = "0.01", message = "Height must be positive")
    @Digits(integer = 6, fraction = 2)
    private BigDecimal height;

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    private String description;
}