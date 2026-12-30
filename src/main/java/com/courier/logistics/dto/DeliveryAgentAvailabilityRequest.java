
package com.courier.logistics.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DeliveryAgentAvailabilityRequest {

    @NotNull(message = "Availability status is required")
    private Boolean availabilityStatus;
}
