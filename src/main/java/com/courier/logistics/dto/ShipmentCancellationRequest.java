package com.courier.logistics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ShipmentCancellationRequest {

    @NotBlank(message = "Cancellation reason is required")
    @Size(max = 500,
            message = "Cancellation reason must not exceed 500 characters")
    private String cancellationReason;

    @NotBlank(message = "Location is required")
    @Size(max = 150,
            message = "Location must not exceed 150 characters")
    private String location;
}