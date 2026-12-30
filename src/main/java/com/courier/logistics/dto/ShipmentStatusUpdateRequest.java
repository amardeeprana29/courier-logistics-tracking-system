package com.courier.logistics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ShipmentStatusUpdateRequest {

    @NotBlank(message = "Shipment status is required")
    @Size(max = 30,
          message = "Shipment status must not exceed 30 characters")
    private String status;

    @NotBlank(message = "Tracking location is required")
    @Size(max = 150,
          message = "Tracking location must not exceed 150 characters")
    private String location;

    @Size(max = 500,
          message = "Remarks must not exceed 500 characters")
    private String remarks;
}