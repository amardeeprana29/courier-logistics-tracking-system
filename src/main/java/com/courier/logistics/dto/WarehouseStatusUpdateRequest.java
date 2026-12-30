package com.courier.logistics.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WarehouseStatusUpdateRequest {

    @NotBlank(message = "Operational status is required")
    private String operationalStatus;
}
