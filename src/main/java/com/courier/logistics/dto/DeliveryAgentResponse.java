
package com.courier.logistics.dto;

import com.courier.logistics.enums.VehicleType;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DeliveryAgentResponse {

    private Long id;
    private String name;
    private String email;
    private String contact;
    private String vehicleNumber;
    private VehicleType vehicleType;
    private String licenseNumber;
    private boolean availabilityStatus;
    private Double rating;
    private boolean active;
}
