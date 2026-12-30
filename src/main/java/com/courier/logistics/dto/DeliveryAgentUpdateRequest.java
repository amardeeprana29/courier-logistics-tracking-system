package com.courier.logistics.dto;

import com.courier.logistics.enums.VehicleType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DeliveryAgentUpdateRequest {

    @Size(max = 100, message = "Name cannot exceed 100 characters")
    private String name;

    @Email(message = "Please provide a valid email address")
    private String email;

    @Pattern(
        regexp = "^[0-9]{10}$",
        message = "Contact must contain exactly 10 digits"
    )
    private String contact;

    private String vehicleNumber;

    private VehicleType vehicleType;

    private String licenseNumber;
}