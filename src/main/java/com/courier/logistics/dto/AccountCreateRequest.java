package com.courier.logistics.dto;

import com.courier.logistics.enums.UserRole;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AccountCreateRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    @Size(max = 150)
    private String email;

    @NotNull(message = "Password is required")
    @Size(min = 15, max = 72,
          message = "Password must contain between 15 and 72 characters")
    private String password;

    @NotNull(message = "Password confirmation is required")
    @Size(max = 72)
    private String confirmPassword;

    @NotNull(message = "Account role is required")
    private UserRole role;

    @Positive(message = "Customer ID must be positive")
    private Long customerId;

    @Positive(message = "Delivery agent ID must be positive")
    private Long deliveryAgentId;
}