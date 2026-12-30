package com.courier.logistics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ShipmentDestinationUpdateRequest {

    @Size(max = 100,
            message = "Destination must not exceed 100 characters")
    private String destination;

    @Size(max = 100,
            message = "Receiver name must not exceed 100 characters")
    private String receiverName;

    @Pattern(regexp = "^[0-9]{10}$",
            message = "Receiver contact must contain exactly 10 digits")
    private String receiverContact;

    @Size(max = 255,
            message = "Delivery address must not exceed 255 characters")
    private String deliveryAddress;

    @Pattern(regexp = "^[0-9]{6}$",
            message = "Delivery pincode must contain exactly 6 digits")
    private String deliveryPincode;

    @NotBlank(message = "Location is required")
    @Size(max = 150,
            message = "Location must not exceed 150 characters")
    private String location;

    @NotBlank(message = "Remarks are required")
    @Size(max = 500,
            message = "Remarks must not exceed 500 characters")
    private String remarks;
}