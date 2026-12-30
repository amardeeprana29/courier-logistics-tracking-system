package com.courier.logistics.dto;

import java.time.LocalDateTime;

import com.courier.logistics.enums.UserRole;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AccountResponse {

    private Long id;

    private String email;

    private UserRole role;

    private boolean active;

    private boolean passwordChangeRequired;

    private Long customerId;

    private Long deliveryAgentId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}