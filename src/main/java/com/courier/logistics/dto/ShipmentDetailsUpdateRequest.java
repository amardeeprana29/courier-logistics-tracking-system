package com.courier.logistics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ShipmentDetailsUpdateRequest {

    @DecimalMin(value = "0.01",
            message = "Weight must be at least 0.01 kg")
    @Digits(integer = 10, fraction = 2,
            message = "Invalid shipment weight precision")
    private BigDecimal weight;

    private LocalDate deliveryDate;

    @Size(max = 500,
            message = "Special instructions must not exceed 500 characters")
    private String specialInstructions;

    @Valid
    private PackageUpdateRequest packageEntity;

    @NotBlank(message = "Location is required")
    @Size(max = 150,
            message = "Location must not exceed 150 characters")
    private String location;

    @NotBlank(message = "Remarks are required")
    @Size(max = 500,
            message = "Remarks must not exceed 500 characters")
    private String remarks;
}