package com.courier.logistics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ShipmentAgentUpdateRequest {

    @NotNull(message = "Delivery agent ID is required")
    @Positive(message = "Delivery agent ID must be greater than zero")
    private Long deliveryAgentId;

    @NotBlank(message = "Tracking location is required")
    @Size(max = 150,
          message = "Tracking location must not exceed 150 characters")
    private String location;

    @NotBlank(message = "Reassignment remarks are required")
    @Size(max = 500,
          message = "Remarks must not exceed 500 characters")
    private String remarks;
}