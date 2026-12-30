package com.courier.logistics.controller;

import java.time.Duration;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;

import com.courier.logistics.dto.AuthenticatedUserResponse;
import com.courier.logistics.dto.ChangePasswordRequest;
import com.courier.logistics.dto.LoginRequest;
import com.courier.logistics.dto.LoginResponse;
import com.courier.logistics.dto.ResponseStructure;

import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.security.JwtService;

import com.courier.logistics.service.AccountAuthenticationService;
import com.courier.logistics.service.AccountManagementService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {

    // 1. Dependencies

    private final AccountAuthenticationService authenticationService;
    private final AccountManagementService accountManagementService;
    private final JwtService jwtService;

    // 2. Constructor Injection

    public AuthenticationController(
            AccountAuthenticationService authenticationService,
            AccountManagementService accountManagementService,
            JwtService jwtService) {

        this.authenticationService = authenticationService;
        this.accountManagementService = accountManagementService;
        this.jwtService = jwtService;
    }

    // API 1 - Login

    @PostMapping("/login")
    public ResponseEntity<ResponseStructure<LoginResponse>>
            login(@Valid @RequestBody LoginRequest request) {

        AccountPrincipal principal =
                authenticationService.authenticate(request);

        AuthenticatedUserResponse user =
                accountManagementService
                    .getAuthenticatedUser(principal)
                    .getData();

        Jwt jwt = jwtService.generateAccessToken(principal);

        LoginResponse loginResponse = new LoginResponse();

        loginResponse.setAccessToken(jwt.getTokenValue());

        loginResponse.setTokenType("Bearer");

        loginResponse.setExpiresIn(
                Duration.between(
                        jwt.getIssuedAt(),
                        jwt.getExpiresAt())
                        .toSeconds());

        loginResponse.setUser(user);

        ResponseStructure<LoginResponse> response =
                new ResponseStructure<>();

        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage("Login successful");
        response.setData(loginResponse);

        return buildResponse(response);
    }

    // API 2 - Get Authenticated User

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<
            ResponseStructure<AuthenticatedUserResponse>>
            getAuthenticatedUser(
                    @AuthenticationPrincipal
                    AccountPrincipal principal) {

        return buildResponse(
                accountManagementService
                    .getAuthenticatedUser(principal));
    }

    // API 3 - Change Own Password

    @PatchMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResponseStructure<String>>
            changePassword(
                    @Valid @RequestBody
                    ChangePasswordRequest request,

                    @AuthenticationPrincipal
                    AccountPrincipal principal) {

        return buildResponse(
                accountManagementService
                    .changePassword(request, principal));
    }

    // API 4 - Logout

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResponseStructure<String>>
            logout(
                    @AuthenticationPrincipal
                    AccountPrincipal principal) {

        return buildResponse(
                accountManagementService.logout(principal));
    }

    // Reusable Response Helper

    private <T> ResponseEntity<ResponseStructure<T>>
            buildResponse(ResponseStructure<T> response) {

        return ResponseEntity
                .status(response.getStatusCode())
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(response);
    }
}