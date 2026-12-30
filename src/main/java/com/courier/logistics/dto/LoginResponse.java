package com.courier.logistics.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LoginResponse {

    private String accessToken;

    private String tokenType;

    private long expiresIn;

    private AuthenticatedUserResponse user;
}