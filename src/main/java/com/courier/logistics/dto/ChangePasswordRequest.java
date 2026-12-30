package com.courier.logistics.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChangePasswordRequest {

    @NotNull(message = "Current password is required")
    @Size(min = 1, max = 72)
    private String currentPassword;

    @NotNull(message = "New password is required")
    @Size(min = 15, max = 72,
          message = "Password must contain between 15 and 72 characters")
    private String newPassword;

    @NotNull(message = "Password confirmation is required")
    @Size(max = 72)
    private String confirmPassword;
}