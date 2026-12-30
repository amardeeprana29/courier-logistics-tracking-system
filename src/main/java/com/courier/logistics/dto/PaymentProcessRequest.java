package com.courier.logistics.dto;

import jakarta.validation.constraints.NotNull;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class PaymentProcessRequest {

    @NotNull(message = "Payment outcome is required")
    private Boolean successful;

}